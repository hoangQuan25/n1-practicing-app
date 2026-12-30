package com.example.n1readinglock.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.ContentSource
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.VocabLookupResult
import com.example.n1readinglock.scheduler.ScheduleCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ArticleEvalState {
    ANSWERING,
    PASSED,
    FAILED_ALL
}

data class StudyUiState(
    val isLoading: Boolean = true,
    val isReplacingArticle: Boolean = false,
    val sessionId: Long = 0L,
    val dateString: String = "",
    val slot: StudySlot = StudySlot.MORNING,
    val articles: List<ReadingArticle> = emptyList(),
    val currentArticleIndex: Int = 0,
    val firstArticlePassed: Boolean = false,
    val secondArticlePassed: Boolean = false,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val evalState: ArticleEvalState = ArticleEvalState.ANSWERING,
    val correctCount: Int = 0,
    val sessionUnlocked: Boolean = false,
    val contentSource: ContentSource = ContentSource.CACHE,
    val statusNotice: String? = null,
    val seenTitles: List<String> = emptyList(),
    val isTest: Boolean = false,
    val canEmergencyExit: Boolean = false,
    val isLookupDialogOpen: Boolean = false,
    val lookupQuery: String = "",
    val isLookingUpWord: Boolean = false,
    val lookupResult: VocabLookupResult? = null,
    val lookupError: String? = null,
    val explainingQuestionIndices: Set<Int> = emptySet(),
    val explanationErrors: Map<Int, String> = emptyMap()
) {
    val currentArticle: ReadingArticle?
        get() = articles.getOrNull(currentArticleIndex)

    val canSubmit: Boolean
        get() {
            val qCount = currentArticle?.questions?.size ?: 0
            return qCount > 0 && selectedAnswers.size == qCount && evalState == ArticleEvalState.ANSWERING
        }
}

class StudyViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as N1ReadingLockApp
    private val repository = app.repository
    private val statsRepository = app.studyStatsRepository

    private val _uiState = MutableStateFlow(StudyUiState())
    val uiState: StateFlow<StudyUiState> = _uiState.asStateFlow()

    private var loadedKey: String? = null

    fun loadSession(dateString: String, slotLabel: String, isTest: Boolean) {
        val key = "$dateString|$slotLabel|$isTest"
        if (loadedKey == key && !_uiState.value.isLoading && _uiState.value.articles.isNotEmpty()) {
            return
        }
        loadedKey = key
        val slot = StudySlot.fromTimeLabel(slotLabel)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    dateString = dateString,
                    slot = slot,
                    isTest = isTest,
                    sessionUnlocked = false,
                    firstArticlePassed = false,
                    secondArticlePassed = false,
                    currentArticleIndex = 0,
                    selectedAnswers = emptyMap(),
                    evalState = ArticleEvalState.ANSWERING,
                    statusNotice = null,
                    isLookupDialogOpen = false,
                    lookupQuery = "",
                    lookupResult = null,
                    lookupError = null,
                    explainingQuestionIndices = emptySet(),
                    explanationErrors = emptyMap()
                )
            }

            val resolvedDate = if (dateString.isBlank()) {
                ScheduleCalculator.formatDate(System.currentTimeMillis())
            } else {
                dateString
            }
            val result = if (isTest) {
                repository.createEphemeralTestSession(
                    dateString = resolvedDate,
                    slot = slot
                )
            } else {
                repository.getOrCreateSession(
                    dateString = resolvedDate,
                    slot = slot,
                    allowNetwork = true
                )
            }

            val canEmergency = if (isTest) false else statsRepository.getCurrentDayStreak() >= 1
            _uiState.update {
                it.copy(
                    isLoading = false,
                    sessionId = result.session.id,
                    dateString = result.session.dateString,
                    slot = result.session.slot,
                    articles = result.session.articles,
                    currentArticleIndex = 0,
                    contentSource = result.source,
                    statusNotice = result.notice,
                    seenTitles = result.session.articles.map { article -> article.title },
                    canEmergencyExit = canEmergency
                )
            }
        }
    }

    fun triggerEmergencyExit(onFinished: () -> Unit) {
        val state = _uiState.value
        if (state.isTest || !state.canEmergencyExit) {
            onFinished()
            return
        }
        viewModelScope.launch {
            val resolvedDate = state.dateString.ifBlank {
                ScheduleCalculator.formatDate(System.currentTimeMillis())
            }
            statsRepository.markSlotEmergencyExit(resolvedDate, state.slot)
            onFinished()
        }
    }

    fun selectAnswer(questionIndex: Int, optionIndex: Int) {
        if (_uiState.value.evalState != ArticleEvalState.ANSWERING) return
        _uiState.update { state ->
            state.copy(selectedAnswers = state.selectedAnswers + (questionIndex to optionIndex))
        }
    }

    fun submitCurrentArticle() {
        val state = _uiState.value
        val article = state.currentArticle ?: return
        if (!state.canSubmit) return

        val correct = article.questions.withIndex().count { (idx, q) ->
            state.selectedAnswers[idx] == q.correctIndex
        }
        val passed = correct >= 1

        if (passed) {
            val isFirst = state.currentArticleIndex == 0
            val isSecond = state.currentArticleIndex == 1
            val allUnlocked = isSecond || state.articles.size == 1

            _uiState.update {
                it.copy(
                    correctCount = correct,
                    evalState = ArticleEvalState.PASSED,
                    firstArticlePassed = it.firstArticlePassed || isFirst,
                    secondArticlePassed = it.secondArticlePassed || isSecond,
                    sessionUnlocked = allUnlocked
                )
            }

            if (allUnlocked) {
                viewModelScope.launch {
                    if (state.sessionId > 0L) {
                        repository.markSessionCompleted(state.sessionId)
                    }
                    if (!state.isTest) {
                        val resolvedDate = state.dateString.ifBlank {
                            ScheduleCalculator.formatDate(System.currentTimeMillis())
                        }
                        statsRepository.markSlotCompleted(resolvedDate, state.slot)
                    }
                }
            }
        } else {
            _uiState.update {
                it.copy(
                    correctCount = 0,
                    evalState = ArticleEvalState.FAILED_ALL
                )
            }
        }
    }

    fun goToSecondArticle() {
        val state = _uiState.value
        if (state.evalState != ArticleEvalState.PASSED || state.currentArticleIndex >= state.articles.lastIndex) {
            return
        }
        _uiState.update {
            it.copy(
                currentArticleIndex = 1,
                selectedAnswers = emptyMap(),
                evalState = ArticleEvalState.ANSWERING,
                correctCount = 0,
                isLookupDialogOpen = false,
                lookupQuery = "",
                lookupResult = null,
                lookupError = null,
                explainingQuestionIndices = emptySet(),
                explanationErrors = emptyMap()
            )
        }
    }

    fun loadReplacementArticle() {
        val state = _uiState.value
        val current = state.currentArticle ?: return
        if (state.isReplacingArticle) return

        viewModelScope.launch {
            _uiState.update { it.copy(isReplacingArticle = true, statusNotice = null) }
            val result = repository.replaceArticleWithFresh(
                sessionId = state.sessionId,
                articleToReplace = current,
                avoidTitles = state.seenTitles
            )
            _uiState.update { latest ->
                val updatedList = latest.articles.toMutableList()
                if (latest.currentArticleIndex in updatedList.indices) {
                    updatedList[latest.currentArticleIndex] = result.article
                }
                latest.copy(
                    isReplacingArticle = false,
                    articles = updatedList,
                    selectedAnswers = emptyMap(),
                    evalState = ArticleEvalState.ANSWERING,
                    correctCount = 0,
                    contentSource = result.source,
                    statusNotice = result.notice,
                    seenTitles = (latest.seenTitles + result.article.title).distinct(),
                    isLookupDialogOpen = false,
                    lookupQuery = "",
                    lookupResult = null,
                    lookupError = null,
                    explainingQuestionIndices = emptySet(),
                    explanationErrors = emptyMap()
                )
            }
        }
    }

    fun openLookupDialog() {
        _uiState.update {
            it.copy(
                isLookupDialogOpen = true,
                lookupError = null
            )
        }
    }

    fun closeLookupDialog() {
        if (_uiState.value.isLookingUpWord) return
        _uiState.update {
            it.copy(
                isLookupDialogOpen = false,
                lookupError = null
            )
        }
    }

    fun updateLookupQuery(value: String) {
        val sanitized = value.replace("\n", "").replace("\r", "").take(MAX_LOOKUP_LENGTH)
        _uiState.update {
            it.copy(
                lookupQuery = sanitized,
                lookupError = null
            )
        }
    }

    fun lookupSelectedText(rawSelection: String) {
        val cleaned = rawSelection.replace("\n", "").replace("\r", "").trim()
        if (cleaned.isEmpty()) return
        val sanitized = cleaned.take(MAX_LOOKUP_LENGTH)
        val tooLong = cleaned.length > MAX_LOOKUP_LENGTH
        _uiState.update {
            it.copy(
                isLookupDialogOpen = true,
                lookupQuery = sanitized,
                lookupResult = null,
                lookupError = if (tooLong) {
                    "選択範囲が${MAX_LOOKUP_LENGTH}文字を超えたため先頭${MAX_LOOKUP_LENGTH}文字を入力しました"
                } else {
                    null
                }
            )
        }
        if (!tooLong) {
            submitLookupWord()
        }
    }

    fun submitLookupWord() {
        val state = _uiState.value
        val article = state.currentArticle ?: return
        val query = state.lookupQuery.trim()
        if (state.isLookingUpWord) return
        if (query.isEmpty()) {
            _uiState.update { it.copy(lookupError = "語句を入力してください") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLookingUpWord = true,
                    lookupError = null,
                    lookupResult = null
                )
            }
            val result = repository.lookupAndSaveVocabulary(article = article, query = query)
            result.fold(
                onSuccess = { (lookup, updatedWords) ->
                    _uiState.update { latest ->
                        val updatedList = latest.articles.toMutableList()
                        val idx = latest.articles.indexOfFirst { it.id == article.id && it.title == article.title }
                        if (lookup.isMatchedInContent && idx in updatedList.indices) {
                            updatedList[idx] = updatedList[idx].copy(difficultWords = updatedWords)
                        }
                        latest.copy(
                            isLookingUpWord = false,
                            articles = updatedList,
                            lookupResult = lookup,
                            lookupError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLookingUpWord = false,
                            lookupError = error.message?.take(80) ?: "検索に失敗しました"
                        )
                    }
                }
            )
        }
    }

    fun requestExplanation(questionIndex: Int) {
        val state = _uiState.value
        val article = state.currentArticle ?: return
        val question = article.questions.getOrNull(questionIndex) ?: return
        if (question.explanation.isNotBlank() || questionIndex in state.explainingQuestionIndices) {
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    explainingQuestionIndices = it.explainingQuestionIndices + questionIndex,
                    explanationErrors = it.explanationErrors - questionIndex
                )
            }
            val result = repository.explainAndSaveQuestion(article, questionIndex)
            result.fold(
                onSuccess = { (_, updatedQuestions) ->
                    _uiState.update { latest ->
                        val updatedList = latest.articles.toMutableList()
                        val idx = latest.articles.indexOfFirst {
                            it.id == article.id && it.title == article.title
                        }
                        if (idx in updatedList.indices) {
                            updatedList[idx] = updatedList[idx].copy(questions = updatedQuestions)
                        }
                        latest.copy(
                            articles = updatedList,
                            explainingQuestionIndices = latest.explainingQuestionIndices - questionIndex,
                            explanationErrors = latest.explanationErrors - questionIndex
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            explainingQuestionIndices = it.explainingQuestionIndices - questionIndex,
                            explanationErrors = it.explanationErrors + (
                                questionIndex to (error.message?.take(100) ?: "解説の取得に失敗しました")
                            )
                        )
                    }
                }
            )
        }
    }

    companion object {
        const val MAX_LOOKUP_LENGTH = 10
    }
}
