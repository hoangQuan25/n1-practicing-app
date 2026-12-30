package com.example.n1readinglock.data.local

import com.example.n1readinglock.model.ArticleCategory
import com.example.n1readinglock.model.DifficultWord
import com.example.n1readinglock.model.GeneratedSessionPayload
import com.example.n1readinglock.model.GrammarDetailEnrichPayload
import com.example.n1readinglock.model.GrammarEnrichBatchItem
import com.example.n1readinglock.model.GrammarExample
import com.example.n1readinglock.model.GrammarExampleTranslation
import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.model.GrammarVerifyResult
import com.example.n1readinglock.model.QuizQuestion
import com.example.n1readinglock.model.KanjiEnrichPayload
import com.example.n1readinglock.model.KanjiWord
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.VocabLookupResult
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

object JsonCodec {

    fun encodeDifficultWords(words: List<DifficultWord>): String {
        val array = JSONArray()
        words.forEach { w ->
            val obj = JSONObject()
                .put("word", w.word)
                .put("reading", w.reading)
                .put("hanViet", w.hanViet)
                .put("meaning", w.meaning)
            if (w.isUserAdded) {
                obj.put("isUserAdded", true)
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeDifficultWords(json: String): List<DifficultWord> {
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val word = obj.optString("word").trim()
                    val reading = obj.optString("reading").trim()
                    val hanViet = obj.optString("hanViet").trim()
                    val meaning = obj.optString("meaning").trim()
                    if (word.isNotEmpty() && meaning.isNotEmpty()) {
                        add(
                            DifficultWord(
                                word = word,
                                reading = reading,
                                meaning = meaning,
                                hanViet = hanViet,
                                isUserAdded = obj.optBoolean("isUserAdded", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeQuestions(questions: List<QuizQuestion>): String {
        val array = JSONArray()
        questions.forEach { q ->
            val optionsArray = JSONArray()
            q.options.forEach { optionsArray.put(it) }
            array.put(
                JSONObject()
                    .put("questionText", q.questionText)
                    .put("options", optionsArray)
                    .put("correctIndex", q.correctIndex)
                    .put("explanation", q.explanation)
            )
        }
        return array.toString()
    }

    fun decodeQuestions(json: String): List<QuizQuestion> {
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    parseQuestionObject(obj, shuffle = false)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun parseGeneratedSession(rawJson: String): GeneratedSessionPayload {
        val cleaned = stripMarkdownFences(rawJson)
        val root = JSONObject(cleaned)
        val sessionType = root.optString("sessionType", "MORNING").ifBlank { "MORNING" }
        val articlesArray = root.getJSONArray("articles")
        val articles = buildList {
            for (i in 0 until articlesArray.length()) {
                val obj = articlesArray.optJSONObject(i) ?: continue
                parseArticleObject(obj, shuffleOptions = true)?.let(::add)
            }
        }
        require(articles.size >= 2) { "Expected at least 2 articles, got ${articles.size}" }
        val ordered = listOfNotNull(
            articles.firstOrNull { it.category == ArticleCategory.LITERATURE_PHILOSOPHY },
            articles.firstOrNull { it.category == ArticleCategory.NEWS }
        ).ifEmpty { articles.take(2) }
        require(ordered.size == 2) { "Expected both LITERATURE_PHILOSOPHY and NEWS articles" }
        return GeneratedSessionPayload(sessionType = sessionType, articles = ordered)
    }

    fun parseSingleArticle(rawJson: String, fallbackCategory: ArticleCategory): ReadingArticle {
        val cleaned = stripMarkdownFences(rawJson)
        val root = JSONObject(cleaned)
        val articleObj = when {
            root.has("article") -> root.getJSONObject("article")
            root.has("articles") -> root.getJSONArray("articles").getJSONObject(0)
            else -> root
        }
        return parseArticleObject(articleObj, fallbackCategory, shuffleOptions = true)
            ?: error("Could not parse single article from Gemini response")
    }

    fun parseVocabLookup(
        rawJson: String,
        query: String,
        articleContent: String
    ): VocabLookupResult {
        val cleaned = stripMarkdownFences(rawJson)
        val obj = JSONObject(cleaned)
        val displayWord = obj.optString("word").trim().ifBlank { query.trim() }
        val reading = obj.optString("reading").trim()
        val hanViet = obj.optString("hanViet").trim()
        val meaning = obj.optString("meaning").trim()
        require(meaning.isNotEmpty()) { "Gemini lookup response missing meaning" }

        val rawMatched = obj.optString("matchedSurface").trim()
        val validMatched = when {
            rawMatched.isNotEmpty() && articleContent.contains(rawMatched) -> rawMatched
            query.trim().isNotEmpty() && articleContent.contains(query.trim()) -> query.trim()
            else -> ""
        }
        val matchedReading = obj.optString("matchedReading").trim()

        return VocabLookupResult(
            displayWord = displayWord,
            reading = reading,
            hanViet = hanViet,
            meaning = meaning,
            matchedSurface = validMatched,
            matchedReading = matchedReading
        )
    }

    fun parseTranslationVi(rawJson: String): String {
        val cleaned = stripMarkdownFences(rawJson)
        val obj = JSONObject(cleaned)
        val translation = obj.optString("translationVi").trim()
        require(translation.isNotEmpty()) { "Gemini translation response missing translationVi" }
        return translation
    }

    fun parseExplanation(rawJson: String): String {
        val cleaned = stripMarkdownFences(rawJson)
        val obj = JSONObject(cleaned)
        val explanation = obj.optString("explanation").trim()
        require(explanation.isNotEmpty()) { "Gemini explanation response missing explanation" }
        return explanation
    }

    fun encodeStringList(values: List<String>): String {
        val array = JSONArray()
        values.forEach { v ->
            val trimmed = v.trim()
            if (trimmed.isNotEmpty()) array.put(trimmed)
        }
        return array.toString()
    }

    fun decodeStringList(json: String): List<String> {
        if (json.isBlank() || json == "[]") return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun parseKanjiEnrichBatch(rawJson: String): List<KanjiEnrichPayload> {
        val cleaned = stripMarkdownFences(rawJson)
        val root = JSONObject(cleaned)
        val items = root.optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val kanji = obj.optString("kanji").trim()
                if (kanji.isEmpty()) continue
                val rawHanViet = obj.optString("hanViet").trim().uppercase()
                val hanViet = sanitizeHanViet(rawHanViet)
                val meaningVi = obj.optString("meaningVi").trim()
                val meaningsEn = obj.optString("meaningsEn").trim()
                val strokeCount = obj.optInt("strokeCount", 0).coerceAtLeast(0)
                val onReadings = obj.optJSONArray("onReadings")?.let { arr ->
                    buildList {
                        for (k in 0 until arr.length()) {
                            val v = arr.optString(k).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }.orEmpty()
                val kunReadings = obj.optJSONArray("kunReadings")?.let { arr ->
                    buildList {
                        for (k in 0 until arr.length()) {
                            val v = arr.optString(k).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }.orEmpty()
                val wordsArray = obj.optJSONArray("words") ?: JSONArray()
                val words = buildList {
                    val seen = mutableSetOf<String>()
                    for (j in 0 until wordsArray.length()) {
                        val wObj = wordsArray.optJSONObject(j) ?: continue
                        val word = stripStrayQuotes(wObj.optString("word"))
                        val reading = stripStrayQuotes(wObj.optString("reading"))
                        val meaning = stripStrayQuotes(wObj.optString("meaning"))
                        if (word.isNotEmpty() &&
                            word.contains(kanji) &&
                            meaning.isNotEmpty() &&
                            seen.add(word)
                        ) {
                            add(
                                KanjiWord(
                                    kanji = kanji,
                                    word = word,
                                    reading = reading,
                                    meaning = meaning,
                                    isCustom = false
                                )
                            )
                        }
                    }
                }
                if (meaningVi.isNotEmpty() || hanViet.isNotEmpty() || words.isNotEmpty() ||
                    onReadings.isNotEmpty() || kunReadings.isNotEmpty()
                ) {
                    add(
                        KanjiEnrichPayload(
                            kanji = kanji,
                            hanViet = hanViet,
                            meaningVi = meaningVi,
                            words = words,
                            onReadings = onReadings,
                            kunReadings = kunReadings,
                            strokeCount = strokeCount,
                            meaningsEn = meaningsEn
                        )
                    )
                }
            }
        }
    }

    fun parseGrammarEnrichBatch(rawJson: String): List<GrammarEnrichBatchItem> {
        val cleaned = stripMarkdownFences(rawJson)
        val items: JSONArray = when {
            cleaned.startsWith("[") -> JSONArray(cleaned)
            else -> {
                val root = JSONObject(cleaned)
                root.optJSONArray("items")
                    ?: run {
                        val keys = root.keys()
                        var found: JSONArray? = null
                        while (keys.hasNext()) {
                            val candidate = root.optJSONArray(keys.next())
                            if (candidate != null) {
                                found = candidate
                                break
                            }
                        }
                        found
                    }
                    ?: if (root.has("pattern")) JSONArray().put(root) else JSONArray()
            }
        }
        return buildList {
            for (i in 0 until items.length()) {
                val obj = items.optJSONObject(i) ?: continue
                val pattern = obj.optString("pattern").trim()
                val meaningVi = obj.optString("meaningVi").trim()
                val explanationVi = obj.optString("explanationVi").trim()
                if (pattern.isNotEmpty() && (meaningVi.isNotEmpty() || explanationVi.isNotEmpty())) {
                    add(
                        GrammarEnrichBatchItem(
                            pattern = pattern,
                            meaningVi = meaningVi,
                            explanationVi = explanationVi
                        )
                    )
                }
            }
        }
    }

    fun parseGrammarDetailEnrich(
        rawJson: String,
        fallbackPattern: String
    ): GrammarDetailEnrichPayload {
        val cleaned = stripMarkdownFences(rawJson)
        val root: JSONObject = when {
            cleaned.startsWith("[") -> JSONArray(cleaned).optJSONObject(0) ?: JSONObject()
            else -> {
                val obj = JSONObject(cleaned)
                if (!obj.has("meaningVi") && !obj.has("examples") && obj.has("items")) {
                    obj.optJSONArray("items")?.optJSONObject(0) ?: obj
                } else {
                    obj
                }
            }
        }
        val pattern = root.optString("pattern").trim().ifEmpty { fallbackPattern }
        val meaningVi = root.optString("meaningVi").trim()
        val explanationVi = root.optString("explanationVi").trim()
        val examplesArray = root.optJSONArray("examples") ?: JSONArray()
        val examples = buildList {
            val seen = mutableSetOf<Int>()
            for (i in 0 until examplesArray.length()) {
                val obj = examplesArray.optJSONObject(i) ?: continue
                if (!obj.has("orderIndex")) continue
                val idx = obj.optInt("orderIndex", -1)
                val exVi = obj.optString("meaningVi").trim()
                if (idx >= 0 && exVi.isNotEmpty() && seen.add(idx)) {
                    add(GrammarExampleTranslation(orderIndex = idx, meaningVi = exVi))
                }
            }
        }
        return GrammarDetailEnrichPayload(
            pattern = pattern,
            meaningVi = meaningVi,
            explanationVi = explanationVi,
            examples = examples
        )
    }

    fun parseGrammarVerifyResult(
        rawJson: String,
        fallbackPattern: String
    ): GrammarVerifyResult {
        val cleaned = stripMarkdownFences(rawJson)
        val root: JSONObject = when {
            cleaned.startsWith("[") -> JSONArray(cleaned).optJSONObject(0) ?: JSONObject()
            else -> JSONObject(cleaned)
        }
        val exists = root.optBoolean("exists", false)
        val reason = root.optString("reason").trim()
        if (!exists) {
            return GrammarVerifyResult(
                exists = false,
                reason = reason.ifBlank { "AIにより有効な日本語文法としては確認できませんでした。" },
                preview = null
            )
        }

        val pattern = root.optString("pattern").trim().ifEmpty { fallbackPattern.trim() }
        val jlptRaw = root.optInt("jlptLevel", 0)
        val jlptLevel = if (jlptRaw == 1 || jlptRaw == 2) jlptRaw else 0
        val connection = root.optString("connection").trim()
        val meaningVi = root.optString("meaningVi").trim()
        val explanationJa = root.optString("explanationJa").trim()
        val explanationVi = root.optString("explanationVi").trim()
        val exArray = root.optJSONArray("examples") ?: JSONArray()
        val examples = buildList {
            var order = 0
            for (i in 0 until exArray.length()) {
                val obj = exArray.optJSONObject(i) ?: continue
                val jp = obj.optString("sentenceJp").trim()
                if (jp.isEmpty()) continue
                val vi = obj.optString("meaningVi").trim()
                val en = obj.optString("meaningEn").trim()
                add(
                    GrammarExample(
                        pattern = pattern,
                        orderIndex = order++,
                        sentenceJp = jp,
                        meaningEn = en,
                        meaningVi = vi
                    )
                )
            }
        }
        if (pattern.isEmpty() || meaningVi.isEmpty()) {
            return GrammarVerifyResult(
                exists = false,
                reason = reason.ifBlank { "AIからの文法データが不完全でした。もう一度お試しください。" },
                preview = null
            )
        }
        return GrammarVerifyResult(
            exists = true,
            reason = reason,
            preview = GrammarRecord(
                pattern = pattern,
                jlptLevel = jlptLevel,
                connection = connection,
                explanationJa = explanationJa,
                meaningVi = meaningVi,
                explanationVi = explanationVi,
                mastery = GrammarMastery.RED,
                isCustom = true,
                aiEnriched = true,
                examples = examples,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun shuffleQuestionOptions(question: QuizQuestion, random: Random = Random.Default): QuizQuestion {
        val indices = question.options.indices.toList().shuffled(random)
        val newOptions = indices.map { question.options[it] }
        val newCorrectIndex = indices.indexOf(question.correctIndex).takeIf { it >= 0 } ?: 0
        return question.copy(options = newOptions, correctIndex = newCorrectIndex)
    }

    private fun parseArticleObject(
        obj: JSONObject,
        fallbackCategory: ArticleCategory? = null,
        shuffleOptions: Boolean
    ): ReadingArticle? {
        val categoryRaw = obj.optString("category", fallbackCategory?.wireName.orEmpty())
        val category = if (categoryRaw.isBlank() && fallbackCategory != null) {
            fallbackCategory
        } else {
            ArticleCategory.fromWireName(categoryRaw)
        }
        val title = obj.optString("title").trim()
        val content = obj.optString("content").trim()
        if (title.isEmpty() || content.isEmpty()) return null

        val wordsArray = obj.optJSONArray("difficultWords") ?: JSONArray()
        val words = buildList {
            val seen = mutableSetOf<String>()
            for (j in 0 until wordsArray.length()) {
                val wObj = wordsArray.optJSONObject(j) ?: continue
                val word = wObj.optString("word").trim()
                val reading = wObj.optString("reading").trim()
                val hanViet = wObj.optString("hanViet").trim()
                val meaning = wObj.optString("meaning").trim()
                if (word.isNotEmpty() && meaning.isNotEmpty() && content.contains(word) && seen.add(word)) {
                    add(
                        DifficultWord(
                            word = word,
                            reading = reading,
                            meaning = meaning,
                            hanViet = hanViet
                        )
                    )
                }
            }
        }

        val questionsArray = obj.optJSONArray("questions") ?: JSONArray()
        val questions = buildList {
            for (j in 0 until questionsArray.length()) {
                val qObj = questionsArray.optJSONObject(j) ?: continue
                parseQuestionObject(qObj, shuffle = shuffleOptions)?.let(::add)
            }
        }
        if (questions.size < 2) return null

        return ReadingArticle(
            category = category,
            title = title,
            content = content,
            difficultWords = words,
            questions = questions.take(2)
        )
    }

    private fun parseQuestionObject(obj: JSONObject, shuffle: Boolean): QuizQuestion? {
        val text = obj.optString("questionText").trim()
        val optionsArray = obj.optJSONArray("options") ?: return null
        val options = buildList {
            for (k in 0 until optionsArray.length()) {
                val opt = optionsArray.optString(k).trim()
                if (opt.isNotEmpty()) add(opt)
            }
        }
        if (text.isEmpty() || options.size != 4) return null
        val correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
        val explanation = obj.optString("explanation").trim()
        val question = QuizQuestion(
            questionText = text,
            options = options,
            correctIndex = correctIndex,
            explanation = explanation
        )
        return if (shuffle) shuffleQuestionOptions(question) else question
    }

    private fun stripMarkdownFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline >= 0) {
                text = text.substring(firstNewline + 1)
            }
            val lastFence = text.lastIndexOf("```")
            if (lastFence >= 0) {
                text = text.substring(0, lastFence)
            }
        }
        return text.trim()
    }

    private fun sanitizeHanViet(raw: String): String {
        val cleaned = raw.trim().uppercase()
        if (cleaned.isEmpty()) return ""
        val forbiddenMarkers = listOf(
            "HÁN VIỆT",
            "CHẾ TÁC",
            "KHÔNG CÓ",
            "KOKUJI",
            "N/A",
            "NONE",
            "->",
            "→"
        )
        if (forbiddenMarkers.any { cleaned.contains(it) }) return ""
        return cleaned.replace(Regex("\\s*\\([^)]*\\)"), "").trim()
    }

    fun stripStrayQuotes(raw: String): String =
        raw.trim()
            .trim('"', '\u201C', '\u201D', '\uFF02')
            .trim()
}
