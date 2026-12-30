package com.example.n1readinglock.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class KanjiWithWords(
    @Embedded val entry: KanjiEntity,
    @Relation(
        parentColumn = "kanji",
        entityColumn = "kanji"
    )
    val words: List<KanjiWordEntity>
)

@Dao
interface KanjiDao {

    @Transaction
    @Query(
        "SELECT * FROM kanji_entries " +
            "ORDER BY CASE WHEN freqRank IS NULL THEN 1 ELSE 0 END, " +
            "freqRank ASC, jlptLevel ASC, kanji ASC"
    )
    fun observeAllKanjiWithWords(): Flow<List<KanjiWithWords>>

    @Transaction
    @Query(
        "SELECT * FROM kanji_entries " +
            "ORDER BY CASE WHEN freqRank IS NULL THEN 1 ELSE 0 END, " +
            "freqRank ASC, jlptLevel ASC, kanji ASC"
    )
    suspend fun getAllKanjiWithWords(): List<KanjiWithWords>

    @Transaction
    @Query("SELECT * FROM kanji_entries WHERE kanji = :kanji LIMIT 1")
    suspend fun getKanjiWithWords(kanji: String): KanjiWithWords?

    @Query("SELECT COUNT(*) FROM kanji_entries")
    suspend fun countKanji(): Int

    @Query("SELECT COUNT(*) FROM kanji_entries WHERE aiEnriched = 1")
    suspend fun countEnriched(): Int

    @Query(
        "SELECT * FROM kanji_entries WHERE aiEnriched = 0 " +
            "ORDER BY CASE WHEN freqRank IS NULL THEN 1 ELSE 0 END, " +
            "freqRank ASC, jlptLevel ASC, kanji ASC " +
            "LIMIT :limit"
    )
    suspend fun getUnenrichedBatch(limit: Int): List<KanjiEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertKanjiIgnore(entries: List<KanjiEntity>)

    @Update
    suspend fun updateKanji(entry: KanjiEntity)

    @Query("UPDATE kanji_entries SET familiarity = :familiarity, updatedAt = :updatedAt WHERE kanji = :kanji")
    suspend fun updateFamiliarity(kanji: String, familiarity: String, updatedAt: Long)

    @Query(
        "UPDATE kanji_entries SET hanViet = :hanViet, meaningVi = :meaningVi, " +
            "aiEnriched = :aiEnriched, updatedAt = :updatedAt WHERE kanji = :kanji"
    )
    suspend fun updateAiEnrichment(
        kanji: String,
        hanViet: String,
        meaningVi: String,
        aiEnriched: Boolean,
        updatedAt: Long
    )

    @Query("DELETE FROM kanji_entries WHERE kanji = :kanji")
    suspend fun deleteKanji(kanji: String)

    @Query("DELETE FROM kanji_words WHERE kanji = :kanji AND isCustom = 0")
    suspend fun deleteAutoWordsForKanji(kanji: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWords(words: List<KanjiWordEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: KanjiWordEntity): Long

    @Query("SELECT * FROM kanji_words")
    suspend fun getAllWords(): List<KanjiWordEntity>

    @Query("UPDATE kanji_words SET word = :word, reading = :reading, meaning = :meaning WHERE id = :wordId")
    suspend fun updateWordFields(wordId: Long, word: String, reading: String, meaning: String)

    @Query("DELETE FROM kanji_words WHERE id = :wordId")
    suspend fun deleteWordById(wordId: Long)
}
