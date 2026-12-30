package com.example.n1readinglock.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class GrammarWithExamples(
    @Embedded val entry: GrammarEntity,
    @Relation(
        parentColumn = "pattern",
        entityColumn = "pattern"
    )
    val examples: List<GrammarExampleEntity>
)

@Dao
interface GrammarDao {

    @Transaction
    @Query("SELECT * FROM grammar_entries ORDER BY jlptLevel DESC, pattern ASC")
    fun observeAllGrammarWithExamples(): Flow<List<GrammarWithExamples>>

    @Transaction
    @Query("SELECT * FROM grammar_entries ORDER BY jlptLevel DESC, pattern ASC")
    suspend fun getAllGrammarWithExamples(): List<GrammarWithExamples>

    @Transaction
    @Query("SELECT * FROM grammar_entries WHERE pattern = :pattern LIMIT 1")
    suspend fun getGrammarWithExamples(pattern: String): GrammarWithExamples?

    @Query("SELECT COUNT(*) FROM grammar_entries")
    suspend fun countGrammar(): Int

    @Query("SELECT COUNT(*) FROM grammar_entries WHERE aiEnriched = 1")
    suspend fun countEnriched(): Int

    @Query(
        "SELECT * FROM grammar_entries WHERE aiEnriched = 0 " +
            "ORDER BY jlptLevel DESC, pattern ASC " +
            "LIMIT :limit"
    )
    suspend fun getUnenrichedBatch(limit: Int): List<GrammarEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGrammarIgnore(entries: List<GrammarEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrammar(entry: GrammarEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExamplesIgnore(examples: List<GrammarExampleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamplesReplace(examples: List<GrammarExampleEntity>)

    @Query("DELETE FROM grammar_examples WHERE pattern = :pattern")
    suspend fun deleteExamplesForPattern(pattern: String)

    @Query("DELETE FROM grammar_entries WHERE pattern = :pattern")
    suspend fun deleteGrammar(pattern: String)

    @Query("UPDATE grammar_entries SET mastery = :mastery, updatedAt = :updatedAt WHERE pattern = :pattern")
    suspend fun updateMastery(pattern: String, mastery: String, updatedAt: Long)

    @Query(
        "UPDATE grammar_entries SET meaningVi = :meaningVi, explanationVi = :explanationVi, " +
            "aiEnriched = :aiEnriched, updatedAt = :updatedAt WHERE pattern = :pattern"
    )
    suspend fun updateGrammarAi(
        pattern: String,
        meaningVi: String,
        explanationVi: String,
        aiEnriched: Boolean,
        updatedAt: Long
    )

    @Query(
        "UPDATE grammar_examples SET meaningVi = :meaningVi " +
            "WHERE pattern = :pattern AND orderIndex = :orderIndex"
    )
    suspend fun updateExampleMeaningVi(
        pattern: String,
        orderIndex: Int,
        meaningVi: String
    )
}
