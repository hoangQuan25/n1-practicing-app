package com.example.n1readinglock.data

import android.content.Context
import com.example.n1readinglock.data.local.GrammarDao
import com.example.n1readinglock.data.local.GrammarEntity
import com.example.n1readinglock.data.local.GrammarExampleEntity
import com.example.n1readinglock.data.local.GrammarWithExamples
import com.example.n1readinglock.data.remote.GeminiApiClient
import com.example.n1readinglock.model.GrammarDetailEnrichPayload
import com.example.n1readinglock.model.GrammarExample
import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.model.GrammarVerifyResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray

class GrammarRepository(
    private val context: Context,
    private val dao: GrammarDao
) {
    private val geminiClient = GeminiApiClient()

    val hasApiKey: Boolean
        get() = geminiClient.hasApiKey

    fun observeAllGrammar(): Flow<List<GrammarRecord>> =
        dao.observeAllGrammarWithExamples().map { list -> list.map { it.toDomain() } }

    suspend fun getAllSnapshot(): List<GrammarRecord> = withContext(Dispatchers.IO) {
        dao.getAllGrammarWithExamples().map { it.toDomain() }
    }

    suspend fun countGrammar(): Int = withContext(Dispatchers.IO) { dao.countGrammar() }

    suspend fun countEnriched(): Int = withContext(Dispatchers.IO) { dao.countEnriched() }

    suspend fun findExistingPattern(patternInput: String): String? = withContext(Dispatchers.IO) {
        val trimmed = patternInput.trim()
        if (trimmed.isEmpty()) return@withContext null
        val all = dao.getAllGrammarWithExamples()
        all.firstOrNull { it.entry.pattern == trimmed }?.entry?.pattern
            ?: run {
                val targetNorm = normalizePatternKey(trimmed)
                all.firstOrNull { normalizePatternKey(it.entry.pattern) == targetNorm }?.entry?.pattern
            }
    }

    suspend fun updateMastery(pattern: String, mastery: GrammarMastery) = withContext(Dispatchers.IO) {
        dao.updateMastery(
            pattern = pattern,
            mastery = mastery.storageValue,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun verifyGrammarWithAi(
        patternInput: String,
        guidance: String
    ): Result<GrammarVerifyResult> = geminiClient.verifyAndBuildGrammar(
        patternInput = patternInput,
        guidance = guidance
    )

    suspend fun saveCustomGrammar(record: GrammarRecord) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val entity = GrammarEntity(
            pattern = record.pattern.trim(),
            jlptLevel = record.jlptLevel,
            connection = record.connection.trim(),
            explanationJa = record.explanationJa.trim(),
            meaningVi = record.meaningVi.trim(),
            explanationVi = record.explanationVi.trim(),
            mastery = record.mastery.storageValue,
            isCustom = true,
            aiEnriched = record.meaningVi.isNotBlank(),
            updatedAt = now
        )
        dao.upsertGrammar(entity)
        dao.deleteExamplesForPattern(entity.pattern)
        val exampleEntities = record.examples.mapIndexed { idx, ex ->
            GrammarExampleEntity(
                pattern = entity.pattern,
                orderIndex = idx,
                sentenceJp = ex.sentenceJp.trim(),
                meaningEn = ex.meaningEn.trim(),
                meaningVi = ex.meaningVi.trim()
            )
        }
        if (exampleEntities.isNotEmpty()) {
            dao.insertExamplesReplace(exampleEntities)
        }
    }

    suspend fun deleteGrammar(pattern: String) = withContext(Dispatchers.IO) {
        dao.deleteGrammar(pattern)
    }

    suspend fun ensureSeededFromAssets(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.countGrammar()
            if (existing > 0) return@runCatching existing

            val entries = mutableListOf<GrammarEntity>()
            val examples = mutableListOf<GrammarExampleEntity>()
            val now = System.currentTimeMillis()

            for (assetName in ASSET_FILES) {
                val jsonText = context.assets.open(assetName).bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                val array = JSONArray(jsonText)
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val pattern = obj.optString("pattern").trim()
                    if (pattern.isEmpty()) continue
                    val jlptLevel = obj.optInt("jlptLevel", 1)
                    val connection = obj.optString("connection").trim()
                    val explanationJa = obj.optString("explanationJa").trim()
                    entries.add(
                        GrammarEntity(
                            pattern = pattern,
                            jlptLevel = jlptLevel,
                            connection = connection,
                            explanationJa = explanationJa,
                            meaningVi = "",
                            explanationVi = "",
                            mastery = GrammarMastery.RED.storageValue,
                            isCustom = false,
                            aiEnriched = false,
                            updatedAt = now
                        )
                    )
                    val exArray = obj.optJSONArray("examples") ?: JSONArray()
                    for (j in 0 until exArray.length()) {
                        val exObj = exArray.optJSONObject(j) ?: continue
                        val jp = exObj.optString("jp").trim()
                        if (jp.isEmpty()) continue
                        val en = exObj.optString("en").trim()
                        examples.add(
                            GrammarExampleEntity(
                                pattern = pattern,
                                orderIndex = j,
                                sentenceJp = jp,
                                meaningEn = en,
                                meaningVi = ""
                            )
                        )
                    }
                }
            }

            if (entries.isNotEmpty()) {
                dao.insertGrammarIgnore(entries)
            }
            if (examples.isNotEmpty()) {
                dao.insertExamplesIgnore(examples)
            }
            dao.countGrammar()
        }
    }

    suspend fun enrichNextBatch(batchSize: Int = DEFAULT_BATCH_SIZE): Result<Pair<Int, Int>> =
        withContext(Dispatchers.IO) {
            val batch = dao.getUnenrichedBatch(batchSize)
            if (batch.isEmpty()) {
                return@withContext Result.success(0 to dao.countEnriched())
            }
            val sampleByPattern = batch.associate { entity ->
                val sample = dao.getGrammarWithExamples(entity.pattern)
                    ?.examples
                    ?.minByOrNull { it.orderIndex }
                    ?.sentenceJp
                    ?.replace("<b>", "")
                    ?.replace("</b>", "")
                    .orEmpty()
                entity.pattern to sample
            }
            val apiResult = geminiClient.enrichGrammarBatch(batch, sampleByPattern)
            val finalResult = if (apiResult.isFailure &&
                apiResult.exceptionOrNull() is org.json.JSONException &&
                batch.size > 1
            ) {
                val half = batch.take((batch.size / 2).coerceAtLeast(1))
                geminiClient.enrichGrammarBatch(half, sampleByPattern)
                    .map { items -> half to items }
            } else {
                apiResult.map { items -> batch to items }
            }

            finalResult.map { (activeBatch, items) ->
                val batchByExact = activeBatch.associateBy { it.pattern }
                val batchByNormalized = activeBatch.associateBy { normalizePatternKey(it.pattern) }
                val batchByStrippedParens = activeBatch.groupBy { stripParentheses(normalizePatternKey(it.pattern)) }
                    .mapValues { (_, v) -> v.singleOrNull() }
                val updatedPatterns = mutableSetOf<String>()
                val now = System.currentTimeMillis()
                var updated = 0
                for ((index, item) in items.withIndex()) {
                    val normKey = normalizePatternKey(item.pattern)
                    val current = batchByExact[item.pattern]
                        ?: batchByNormalized[normKey]
                        ?: batchByStrippedParens[stripParentheses(normKey)]
                        ?: (if (items.size == activeBatch.size) activeBatch.getOrNull(index) else null)
                        ?: continue
                    if (!updatedPatterns.add(current.pattern)) continue
                    val meaningVi = item.meaningVi.ifBlank { current.meaningVi }
                    val explanationVi = item.explanationVi.ifBlank { current.explanationVi }
                    if (meaningVi.isNotBlank() || explanationVi.isNotBlank()) {
                        dao.updateGrammarAi(
                            pattern = current.pattern,
                            meaningVi = meaningVi,
                            explanationVi = explanationVi,
                            aiEnriched = meaningVi.isNotBlank(),
                            updatedAt = now
                        )
                        updated++
                    }
                }
                updated to dao.countEnriched()
            }
        }

    suspend fun enrichSingleGrammarDetail(record: GrammarRecord): Result<GrammarDetailEnrichPayload> =
        withContext(Dispatchers.IO) {
            geminiClient.enrichSingleGrammarDetail(record).onSuccess { payload ->
                val now = System.currentTimeMillis()
                val meaningVi = payload.meaningVi.ifBlank { record.meaningVi }
                val explanationVi = payload.explanationVi.ifBlank { record.explanationVi }
                if (meaningVi.isNotBlank() || explanationVi.isNotBlank()) {
                    dao.updateGrammarAi(
                        pattern = record.pattern,
                        meaningVi = meaningVi,
                        explanationVi = explanationVi,
                        aiEnriched = meaningVi.isNotBlank(),
                        updatedAt = now
                    )
                }
                for (ex in payload.examples) {
                    dao.updateExampleMeaningVi(
                        pattern = record.pattern,
                        orderIndex = ex.orderIndex,
                        meaningVi = ex.meaningVi
                    )
                }
            }
        }

    private fun GrammarWithExamples.toDomain(): GrammarRecord = GrammarRecord(
        pattern = entry.pattern,
        jlptLevel = entry.jlptLevel,
        connection = entry.connection,
        explanationJa = entry.explanationJa,
        meaningVi = entry.meaningVi,
        explanationVi = entry.explanationVi,
        mastery = GrammarMastery.fromStorage(entry.mastery),
        isCustom = entry.isCustom,
        aiEnriched = entry.aiEnriched,
        examples = examples
            .sortedBy { it.orderIndex }
            .map { ex ->
                GrammarExample(
                    id = ex.id,
                    pattern = ex.pattern,
                    orderIndex = ex.orderIndex,
                    sentenceJp = ex.sentenceJp,
                    meaningEn = ex.meaningEn,
                    meaningVi = ex.meaningVi
                )
            },
        updatedAt = entry.updatedAt
    )

    private fun normalizePatternKey(raw: String): String =
        raw.replace('\u301C', '~')
            .replace('\uFF5E', '~')
            .replace('／', '/')
            .replace('（', '(')
            .replace('）', ')')
            .replace('・', '/')
            .replace(Regex("[\\s\\u3000]+"), "")
            .trim()

    private fun stripParentheses(normalized: String): String =
        normalized.replace(Regex("\\([^)]*\\)"), "")

    companion object {
        const val DEFAULT_BATCH_SIZE = 10
        private val ASSET_FILES = listOf("grammar_n2.json", "grammar_n1.json")
    }
}
