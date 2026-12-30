package com.example.n1readinglock.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.ContentSource
import com.example.n1readinglock.data.DashboardStats
import com.example.n1readinglock.data.JlptCountdownInfo
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.StudySessionRecord
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.scheduler.PermissionHelper
import com.example.n1readinglock.scheduler.PermissionStatusSnapshot
import com.example.n1readinglock.scheduler.ScheduleCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class HomeUiState(
    val nextDateDisplay: String = "",
    val nextSlot: StudySlot = StudySlot.MORNING,
    val countdownText: String = "00:00:00",
    val nextReadingDateDisplay: String = "",
    val nextReadingSlot: StudySlot = StudySlot.MORNING,
    val nextReadingCountdownText: String = "00:00:00",
    val isNextSessionPrefetched: Boolean = false,
    val isPrefetching: Boolean = false,
    val hasApiKey: Boolean = false,
    val prefetchMessage: String? = null,
    val permissions: PermissionStatusSnapshot = PermissionStatusSnapshot(
        hasNotificationPermission = false,
        canScheduleExactAlarms = false,
        canDrawOverlays = false,
        canUseFullScreenIntent = false
    ),
    val translationLoadingIds: Set<Long> = emptySet(),
    val translationErrors: Map<Long, String> = emptyMap(),
    val explainingQuestionKeys: Set<String> = emptySet(),
    val explanationErrors: Map<String, String> = emptyMap()
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as N1ReadingLockApp
    private val repository = app.repository
    private val statsRepository = app.studyStatsRepository

    private val _uiState = MutableStateFlow(HomeUiState(hasApiKey = repository.hasApiKey))
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val history: StateFlow<List<StudySessionRecord>> = repository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val dashboardStats: StateFlow<DashboardStats> = statsRepository.observeDashboardStats()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DashboardStats(
                jlptCountdown = JlptCountdownInfo(
                    daysRemaining = 190,
                    totalDays = 190,
                    elapsedDays = 0,
                    progress = 0f
                ),
                dayStreak = 0,
                todayCompletedCount = 0,
                todayTotalCount = 3,
                weekSchedule = emptyList(),
                pendingMandatorySlotsToday = emptyList(),
                kanjiBestStreak = statsRepository.kanjiBestStreak.value,
                grammarBestStreak = statsRepository.grammarBestStreak.value
            )
        )

    init {
        refreshPermissions()
        viewModelScope.launch {
            repository.cleanupOldSessions()
            updateCountdownAndPrefetchState()
        }
        viewModelScope.launch {
            var tickCount = 0
            while (isActive) {
                updateCountdownTick()
                tickCount++
                if (tickCount % 30 == 0) {
                    statsRepository.triggerRefresh()
                }
                delay(1_000L)
            }
        }
    }

    fun refreshPermissions() {
        _uiState.update { it.copy(permissions = PermissionHelper.snapshot(app)) }
    }

    fun refreshDashboard() {
        statsRepository.triggerRefresh()
        viewModelScope.launch {
            updateCountdownAndPrefetchState()
        }
    }

    fun prefetchNow() {
        if (_uiState.value.isPrefetching) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPrefetching = true, prefetchMessage = null) }
            val result = repository.prefetchNextSession()
            val isSaved = !(result.source == ContentSource.FALLBACK && repository.hasApiKey)
            val message = when {
                result.source == ContentSource.GEMINI -> "AI（gemini-helium）で次回分の問題を準備しました"
                result.source == ContentSource.CACHE -> "次回分の問題はすでに準備済みです"
                !isSaved -> "AI生成に失敗したため保存しませんでした。しばらくしてから再度お試しください"
                else -> result.notice ?: "予備問題を準備しました"
            }
            _uiState.update {
                it.copy(
                    isPrefetching = false,
                    isNextSessionPrefetched = isSaved || it.isNextSessionPrefetched,
                    prefetchMessage = message
                )
            }
        }
    }

    fun clearPrefetchMessage() {
        _uiState.update { it.copy(prefetchMessage = null) }
    }

    fun requestArticleTranslation(article: ReadingArticle) {
        if (article.id <= 0L || article.translationVi.isNotBlank()) return
        if (article.id in _uiState.value.translationLoadingIds) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    translationLoadingIds = it.translationLoadingIds + article.id,
                    translationErrors = it.translationErrors - article.id
                )
            }
            val result = repository.translateAndSaveArticle(article)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            translationLoadingIds = it.translationLoadingIds - article.id,
                            translationErrors = it.translationErrors - article.id
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            translationLoadingIds = it.translationLoadingIds - article.id,
                            translationErrors = it.translationErrors + (
                                article.id to (error.message?.take(80) ?: "翻訳に失敗しました")
                            )
                        )
                    }
                }
            )
        }
    }

    fun requestQuestionExplanation(article: ReadingArticle, questionIndex: Int) {
        val question = article.questions.getOrNull(questionIndex) ?: return
        if (question.explanation.isNotBlank()) return
        val key = "${article.id}_$questionIndex"
        if (key in _uiState.value.explainingQuestionKeys) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    explainingQuestionKeys = it.explainingQuestionKeys + key,
                    explanationErrors = it.explanationErrors - key
                )
            }
            val result = repository.explainAndSaveQuestion(article, questionIndex)
            result.fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            explainingQuestionKeys = it.explainingQuestionKeys - key,
                            explanationErrors = it.explanationErrors - key
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            explainingQuestionKeys = it.explainingQuestionKeys - key,
                            explanationErrors = it.explanationErrors + (
                                key to (error.message?.take(100) ?: "解説の取得に失敗しました")
                            )
                        )
                    }
                }
            )
        }
    }

    private suspend fun updateCountdownAndPrefetchState() {
        val now = System.currentTimeMillis()
        val next = ScheduleCalculator.computeNextOccurrence(now)
        val nextReading = ScheduleCalculator.computeNextReadingOccurrence(now)
        val prefetched = repository.isSessionPrefetched(nextReading.dateString, nextReading.slot)
        _uiState.update {
            it.copy(
                nextDateDisplay = ScheduleCalculator.formatDisplayDate(next.dateString),
                nextSlot = next.slot,
                countdownText = ScheduleCalculator.formatCountdown(next.triggerAtMillis - now),
                nextReadingDateDisplay = ScheduleCalculator.formatDisplayDate(nextReading.dateString),
                nextReadingSlot = nextReading.slot,
                nextReadingCountdownText = ScheduleCalculator.formatCountdown(nextReading.triggerAtMillis - now),
                isNextSessionPrefetched = prefetched
            )
        }
    }

    private fun updateCountdownTick() {
        val now = System.currentTimeMillis()
        val next = ScheduleCalculator.computeNextOccurrence(now)
        val nextReading = ScheduleCalculator.computeNextReadingOccurrence(now)
        _uiState.update {
            it.copy(
                nextDateDisplay = ScheduleCalculator.formatDisplayDate(next.dateString),
                nextSlot = next.slot,
                countdownText = ScheduleCalculator.formatCountdown(next.triggerAtMillis - now),
                nextReadingDateDisplay = ScheduleCalculator.formatDisplayDate(nextReading.dateString),
                nextReadingSlot = nextReading.slot,
                nextReadingCountdownText = ScheduleCalculator.formatCountdown(nextReading.triggerAtMillis - now)
            )
        }
    }
}
