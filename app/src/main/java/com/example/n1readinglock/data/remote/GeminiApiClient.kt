package com.example.n1readinglock.data.remote

import com.example.n1readinglock.BuildConfig
import com.example.n1readinglock.data.local.GrammarEntity
import com.example.n1readinglock.data.local.JsonCodec
import com.example.n1readinglock.model.ArticleCategory
import com.example.n1readinglock.model.GeneratedSessionPayload
import com.example.n1readinglock.model.GrammarDetailEnrichPayload
import com.example.n1readinglock.model.GrammarEnrichBatchItem
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.model.GrammarVerifyResult
import com.example.n1readinglock.model.KanjiEnrichPayload
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.QuizQuestion
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.VocabLookupResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class GeminiApiClient(
    private val apiKey: String = BuildConfig.GEMINI_API_KEY,
    private val model: String = BuildConfig.GEMINI_MODEL,
    private val liteModel: String = BuildConfig.GEMINI_LITE_MODEL
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    val hasApiKey: Boolean
        get() = apiKey.isNotBlank()

    private val readingModelChain: List<String> = listOf(
        model,
        FALLBACK_READING_MODEL_1,
        FALLBACK_READING_MODEL_2
    ).distinct()

    suspend fun generateSession(
        slot: StudySlot,
        avoidTitles: List<String> = emptyList(),
        forcedLitTopic: String? = null,
        forcedNewsTopic: String? = null
    ): Result<GeneratedSessionPayload> = withContext(Dispatchers.IO) {
        val prompt = GeminiPrompts.buildSessionUserPrompt(
            slot = slot,
            avoidTitles = avoidTitles,
            forcedLitTopic = forcedLitTopic,
            forcedNewsTopic = forcedNewsTopic
        )
        runReadingWithFallback(
            userPrompt = prompt,
            temperature = 0.85
        ) { rawText ->
            JsonCodec.parseGeneratedSession(rawText)
        }
    }

    suspend fun generateSingleArticle(
        category: ArticleCategory,
        avoidTitles: List<String> = emptyList(),
        avoidTopicSnippet: String = "",
        forcedTopic: String? = null
    ): Result<ReadingArticle> = withContext(Dispatchers.IO) {
        val prompt = GeminiPrompts.buildSingleArticleUserPrompt(
            category = category,
            avoidTitles = avoidTitles,
            avoidTopicSnippet = avoidTopicSnippet,
            forcedTopic = forcedTopic
        )
        runReadingWithFallback(
            userPrompt = prompt,
            temperature = 0.9
        ) { rawText ->
            JsonCodec.parseSingleArticle(rawText, category)
        }
    }

    private suspend fun <T> runReadingWithFallback(
        userPrompt: String,
        temperature: Double,
        parser: (String) -> T
    ): Result<T> {
        var lastError: Throwable? = null
        for (candidateModel in readingModelChain) {
            try {
                val rawText = callGenerateContent(
                    userPrompt = userPrompt,
                    systemPrompt = GeminiPrompts.SYSTEM_PROMPT,
                    temperature = temperature,
                    targetModel = candidateModel,
                    useThinking = true
                )
                return Result.success(parser(rawText))
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                lastError = e
                val message = e.message.orEmpty()
                val isNonRecoverable = e is IllegalStateException ||
                    message.startsWith("Gemini API (401)") ||
                    message.startsWith("Gemini API (403)")
                if (isNonRecoverable) {
                    return Result.failure(e)
                }
                // Otherwise (429 quota exhausted, 503 overloaded, 5xx, 404, or parse glitch), try next model
            }
        }
        return Result.failure(lastError ?: IOException("All Gemini reading models failed"))
    }

    suspend fun lookupVocabulary(
        query: String,
        articleContent: String
    ): Result<VocabLookupResult> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = callGenerateContent(
                systemPrompt = GeminiPrompts.VOCAB_LOOKUP_SYSTEM_PROMPT,
                userPrompt = GeminiPrompts.buildVocabLookupUserPrompt(
                    query = query,
                    articleContent = articleContent
                ),
                temperature = 0.2,
                targetModel = liteModel,
                useThinking = false
            )
            JsonCodec.parseVocabLookup(
                rawJson = rawText,
                query = query,
                articleContent = articleContent
            )
        }
    }

    suspend fun translateArticleToVietnamese(
        title: String,
        content: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = callGenerateContent(
                systemPrompt = GeminiPrompts.TRANSLATION_SYSTEM_PROMPT,
                userPrompt = GeminiPrompts.buildTranslationUserPrompt(
                    title = title,
                    content = content
                ),
                temperature = 0.2,
                targetModel = liteModel,
                useThinking = false
            )
            JsonCodec.parseTranslationVi(rawText)
        }
    }

    suspend fun explainQuestion(
        articleContent: String,
        question: QuizQuestion
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = callGenerateContent(
                systemPrompt = GeminiPrompts.QUESTION_EXPLANATION_SYSTEM_PROMPT,
                userPrompt = GeminiPrompts.buildQuestionExplanationUserPrompt(
                    articleContent = articleContent,
                    questionText = question.questionText,
                    options = question.options,
                    correctIndex = question.correctIndex
                ),
                temperature = 0.2,
                targetModel = liteModel,
                useThinking = false
            )
            JsonCodec.parseExplanation(rawText)
        }
    }

    suspend fun enrichKanjiBatch(
        records: List<KanjiRecord>
    ): Result<List<KanjiEnrichPayload>> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = callGenerateContent(
                systemPrompt = GeminiPrompts.KANJI_ENRICH_SYSTEM_PROMPT,
                userPrompt = GeminiPrompts.buildKanjiEnrichUserPrompt(records),
                temperature = 0.2,
                targetModel = liteModel,
                useThinking = false
            )
            JsonCodec.parseKanjiEnrichBatch(rawText)
        }
    }

    suspend fun enrichSingleKanjiFull(
        record: KanjiRecord
    ): Result<KanjiEnrichPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val rawText = callGenerateContent(
                systemPrompt = GeminiPrompts.KANJI_ENRICH_SYSTEM_PROMPT,
                userPrompt = GeminiPrompts.buildSingleKanjiEnrichUserPrompt(record),
                temperature = 0.2,
                targetModel = liteModel,
                useThinking = false
            )
            JsonCodec.parseKanjiEnrichBatch(rawText)
                .firstOrNull { it.kanji == record.kanji }
                ?: error("AI補完結果が空でした")
        }
    }

    suspend fun enrichGrammarBatch(
        entries: List<GrammarEntity>,
        sampleSentenceByPattern: Map<String, String> = emptyMap()
    ): Result<List<GrammarEnrichBatchItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = GeminiPrompts.buildGrammarBatchEnrichUserPrompt(
                entries = entries,
                sampleSentenceByPattern = sampleSentenceByPattern
            )
            var lastError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    val rawText = callGenerateContent(
                        systemPrompt = GeminiPrompts.GRAMMAR_ENRICH_SYSTEM_PROMPT,
                        userPrompt = prompt,
                        temperature = if (attempt == 0) 0.2 else 0.0,
                        targetModel = liteModel,
                        useThinking = false,
                        responseSchema = buildGrammarBatchResponseSchema()
                    )
                    return@runCatching JsonCodec.parseGrammarEnrichBatch(rawText)
                } catch (e: org.json.JSONException) {
                    lastError = e
                    if (attempt == 0) delay(1_000L)
                }
            }
            throw lastError ?: IOException("Failed to parse grammar batch response")
        }
    }

    suspend fun enrichSingleGrammarDetail(
        record: GrammarRecord
    ): Result<GrammarDetailEnrichPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = GeminiPrompts.buildGrammarDetailEnrichUserPrompt(record)
            var lastError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    val rawText = callGenerateContent(
                        systemPrompt = GeminiPrompts.GRAMMAR_ENRICH_SYSTEM_PROMPT,
                        userPrompt = prompt,
                        temperature = if (attempt == 0) 0.2 else 0.0,
                        targetModel = liteModel,
                        useThinking = false,
                        responseSchema = buildGrammarDetailResponseSchema()
                    )
                    return@runCatching JsonCodec.parseGrammarDetailEnrich(
                        rawJson = rawText,
                        fallbackPattern = record.pattern
                    )
                } catch (e: org.json.JSONException) {
                    lastError = e
                    if (attempt == 0) delay(1_000L)
                }
            }
            throw lastError ?: IOException("Failed to parse grammar detail response")
        }
    }

    private fun buildGrammarBatchResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().put(
                "items",
                JSONObject().apply {
                    put("type", "ARRAY")
                    put(
                        "items",
                        JSONObject().apply {
                            put("type", "OBJECT")
                            put(
                                "properties",
                                JSONObject().apply {
                                    put("pattern", JSONObject().put("type", "STRING"))
                                    put("meaningVi", JSONObject().put("type", "STRING"))
                                    put("explanationVi", JSONObject().put("type", "STRING"))
                                }
                            )
                            put("required", JSONArray().put("pattern").put("meaningVi").put("explanationVi"))
                        }
                    )
                }
            )
        )
        put("required", JSONArray().put("items"))
    }

    private fun buildGrammarDetailResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("pattern", JSONObject().put("type", "STRING"))
                put("meaningVi", JSONObject().put("type", "STRING"))
                put("explanationVi", JSONObject().put("type", "STRING"))
                put(
                    "examples",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put("orderIndex", JSONObject().put("type", "INTEGER"))
                                        put("meaningVi", JSONObject().put("type", "STRING"))
                                    }
                                )
                                put("required", JSONArray().put("orderIndex").put("meaningVi"))
                            }
                        )
                    }
                )
            }
        )
        put(
            "required",
            JSONArray().put("pattern").put("meaningVi").put("explanationVi").put("examples")
        )
    }

    suspend fun verifyAndBuildGrammar(
        patternInput: String,
        guidance: String
    ): Result<GrammarVerifyResult> = withContext(Dispatchers.IO) {
        runCatching {
            val prompt = GeminiPrompts.buildGrammarVerifyUserPrompt(
                patternInput = patternInput,
                guidance = guidance
            )
            var lastError: Throwable? = null
            for (attempt in 0..1) {
                try {
                    val rawText = callGenerateContent(
                        systemPrompt = GeminiPrompts.GRAMMAR_VERIFY_SYSTEM_PROMPT,
                        userPrompt = prompt,
                        temperature = if (attempt == 0) 0.2 else 0.0,
                        targetModel = liteModel,
                        useThinking = false,
                        responseSchema = buildGrammarVerifyResponseSchema()
                    )
                    return@runCatching JsonCodec.parseGrammarVerifyResult(
                        rawJson = rawText,
                        fallbackPattern = patternInput
                    )
                } catch (e: org.json.JSONException) {
                    lastError = e
                    if (attempt == 0) delay(1_000L)
                }
            }
            throw lastError ?: IOException("Failed to parse grammar verification response")
        }
    }

    private fun buildGrammarVerifyResponseSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("exists", JSONObject().put("type", "BOOLEAN"))
                put("reason", JSONObject().put("type", "STRING"))
                put("pattern", JSONObject().put("type", "STRING"))
                put("jlptLevel", JSONObject().put("type", "INTEGER"))
                put("connection", JSONObject().put("type", "STRING"))
                put("meaningVi", JSONObject().put("type", "STRING"))
                put("explanationJa", JSONObject().put("type", "STRING"))
                put("explanationVi", JSONObject().put("type", "STRING"))
                put(
                    "examples",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put(
                            "items",
                            JSONObject().apply {
                                put("type", "OBJECT")
                                put(
                                    "properties",
                                    JSONObject().apply {
                                        put("sentenceJp", JSONObject().put("type", "STRING"))
                                        put("meaningVi", JSONObject().put("type", "STRING"))
                                        put("meaningEn", JSONObject().put("type", "STRING"))
                                    }
                                )
                                put(
                                    "required",
                                    JSONArray().put("sentenceJp").put("meaningVi").put("meaningEn")
                                )
                            }
                        )
                    }
                )
            }
        )
        put("required", JSONArray().put("exists").put("reason"))
    }

    private suspend fun callGenerateContent(
        userPrompt: String,
        systemPrompt: String = GeminiPrompts.SYSTEM_PROMPT,
        temperature: Double = 0.8,
        targetModel: String = model,
        useThinking: Boolean = true,
        responseSchema: JSONObject? = null
    ): String {
        if (!hasApiKey) {
            throw IllegalStateException("GEMINI_API_KEY is not configured in local.properties")
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$targetModel:generateContent"
        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", temperature)
                    if (responseSchema != null) {
                        put("responseSchema", responseSchema)
                    }
                    if (useThinking) {
                        put(
                            "thinkingConfig",
                            JSONObject().put("thinkingLevel", "LOW")
                        )
                    }
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("x-goog-api-key", apiKey)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var lastError: Exception? = null
        for (attempt in 0..MAX_RETRIES) {
            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body.string()
                    if (!response.isSuccessful) {
                        val message = extractApiErrorMessage(bodyString)
                        val apiError = IOException("Gemini API (${response.code}): $message")
                        if (response.code in RETRYABLE_HTTP_CODES && attempt < MAX_RETRIES) {
                            lastError = apiError
                            // Fall through to backoff delay below
                        } else {
                            throw apiError
                        }
                    } else {
                        val root = JSONObject(bodyString)
                        val candidates = root.optJSONArray("candidates")
                            ?: throw IOException("Gemini response missing candidates")
                        if (candidates.length() == 0) {
                            throw IOException("Gemini returned 0 candidates")
                        }
                        val parts = candidates.getJSONObject(0)
                            .optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?: throw IOException("Gemini response missing content parts")

                        val outputBuilder = StringBuilder()
                        for (i in 0 until parts.length()) {
                            val part = parts.optJSONObject(i) ?: continue
                            if (part.optBoolean("thought", false)) continue
                            val text = part.optString("text", "")
                            if (text.isNotEmpty()) {
                                outputBuilder.append(text)
                            }
                        }
                        val result = outputBuilder.toString().trim()
                        if (result.isEmpty()) {
                            throw IOException("Gemini response text was empty")
                        }
                        return result
                    }
                }
            } catch (e: IOException) {
                val isNonRetryableApiError = e.message?.startsWith("Gemini API (") == true &&
                    RETRYABLE_HTTP_CODES.none { code -> e.message?.startsWith("Gemini API ($code)") == true }
                if (isNonRetryableApiError || attempt >= MAX_RETRIES) {
                    throw e
                }
                lastError = e
            }

            delay(RETRY_BASE_DELAY_MS * (attempt + 1))
        }
        throw lastError ?: IOException("Gemini API request failed")
    }

    private fun extractApiErrorMessage(bodyString: String): String {
        val parsed = runCatching {
            JSONObject(bodyString)
                .optJSONObject("error")
                ?.optString("message")
                ?.trim()
                .orEmpty()
        }.getOrDefault("")
        if (parsed.isNotEmpty()) {
            return parsed.replace(Regex("\\s+"), " ").take(260)
        }
        return bodyString.replace(Regex("\\s+"), " ").trim().take(260)
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private const val MAX_RETRIES = 2
        private const val RETRY_BASE_DELAY_MS = 1_500L
        private val RETRYABLE_HTTP_CODES = setOf(500, 502, 503, 504)
        private const val FALLBACK_READING_MODEL_1 = "gemini-4-hydrogen"
        private const val FALLBACK_READING_MODEL_2 = "gemini-3.8-flash"
    }
}
