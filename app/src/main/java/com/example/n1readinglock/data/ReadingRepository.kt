package com.example.n1readinglock.data

import android.content.Context
import com.example.n1readinglock.data.local.ArticleEntity
import com.example.n1readinglock.data.local.JsonCodec
import com.example.n1readinglock.data.local.SessionWithArticles
import com.example.n1readinglock.data.local.StudyDao
import com.example.n1readinglock.data.local.StudySessionEntity
import com.example.n1readinglock.data.remote.GeminiApiClient
import com.example.n1readinglock.data.remote.GeminiPrompts
import com.example.n1readinglock.model.ArticleCategory
import com.example.n1readinglock.model.DifficultWord
import com.example.n1readinglock.model.QuizQuestion
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.StudySessionRecord
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.VocabLookupResult
import com.example.n1readinglock.scheduler.ScheduleCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class ContentSource {
    GEMINI,
    FALLBACK,
    CACHE
}

data class SessionLoadResult(
    val session: StudySessionRecord,
    val source: ContentSource,
    val notice: String? = null
)

data class ArticleReplacementResult(
    val article: ReadingArticle,
    val source: ContentSource,
    val notice: String? = null
)

class ReadingRepository(
    context: Context,
    private val dao: StudyDao,
    private val geminiClient: GeminiApiClient = GeminiApiClient()
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val sessionMutex = Mutex()

    val hasApiKey: Boolean
        get() = geminiClient.hasApiKey

    fun observeHistory(): Flow<List<StudySessionRecord>> {
        return dao.observeAllSessionsWithArticles().map { list ->
            list.map { it.toDomain() }
        }
    }

    suspend fun cleanupOldSessions(): Int = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - RETENTION_MILLIS
        dao.deleteSessionsOlderThan(cutoff)
    }

    suspend fun isSessionPrefetched(dateString: String, slot: StudySlot): Boolean =
        withContext(Dispatchers.IO) {
            val existing = dao.getSessionByDateAndSlot(dateString, slot.timeLabel)
            existing != null && existing.articles.size >= 2
        }

    suspend fun getSessionRecord(sessionId: Long): StudySessionRecord? =
        withContext(Dispatchers.IO) {
            dao.getSessionWithArticles(sessionId)?.toDomain()
        }

    suspend fun getOrCreateSession(
        dateString: String,
        slot: StudySlot,
        allowNetwork: Boolean = true,
        persistFallbackIfFailed: Boolean = true
    ): SessionLoadResult = sessionMutex.withLock {
        withContext(Dispatchers.IO) {
            val existing = dao.getSessionByDateAndSlot(dateString, slot.timeLabel)
            if (existing != null && existing.articles.size >= 2) {
                return@withContext SessionLoadResult(
                    session = existing.toDomain(),
                    source = ContentSource.CACHE
                )
            }

        val recentTitles = dao.getRecentArticleTitles(20)
        val avoidTitles = (existing?.articles?.map { it.title }.orEmpty() + recentTitles).distinct()
        val (articles, source, notice) = fetchArticlesPair(
            slot = slot,
            allowNetwork = allowNetwork,
            avoidTitles = avoidTitles
        )

        if (!persistFallbackIfFailed && source == ContentSource.FALLBACK && geminiClient.hasApiKey) {
            return@withContext SessionLoadResult(
                session = StudySessionRecord(
                    id = 0L,
                    dateString = dateString,
                    slot = slot,
                    dayNumber = 0,
                    isCompleted = false,
                    createdAt = System.currentTimeMillis(),
                    articles = articles.map { it.copy(id = 0L, sessionId = 0L) }
                ),
                source = source,
                notice = notice
            )
        }

        val savedSession = if (existing != null) {
            if (existing.articles.isEmpty()) {
                dao.insertArticles(articles.map { it.toEntity(existing.session.id) })
            }
            dao.getSessionWithArticles(existing.session.id)!!
        } else {
            val dayNumber = resolveDayNumber(dateString)
            val sessionId = dao.insertSession(
                StudySessionEntity(
                    dateString = dateString,
                    slot = slot.timeLabel,
                    dayNumber = dayNumber,
                    isCompleted = false,
                    createdAt = System.currentTimeMillis()
                )
            )
            dao.insertArticles(articles.map { it.toEntity(sessionId) })
            dao.getSessionWithArticles(sessionId)!!
        }

        prefs.edit().putString(KEY_LAST_SOURCE, source.name).apply()
        SessionLoadResult(
            session = savedSession.toDomain(),
            source = source,
            notice = notice
        )
        }
    }

    suspend fun createEphemeralTestSession(
        dateString: String,
        slot: StudySlot
    ): SessionLoadResult = withContext(Dispatchers.IO) {
        val recentTitles = dao.getRecentArticleTitles(20)
        val (articles, source, notice) = fetchArticlesPair(
            slot = slot,
            allowNetwork = true,
            avoidTitles = recentTitles
        )
        val ephemeralArticles = articles.map { it.copy(id = 0L, sessionId = 0L) }
        SessionLoadResult(
            session = StudySessionRecord(
                id = 0L,
                dateString = dateString,
                slot = slot,
                dayNumber = 0,
                isCompleted = false,
                createdAt = System.currentTimeMillis(),
                articles = ephemeralArticles
            ),
            source = source,
            notice = notice
        )
    }

    suspend fun prefetchNextSession(): SessionLoadResult = withContext(Dispatchers.IO) {
        val next = ScheduleCalculator.computeNextReadingOccurrence()
        getOrCreateSession(
            dateString = next.dateString,
            slot = next.slot,
            allowNetwork = true,
            persistFallbackIfFailed = false
        )
    }

    suspend fun replaceArticleWithFresh(
        sessionId: Long,
        articleToReplace: ReadingArticle,
        avoidTitles: List<String>
    ): ArticleReplacementResult = withContext(Dispatchers.IO) {
        val (replacement, source, notice) = if (!geminiClient.hasApiKey) {
            Triple(
                FallbackContentProvider.pickOne(articleToReplace.category, avoidTitles),
                ContentSource.FALLBACK,
                "APIキー未設定のため予備問題を表示しています"
            )
        } else {
            val combinedAvoid = (avoidTitles + dao.getRecentArticleTitles(20)).distinct()
            val forcedTopic = drawNextTopic(articleToReplace.category, combinedAvoid)
            val aiResult = geminiClient.generateSingleArticle(
                category = articleToReplace.category,
                avoidTitles = combinedAvoid,
                avoidTopicSnippet = articleToReplace.content.take(120),
                forcedTopic = forcedTopic
            )
            aiResult.fold(
                onSuccess = { Triple(it, ContentSource.GEMINI, null) },
                onFailure = { error ->
                    Triple(
                        FallbackContentProvider.pickOne(articleToReplace.category, combinedAvoid),
                        ContentSource.FALLBACK,
                        "AI生成に失敗したため予備問題を表示しています（${error.message?.take(96) ?: "通信エラー"}）"
                    )
                }
            )
        }

        if (articleToReplace.id > 0L) {
            dao.updateArticleContent(
                articleId = articleToReplace.id,
                title = replacement.title,
                content = replacement.content,
                difficultWordsJson = JsonCodec.encodeDifficultWords(replacement.difficultWords),
                questionsJson = JsonCodec.encodeQuestions(replacement.questions)
            )
        }
        ArticleReplacementResult(
            article = replacement.copy(
                id = articleToReplace.id,
                sessionId = sessionId,
                category = articleToReplace.category
            ),
            source = source,
            notice = notice
        )
    }

    suspend fun lookupAndSaveVocabulary(
        article: ReadingArticle,
        query: String
    ): Result<Pair<VocabLookupResult, List<DifficultWord>>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim().take(10)
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("語句を入力してください"))
        }
        if (!geminiClient.hasApiKey) {
            return@withContext Result.failure(IllegalStateException("APIキーが未設定のため辞書検索できません"))
        }

        geminiClient.lookupVocabulary(trimmed, article.content).map { lookup ->
            if (lookup.isMatchedInContent) {
                val added = lookup.toArticleWord()
                val updatedWords = article.difficultWords
                    .filterNot { it.word == added.word } + added
                if (article.id > 0L) {
                    dao.updateArticleDifficultWords(
                        articleId = article.id,
                        difficultWordsJson = JsonCodec.encodeDifficultWords(updatedWords)
                    )
                }
                lookup to updatedWords
            } else {
                lookup to article.difficultWords
            }
        }
    }

    suspend fun translateAndSaveArticle(article: ReadingArticle): Result<String> =
        withContext(Dispatchers.IO) {
            if (article.translationVi.isNotBlank()) {
                return@withContext Result.success(article.translationVi)
            }
            if (!geminiClient.hasApiKey) {
                return@withContext Result.failure(
                    IllegalStateException("APIキーが未設定のため翻訳できません")
                )
            }
            geminiClient.translateArticleToVietnamese(
                title = article.title,
                content = article.content
            ).onSuccess { translation ->
                if (article.id > 0L) {
                    dao.updateArticleTranslation(
                        articleId = article.id,
                        translationVi = translation
                    )
                }
            }
        }

    suspend fun explainAndSaveQuestion(
        article: ReadingArticle,
        questionIndex: Int
    ): Result<Pair<String, List<QuizQuestion>>> = withContext(Dispatchers.IO) {
        val question = article.questions.getOrNull(questionIndex)
            ?: return@withContext Result.failure(IllegalArgumentException("設問が見つかりません"))
        if (question.explanation.isNotBlank()) {
            return@withContext Result.success(question.explanation to article.questions)
        }
        if (!geminiClient.hasApiKey) {
            return@withContext Result.failure(
                IllegalStateException("APIキーが未設定のため解説を取得できません")
            )
        }
        geminiClient.explainQuestion(
            articleContent = article.content,
            question = question
        ).map { explanation ->
            val updatedQuestions = article.questions.toMutableList()
            updatedQuestions[questionIndex] = question.copy(explanation = explanation)
            if (article.id > 0L) {
                dao.updateArticleQuestions(
                    articleId = article.id,
                    questionsJson = JsonCodec.encodeQuestions(updatedQuestions)
                )
            }
            explanation to updatedQuestions
        }
    }

    suspend fun markSessionCompleted(sessionId: Long) = withContext(Dispatchers.IO) {
        dao.updateSessionCompleted(sessionId, true)
    }

    private suspend fun fetchArticlesPair(
        slot: StudySlot,
        allowNetwork: Boolean,
        avoidTitles: List<String>
    ): Triple<List<ReadingArticle>, ContentSource, String?> {
        if (!allowNetwork) {
            return Triple(
                FallbackContentProvider.pickSessionArticles(avoidTitles),
                ContentSource.FALLBACK,
                "オフラインのため準備済みの問題を表示しています"
            )
        }
        if (!geminiClient.hasApiKey) {
            return Triple(
                FallbackContentProvider.pickSessionArticles(avoidTitles),
                ContentSource.FALLBACK,
                "APIキー未設定のためサンプル問題を表示しています"
            )
        }
        val forcedLitTopic = drawNextTopic(ArticleCategory.LITERATURE_PHILOSOPHY, avoidTitles)
        val forcedNewsTopic = drawNextTopic(ArticleCategory.NEWS, avoidTitles)
        val result = geminiClient.generateSession(
            slot = slot,
            avoidTitles = avoidTitles,
            forcedLitTopic = forcedLitTopic,
            forcedNewsTopic = forcedNewsTopic
        )
        return result.fold(
            onSuccess = { payload ->
                Triple(payload.articles, ContentSource.GEMINI, null)
            },
            onFailure = { error ->
                Triple(
                    FallbackContentProvider.pickSessionArticles(avoidTitles),
                    ContentSource.FALLBACK,
                    "AI生成に失敗したため予備問題を表示しています（${error.message?.take(96) ?: "通信エラー"}）"
                )
            }
        )
    }

    private fun drawNextTopic(
        category: ArticleCategory,
        avoidTitles: List<String>
    ): String = synchronized(topicBagLock) {
        val pool = when (category) {
            ArticleCategory.LITERATURE_PHILOSOPHY -> GeminiPrompts.literatureSubTopics
            ArticleCategory.NEWS -> GeminiPrompts.newsSubTopics
        }
        val key = when (category) {
            ArticleCategory.LITERATURE_PHILOSOPHY -> KEY_TOPIC_BAG_LIT
            ArticleCategory.NEWS -> KEY_TOPIC_BAG_NEWS
        }
        val remaining = JsonCodec.decodeStringList(prefs.getString(key, "[]").orEmpty())
            .mapNotNull { it.toIntOrNull() }
            .filter { it in pool.indices }
            .toMutableList()

        if (remaining.isEmpty()) {
            val joinedAvoid = avoidTitles.joinToString(" ")
            val shuffled = pool.indices.shuffled()
            // Push topics that overlap recent titles to the back of the fresh bag
            val (matchingRecent, fresh) = shuffled.partition { idx ->
                pool[idx].second.any { kw -> joinedAvoid.contains(kw) }
            }
            remaining.addAll(fresh)
            remaining.addAll(matchingRecent)
        }

        val chosenIndex = remaining.removeAt(0)
        prefs.edit()
            .putString(key, JsonCodec.encodeStringList(remaining.map { it.toString() }))
            .apply()
        pool[chosenIndex].first
    }

    private suspend fun resolveDayNumber(dateString: String): Int {
        dao.findDayNumberForDate(dateString)?.let { return it }
        val maxDay = dao.getMaxDayNumber()
        return if (maxDay in 1..9) maxDay + 1 else (maxDay % 10) + 1
    }

    private fun SessionWithArticles.toDomain(): StudySessionRecord {
        val sortedArticles = sortArticles(articles).map { it.toDomain() }
        return StudySessionRecord(
            id = session.id,
            dateString = session.dateString,
            slot = StudySlot.fromTimeLabel(session.slot),
            dayNumber = session.dayNumber,
            isCompleted = session.isCompleted,
            createdAt = session.createdAt,
            articles = sortedArticles
        )
    }

    private fun sortArticles(articles: List<ArticleEntity>): List<ArticleEntity> {
        return articles.sortedBy {
            when (ArticleCategory.fromWireName(it.category)) {
                ArticleCategory.LITERATURE_PHILOSOPHY -> 0
                ArticleCategory.NEWS -> 1
            }
        }
    }

    private fun ArticleEntity.toDomain(): ReadingArticle = ReadingArticle(
        id = id,
        sessionId = sessionId,
        category = ArticleCategory.fromWireName(category),
        title = title,
        content = content,
        difficultWords = JsonCodec.decodeDifficultWords(difficultWordsJson),
        questions = JsonCodec.decodeQuestions(questionsJson),
        translationVi = translationVi
    )

    private fun ReadingArticle.toEntity(sessionId: Long): ArticleEntity = ArticleEntity(
        sessionId = sessionId,
        category = category.wireName,
        title = title,
        content = content,
        difficultWordsJson = JsonCodec.encodeDifficultWords(difficultWords),
        questionsJson = JsonCodec.encodeQuestions(questions),
        translationVi = translationVi
    )

    companion object {
        private val topicBagLock = Any()
        private const val RETENTION_MILLIS = 10L * 24L * 60L * 60L * 1_000L
        private const val PREFS_NAME = "n1_reading_lock_prefs"
        private const val KEY_LAST_SOURCE = "last_content_source"
        private const val KEY_TOPIC_BAG_LIT = "topic_bag_lit"
        private const val KEY_TOPIC_BAG_NEWS = "topic_bag_news"
    }
}
