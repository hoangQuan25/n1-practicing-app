package com.example.n1readinglock.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class SessionWithArticles(
    @Embedded val session: StudySessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val articles: List<ArticleEntity>
)

@Dao
interface StudyDao {

    @Transaction
    @Query("SELECT * FROM study_sessions ORDER BY dateString DESC, slot DESC, createdAt DESC")
    fun observeAllSessionsWithArticles(): Flow<List<SessionWithArticles>>

    @Transaction
    @Query("SELECT * FROM study_sessions WHERE dateString = :dateString AND slot = :slot LIMIT 1")
    suspend fun getSessionByDateAndSlot(dateString: String, slot: String): SessionWithArticles?

    @Transaction
    @Query("SELECT * FROM study_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionWithArticles(sessionId: Long): SessionWithArticles?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArticles(articles: List<ArticleEntity>): List<Long>

    @Query("UPDATE study_sessions SET isCompleted = :completed WHERE id = :sessionId")
    suspend fun updateSessionCompleted(sessionId: Long, completed: Boolean)

    @Query(
        "UPDATE articles SET title = :title, content = :content, " +
            "difficultWordsJson = :difficultWordsJson, questionsJson = :questionsJson, " +
            "translationVi = '' " +
            "WHERE id = :articleId"
    )
    suspend fun updateArticleContent(
        articleId: Long,
        title: String,
        content: String,
        difficultWordsJson: String,
        questionsJson: String
    )

    @Query("UPDATE articles SET difficultWordsJson = :difficultWordsJson WHERE id = :articleId")
    suspend fun updateArticleDifficultWords(
        articleId: Long,
        difficultWordsJson: String
    )

    @Query("UPDATE articles SET translationVi = :translationVi WHERE id = :articleId")
    suspend fun updateArticleTranslation(
        articleId: Long,
        translationVi: String
    )

    @Query("UPDATE articles SET questionsJson = :questionsJson WHERE id = :articleId")
    suspend fun updateArticleQuestions(
        articleId: Long,
        questionsJson: String
    )

    @Query("SELECT COUNT(DISTINCT dateString) FROM study_sessions")
    suspend fun countDistinctDays(): Int

    @Query("SELECT dayNumber FROM study_sessions WHERE dateString = :dateString LIMIT 1")
    suspend fun findDayNumberForDate(dateString: String): Int?

    @Query("SELECT COALESCE(MAX(dayNumber), 0) FROM study_sessions")
    suspend fun getMaxDayNumber(): Int

    @Query("DELETE FROM study_sessions WHERE createdAt < :cutoffMillis")
    suspend fun deleteSessionsOlderThan(cutoffMillis: Long): Int

    @Query(
        "SELECT a.title FROM articles a " +
            "INNER JOIN study_sessions s ON a.sessionId = s.id " +
            "ORDER BY s.createdAt DESC, a.id DESC " +
            "LIMIT :limit"
    )
    suspend fun getRecentArticleTitles(limit: Int = 20): List<String>

    @Query("SELECT * FROM study_sessions WHERE isCompleted = 0 ORDER BY dateString ASC, slot ASC LIMIT 1")
    @Transaction
    suspend fun getOldestIncompleteSession(): SessionWithArticles?
}
