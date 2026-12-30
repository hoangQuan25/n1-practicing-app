package com.example.n1readinglock.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.KanjiQuizGenerator
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiQuizQuestion
import com.example.n1readinglock.model.KanjiQuizQuestionMode
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.scheduler.ScheduleCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil

data class QuizLockUiState(
    val isLoading: Boolean = true,
    val dateString: String = "",
    val slot: StudySlot = StudySlot.QUIZ,
    val questions: List<KanjiQuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val correctCount: Int = 0,
    val finished: Boolean = false,
    val unlocked: Boolean = false,
    val insufficientReason: String? = null,
    val attemptNumber: Int = 1,
    val isTest: Boolean = false,
    val canEmergencyExit: Boolean = false
) {
    val currentQuestion: KanjiQuizQuestion?
        get() = questions.getOrNull(currentIndex)

    val passThreshold: Int
        get() = if (questions.isEmpty()) 0 else ceil(questions.size * 0.9).toInt()

    val passed: Boolean
        get() = finished && questions.isNotEmpty() && correctCount >= passThreshold
}

class QuizLockViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as N1ReadingLockApp
    private val kanjiRepository = app.kanjiRepository
    private val statsRepository = app.studyStatsRepository

    private var cachedAllKanji: List<KanjiRecord> = emptyList()
    private var loaded = false

    private val _uiState = MutableStateFlow(QuizLockUiState())
    val uiState: StateFlow<QuizLockUiState> = _uiState.asStateFlow()

    fun loadQuiz(
        dateString: String,
        slot: StudySlot,
        isTest: Boolean,
        forceReload: Boolean = false
    ) {
        if (loaded && !forceReload) return
        loaded = true
        val resolvedDate = dateString.ifBlank { ScheduleCalculator.formatDate(System.currentTimeMillis()) }

        viewModelScope.launch {
            val canEmergency = if (isTest) false else statsRepository.getCurrentDayStreak() >= 1
            _uiState.update {
                it.copy(
                    isLoading = true,
                    dateString = resolvedDate,
                    slot = slot,
                    isTest = isTest,
                    canEmergencyExit = canEmergency,
                    insufficientReason = null
                )
            }
            cachedAllKanji = kanjiRepository.getAllSnapshot()
            startNewRound(
                dateString = resolvedDate,
                slot = slot,
                attemptNumber = 1,
                isTest = isTest,
                canEmergencyExit = canEmergency
            )
        }
    }

    fun retryWithNewSet() {
        val cur = _uiState.value
        val nextAttempt = cur.attemptNumber + 1
        viewModelScope.launch {
            if (cachedAllKanji.isEmpty()) {
                cachedAllKanji = kanjiRepository.getAllSnapshot()
            }
            startNewRound(
                dateString = cur.dateString,
                slot = cur.slot,
                attemptNumber = nextAttempt,
                isTest = cur.isTest,
                canEmergencyExit = cur.canEmergencyExit
            )
        }
    }

    fun selectAnswer(optionIndex: Int) {
        _uiState.update { state ->
            if (state.isLoading || state.finished || state.selectedOptionIndex != null) {
                return@update state
            }
            val isCorrect = optionIndex == state.currentQuestion?.correctIndex
            state.copy(
                selectedOptionIndex = optionIndex,
                correctCount = state.correctCount + if (isCorrect) 1 else 0
            )
        }
    }

    fun nextQuestion() {
        var passedNow = false
        var passedDate = ""
        var passedSlot = StudySlot.QUIZ
        var wasTest = false

        _uiState.update { state ->
            if (state.isLoading || state.finished || state.selectedOptionIndex == null) {
                return@update state
            }
            val nextIdx = state.currentIndex + 1
            if (nextIdx >= state.questions.size) {
                val threshold = ceil(state.questions.size * 0.9).toInt()
                val isPassed = state.correctCount >= threshold
                if (isPassed) {
                    passedNow = true
                    passedDate = state.dateString
                    passedSlot = state.slot
                    wasTest = state.isTest
                }
                state.copy(
                    finished = true,
                    unlocked = isPassed
                )
            } else {
                state.copy(
                    currentIndex = nextIdx,
                    selectedOptionIndex = null
                )
            }
        }

        if (passedNow && !wasTest) {
            viewModelScope.launch {
                val resolvedDate = passedDate.ifBlank {
                    ScheduleCalculator.formatDate(System.currentTimeMillis())
                }
                statsRepository.markSlotCompleted(resolvedDate, passedSlot)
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

    private fun startNewRound(
        dateString: String,
        slot: StudySlot,
        attemptNumber: Int,
        isTest: Boolean,
        canEmergencyExit: Boolean
    ) {
        val source = cachedAllKanji.filter { it.familiarity in TARGET_FAMILIARITIES }
        val result = KanjiQuizGenerator.generate(
            sourceKanji = source,
            allKanjiPool = cachedAllKanji,
            mode = KanjiQuizQuestionMode.RANDOM,
            maxQuestions = LOCK_QUIZ_COUNT
        )

        if (result.questions.isEmpty()) {
            _uiState.update {
                QuizLockUiState(
                    isLoading = false,
                    dateString = dateString,
                    slot = slot,
                    unlocked = true,
                    insufficientReason = result.errorMessage
                        ?: "対象の漢字（緑・橙・赤）が不足しているためロックを解除します。",
                    attemptNumber = attemptNumber,
                    isTest = isTest,
                    canEmergencyExit = canEmergencyExit
                )
            }
            if (!isTest) {
                viewModelScope.launch {
                    statsRepository.markSlotCompleted(dateString, slot)
                }
            }
            return
        }

        _uiState.update {
            QuizLockUiState(
                isLoading = false,
                dateString = dateString,
                slot = slot,
                questions = result.questions,
                currentIndex = 0,
                selectedOptionIndex = null,
                correctCount = 0,
                finished = false,
                unlocked = false,
                insufficientReason = null,
                attemptNumber = attemptNumber,
                isTest = isTest,
                canEmergencyExit = canEmergencyExit
            )
        }
    }

    companion object {
        const val LOCK_QUIZ_COUNT = 20
        val TARGET_FAMILIARITIES = setOf(
            KanjiFamiliarity.GREEN,
            KanjiFamiliarity.ORANGE,
            KanjiFamiliarity.RED
        )
    }
}
