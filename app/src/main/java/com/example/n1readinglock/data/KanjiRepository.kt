package com.example.n1readinglock.data

import com.example.n1readinglock.data.local.JsonCodec
import com.example.n1readinglock.data.local.KanjiDao
import com.example.n1readinglock.data.local.KanjiEntity
import com.example.n1readinglock.data.local.KanjiWithWords
import com.example.n1readinglock.data.local.KanjiWordEntity
import com.example.n1readinglock.data.remote.GeminiApiClient
import com.example.n1readinglock.data.remote.KanjiApiClient
import com.example.n1readinglock.model.KanjiEnrichPayload
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.KanjiWord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class KanjiRepository(
    private val dao: KanjiDao,
    private val kanjiApiClient: KanjiApiClient = KanjiApiClient(),
    private val geminiClient: GeminiApiClient = GeminiApiClient()
) {
    val hasApiKey: Boolean
        get() = geminiClient.hasApiKey

    fun observeAllKanji(): Flow<List<KanjiRecord>> =
        dao.observeAllKanjiWithWords()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    suspend fun getAllSnapshot(): List<KanjiRecord> = withContext(Dispatchers.IO) {
        dao.getAllKanjiWithWords().map { it.toDomain() }
    }

    suspend fun getKanji(kanji: String): KanjiRecord? = withContext(Dispatchers.IO) {
        dao.getKanjiWithWords(kanji)?.toDomain()
    }

    suspend fun countKanji(): Int = withContext(Dispatchers.IO) { dao.countKanji() }

    suspend fun countEnriched(): Int = withContext(Dispatchers.IO) { dao.countEnriched() }

    suspend fun syncJlptFromKanjiApi(): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val n2 = kanjiApiClient.fetchJlptEnriched(2).getOrThrow()
            val n1 = kanjiApiClient.fetchJlptEnriched(1).getOrThrow()
            val combined = (n1 + n2)
                .distinctBy { it.kanji }
                .map { it.toEntity() }
            dao.insertKanjiIgnore(combined)
            dao.countKanji()
        }
    }

    suspend fun lookupSingleKanjiOnline(kanji: String): Result<KanjiRecord> =
        kanjiApiClient.fetchSingleKanji(kanji)

    suspend fun saveKanji(record: KanjiRecord) = withContext(Dispatchers.IO) {
        val entity = record.copy(updatedAt = System.currentTimeMillis()).toEntity()
        if (dao.getKanjiWithWords(entity.kanji) != null) {
            dao.updateKanji(entity)
        } else {
            dao.insertKanjiIgnore(listOf(entity))
        }
    }

    suspend fun updateFamiliarity(kanji: String, familiarity: KanjiFamiliarity) =
        withContext(Dispatchers.IO) {
            dao.updateFamiliarity(
                kanji = kanji,
                familiarity = familiarity.storageValue,
                updatedAt = System.currentTimeMillis()
            )
        }

    suspend fun deleteKanji(kanji: String) = withContext(Dispatchers.IO) {
        dao.deleteKanji(kanji)
    }

    suspend fun saveWord(word: KanjiWord): Long = withContext(Dispatchers.IO) {
        dao.upsertWord(
            KanjiWordEntity(
                id = word.id,
                kanji = word.kanji,
                word = JsonCodec.stripStrayQuotes(word.word),
                reading = JsonCodec.stripStrayQuotes(word.reading),
                meaning = JsonCodec.stripStrayQuotes(word.meaning),
                isCustom = word.isCustom
            )
        )
    }

    /**
     * Cleans stray leading/trailing quotation marks from previously saved AI-generated kanji words
     * and deduplicates rows that become identical after cleanup.
     */
    suspend fun sanitizeStoredWords(): Int = withContext(Dispatchers.IO) {
        val allWords = dao.getAllWords()
        if (allWords.isEmpty()) return@withContext 0

        val seenByKanji = mutableMapOf<String, MutableSet<String>>()
        var fixedCount = 0

        // Process clean/custom rows first so duplicates keep the clean entry
        val ordered = allWords.sortedWith(
            compareByDescending<KanjiWordEntity> { it.isCustom }
                .thenBy { hasStrayQuote(it.word) || hasStrayQuote(it.reading) || hasStrayQuote(it.meaning) }
                .thenBy { it.id }
        )

        for (row in ordered) {
            val cleanWord = JsonCodec.stripStrayQuotes(row.word)
            val cleanReading = JsonCodec.stripStrayQuotes(row.reading)
            val cleanMeaning = JsonCodec.stripStrayQuotes(row.meaning)

            val seen = seenByKanji.getOrPut(row.kanji) { mutableSetOf() }
            if (cleanWord.isEmpty() || !seen.add(cleanWord)) {
                dao.deleteWordById(row.id)
                fixedCount++
                continue
            }
            if (cleanWord != row.word || cleanReading != row.reading || cleanMeaning != row.meaning) {
                dao.updateWordFields(
                    wordId = row.id,
                    word = cleanWord,
                    reading = cleanReading,
                    meaning = cleanMeaning
                )
                fixedCount++
            }
        }
        fixedCount
    }

    private fun hasStrayQuote(s: String): Boolean {
        val t = s.trim()
        return t.startsWith('"') || t.endsWith('"') ||
            t.startsWith('\u201C') || t.endsWith('\u201D') ||
            t.startsWith('\uFF02') || t.endsWith('\uFF02')
    }

    suspend fun deleteWord(wordId: Long) = withContext(Dispatchers.IO) {
        dao.deleteWordById(wordId)
    }

    suspend fun enrichSingleKanji(record: KanjiRecord): Result<KanjiEnrichPayload> =
        withContext(Dispatchers.IO) {
            geminiClient.enrichSingleKanjiFull(record).onSuccess { payload ->
                applyEnrichment(payload, fillMissingMetadata = true)
            }
        }

    suspend fun enrichNextBatch(batchSize: Int = DEFAULT_BATCH_SIZE): Result<Int> =
        withContext(Dispatchers.IO) {
            val batchEntities = dao.getUnenrichedBatch(batchSize)
            if (batchEntities.isEmpty()) {
                return@withContext Result.success(0)
            }
            val records = batchEntities.map { it.toDomainWithoutWords() }
            geminiClient.enrichKanjiBatch(records).map { payloads ->
                var saved = 0
                payloads.forEach { payload ->
                    if (batchEntities.any { it.kanji == payload.kanji }) {
                        applyEnrichment(payload, fillMissingMetadata = false)
                        saved++
                    }
                }
                saved
            }
        }

    private suspend fun applyEnrichment(
        payload: KanjiEnrichPayload,
        fillMissingMetadata: Boolean
    ) {
        val now = System.currentTimeMillis()
        val current = dao.getKanjiWithWords(payload.kanji)?.entry
        val currentOn = current?.let { JsonCodec.decodeStringList(it.onReadingsJson) }.orEmpty()
        val currentKun = current?.let { JsonCodec.decodeStringList(it.kunReadingsJson) }.orEmpty()
        val effectiveOn = if (fillMissingMetadata && currentOn.isEmpty() && payload.onReadings.isNotEmpty()) {
            payload.onReadings
        } else {
            currentOn
        }
        val effectiveEn = if (fillMissingMetadata && current?.meaningsEn.isNullOrBlank() && payload.meaningsEn.isNotBlank()) {
            payload.meaningsEn
        } else {
            current?.meaningsEn.orEmpty()
        }
        val isKokujiOrNoOn = effectiveEn.contains("(kokuji)", ignoreCase = true) ||
            (current != null && effectiveOn.isEmpty())
        val safeHanViet = if (isKokujiOrNoOn) "" else payload.hanViet

        if (current != null) {
            val updated = current.copy(
                onReadingsJson = if (fillMissingMetadata && currentOn.isEmpty() && payload.onReadings.isNotEmpty()) {
                    JsonCodec.encodeStringList(payload.onReadings)
                } else {
                    current.onReadingsJson
                },
                kunReadingsJson = if (fillMissingMetadata && currentKun.isEmpty() && payload.kunReadings.isNotEmpty()) {
                    JsonCodec.encodeStringList(payload.kunReadings)
                } else {
                    current.kunReadingsJson
                },
                strokeCount = if (fillMissingMetadata && current.strokeCount <= 0 && payload.strokeCount > 0) {
                    payload.strokeCount
                } else {
                    current.strokeCount
                },
                meaningsEn = effectiveEn,
                hanViet = if (isKokujiOrNoOn) "" else safeHanViet.ifBlank { current.hanViet },
                meaningVi = payload.meaningVi.ifBlank { current.meaningVi },
                aiEnriched = true,
                updatedAt = now
            )
            dao.updateKanji(updated)
        } else {
            dao.updateAiEnrichment(
                kanji = payload.kanji,
                hanViet = safeHanViet,
                meaningVi = payload.meaningVi,
                aiEnriched = true,
                updatedAt = now
            )
        }

        val validWords = payload.words.filter { it.word.contains(payload.kanji) }
        if (validWords.isNotEmpty()) {
            dao.deleteAutoWordsForKanji(payload.kanji)
            dao.insertWords(
                validWords.map { w ->
                    KanjiWordEntity(
                        kanji = payload.kanji,
                        word = w.word.trim(),
                        reading = w.reading.trim(),
                        meaning = w.meaning.trim(),
                        isCustom = false
                    )
                }
            )
        }
    }

    private fun KanjiWithWords.toDomain(): KanjiRecord = KanjiRecord(
        kanji = entry.kanji,
        jlptLevel = entry.jlptLevel,
        familiarity = KanjiFamiliarity.fromStorage(entry.familiarity),
        freqRank = entry.freqRank,
        strokeCount = entry.strokeCount,
        onReadings = JsonCodec.decodeStringList(entry.onReadingsJson),
        kunReadings = JsonCodec.decodeStringList(entry.kunReadingsJson),
        meaningsEn = entry.meaningsEn,
        meaningVi = entry.meaningVi,
        hanViet = entry.hanViet,
        note = entry.note,
        isCustom = entry.isCustom,
        aiEnriched = entry.aiEnriched,
        words = words.map { w ->
            KanjiWord(
                id = w.id,
                kanji = w.kanji,
                word = w.word,
                reading = w.reading,
                meaning = w.meaning,
                isCustom = w.isCustom
            )
        },
        updatedAt = entry.updatedAt
    )

    private fun KanjiEntity.toDomainWithoutWords(): KanjiRecord = KanjiRecord(
        kanji = kanji,
        jlptLevel = jlptLevel,
        familiarity = KanjiFamiliarity.fromStorage(familiarity),
        freqRank = freqRank,
        strokeCount = strokeCount,
        onReadings = JsonCodec.decodeStringList(onReadingsJson),
        kunReadings = JsonCodec.decodeStringList(kunReadingsJson),
        meaningsEn = meaningsEn,
        meaningVi = meaningVi,
        hanViet = hanViet,
        note = note,
        isCustom = isCustom,
        aiEnriched = aiEnriched,
        words = emptyList(),
        updatedAt = updatedAt
    )

    private fun KanjiRecord.toEntity(): KanjiEntity = KanjiEntity(
        kanji = kanji,
        jlptLevel = jlptLevel,
        familiarity = familiarity.storageValue,
        freqRank = freqRank,
        strokeCount = strokeCount,
        onReadingsJson = JsonCodec.encodeStringList(onReadings),
        kunReadingsJson = JsonCodec.encodeStringList(kunReadings),
        meaningsEn = meaningsEn,
        meaningVi = meaningVi,
        hanViet = hanViet,
        note = note,
        isCustom = isCustom,
        aiEnriched = aiEnriched,
        updatedAt = updatedAt
    )

    companion object {
        const val DEFAULT_BATCH_SIZE = 30
    }
}
