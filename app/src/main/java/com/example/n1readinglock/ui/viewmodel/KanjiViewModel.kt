package com.example.n1readinglock.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.KanjiQuizGenerator
import com.example.n1readinglock.data.KanjiRepository
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiQuizQuestion
import com.example.n1readinglock.model.KanjiQuizQuestionMode
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.KanjiWord
import com.example.n1readinglock.model.QuizTimerOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class KanjiQuizSessionState(
    val questions: List<KanjiQuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val timedOut: Boolean = false,
    val correctCount: Int = 0,
    val timerOption: QuizTimerOption = QuizTimerOption.NONE,
    val finished: Boolean = false,
    val isStreakMode: Boolean = false,
    val endedByMistake: Boolean = false,
    val isNewRecord: Boolean = false,
    val bestStreak: Int = 0
) {
    val currentQuestion: KanjiQuizQuestion?
        get() = questions.getOrNull(currentIndex)
}

data class KanjiUiState(
    val levelFilter: Int? = null, // null = ALL, 1 = N1, 2 = N2, 0 = OTHER
    val colorFilters: Set<KanjiFamiliarity> = emptySet(),
    val searchQuery: String = "",
    val isSyncingApi: Boolean = false,
    val isBatchEnriching: Boolean = false,
    val isEnrichingSingle: Boolean = false,
    val batchStatusText: String? = null,
    val statusMessage: String? = null,
    val hasGeminiKey: Boolean = false,
    val addLookupLoading: Boolean = false,
    val addLookupResult: KanjiRecord? = null,
    val addDuplicateKanji: String? = null,
    val addError: String? = null,
    // Quiz config (quizQuestionCount == 0 means endless streak mode)
    val quizLevelFilter: Int? = null,
    val quizColorFilters: Set<KanjiFamiliarity> = emptySet(),
    val quizMode: KanjiQuizQuestionMode = KanjiQuizQuestionMode.RANDOM,
    val quizTimerOption: QuizTimerOption = QuizTimerOption.NONE,
    val quizQuestionCount: Int = 10,
    val quizBestStreak: Int = 0,
    val quizSetupError: String? = null,
    val quizSession: KanjiQuizSessionState? = null
)

class KanjiViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as N1ReadingLockApp
    private val repository = app.kanjiRepository
    private val statsRepository = app.studyStatsRepository

    val allKanji: StateFlow<List<KanjiRecord>> = repository.observeAllKanji()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _uiState = MutableStateFlow(
        KanjiUiState(
            hasGeminiKey = repository.hasApiKey,
            quizBestStreak = statsRepository.kanjiBestStreak.value
        )
    )
    val uiState: StateFlow<KanjiUiState> = _uiState.asStateFlow()

    private var batchJob: Job? = null

    fun setLevelFilter(level: Int?) {
        _uiState.update { it.copy(levelFilter = level) }
    }

    fun toggleColorFilter(color: KanjiFamiliarity) {
        _uiState.update { state ->
            val updated = if (color in state.colorFilters) {
                state.colorFilters - color
            } else {
                state.colorFilters + color
            }
            state.copy(colorFilters = updated)
        }
    }

    fun clearFilters() {
        _uiState.update { it.copy(levelFilter = null, colorFilters = emptySet(), searchQuery = "") }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun syncFromKanjiApi() {
        if (_uiState.value.isSyncingApi) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingApi = true,
                    statusMessage = "kanjiapi.dev からN1・N2漢字を取得しています…"
                )
            }
            val result = repository.syncJlptFromKanjiApi()
            result.fold(
                onSuccess = { total ->
                    _uiState.update {
                        it.copy(
                            isSyncingApi = false,
                            statusMessage = "同期完了：合計 ${total} 文字を端末に保存しました"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isSyncingApi = false,
                            statusMessage = "取得に失敗しました：${error.message?.take(260) ?: "通信エラー"}"
                        )
                    }
                }
            )
        }
    }

    fun startBatchEnrich() {
        if (_uiState.value.isBatchEnriching) return
        if (!repository.hasApiKey) {
            _uiState.update { it.copy(statusMessage = "GEMINI_API_KEY が未設定のため一括補完できません") }
            return
        }
        batchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchEnriching = true,
                    batchStatusText = "AI一括補完を開始します…",
                    statusMessage = null
                )
            }
            var totalDoneSession = 0
            while (isActive) {
                val totalCount = repository.countKanji()
                val enrichedBefore = repository.countEnriched()
                if (totalCount == 0) {
                    _uiState.update {
                        it.copy(
                            isBatchEnriching = false,
                            batchStatusText = null,
                            statusMessage = "先に「データ取得」でN1・N2漢字を読み込んでください"
                        )
                    }
                    return@launch
                }
                if (enrichedBefore >= totalCount) {
                    _uiState.update {
                        it.copy(
                            isBatchEnriching = false,
                            batchStatusText = null,
                            statusMessage = "すべての漢字（${totalCount}文字）のAI補完が完了しました"
                        )
                    }
                    return@launch
                }

                _uiState.update {
                    it.copy(
                        batchStatusText = "AI補完中：${enrichedBefore} / ${totalCount} 文字（最大${KanjiRepository.DEFAULT_BATCH_SIZE}文字ずつ）"
                    )
                }

                val result = repository.enrichNextBatch(KanjiRepository.DEFAULT_BATCH_SIZE)
                var shouldStop = false
                result.fold(
                    onSuccess = { saved ->
                        totalDoneSession += saved
                        val nowEnriched = repository.countEnriched()
                        _uiState.update {
                            it.copy(
                                batchStatusText = "AI補完中：${nowEnriched} / ${totalCount} 文字"
                            )
                        }
                        if (saved == 0) {
                            shouldStop = true
                            _uiState.update {
                                it.copy(
                                    isBatchEnriching = false,
                                    batchStatusText = null,
                                    statusMessage = "AI補完を完了しました（今回 +${totalDoneSession} 文字）"
                                )
                            }
                        }
                    },
                    onFailure = { error ->
                        shouldStop = true
                        _uiState.update {
                            it.copy(
                                isBatchEnriching = false,
                                batchStatusText = null,
                                statusMessage = "一時停止しました（今回 +${totalDoneSession} 文字保存済み）：${error.message?.take(260) ?: "通信エラー"}"
                            )
                        }
                    }
                )
                if (shouldStop) break
                delay(4_500L)
            }
        }
    }

    fun stopBatchEnrich() {
        batchJob?.cancel()
        batchJob = null
        _uiState.update {
            it.copy(
                isBatchEnriching = false,
                batchStatusText = null,
                statusMessage = "AI一括補完を停止しました（ここまでの内容は保存済みです）"
            )
        }
    }

    fun enrichSingleKanji(record: KanjiRecord) {
        if (_uiState.value.isEnrichingSingle) return
        if (!repository.hasApiKey) {
            _uiState.update { it.copy(statusMessage = "GEMINI_API_KEY が未設定のため補完できません") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isEnrichingSingle = true, statusMessage = null) }
            val result = repository.enrichSingleKanji(record)
            result.fold(
                onSuccess = { payload ->
                    _uiState.update {
                        it.copy(
                            isEnrichingSingle = false,
                            statusMessage = "「${payload.kanji}」の漢越音・意味・単語（${payload.words.size}件）を更新しました"
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isEnrichingSingle = false,
                            statusMessage = "AI補完に失敗しました：${error.message?.take(260) ?: "通信エラー"}"
                        )
                    }
                }
            )
        }
    }

    fun updateFamiliarity(kanji: String, familiarity: KanjiFamiliarity) {
        viewModelScope.launch {
            repository.updateFamiliarity(kanji, familiarity)
        }
    }

    fun saveKanji(record: KanjiRecord, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveKanji(record)
            _uiState.update { it.copy(statusMessage = "「${record.kanji}」を保存しました") }
            onSaved()
        }
    }

    fun deleteKanji(kanji: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteKanji(kanji)
            _uiState.update { it.copy(statusMessage = "「$kanji」を削除しました") }
            onDeleted()
        }
    }

    fun saveWord(word: KanjiWord) {
        if (word.word.isBlank() || word.meaning.isBlank()) return
        viewModelScope.launch {
            repository.saveWord(word)
        }
    }

    fun deleteWord(wordId: Long) {
        viewModelScope.launch {
            repository.deleteWord(wordId)
        }
    }

    // Add Kanji screen helpers
    fun resetAddState() {
        _uiState.update {
            it.copy(
                addLookupLoading = false,
                addLookupResult = null,
                addDuplicateKanji = null,
                addError = null
            )
        }
    }

    fun checkAndFetchNewKanji(input: String) {
        val ch = input.trim()
        if (ch.isEmpty()) {
            _uiState.update { it.copy(addError = "漢字を1文字入力してください") }
            return
        }
        if (ch.codePointCount(0, ch.length) != 1) {
            _uiState.update {
                it.copy(
                    addDuplicateKanji = null,
                    addError = "漢字を1文字だけ入力してください（現在 ${ch.codePointCount(0, ch.length)} 文字）"
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    addLookupLoading = true,
                    addError = null,
                    addDuplicateKanji = null,
                    addLookupResult = null
                )
            }
            val existing = repository.getKanji(ch)
            if (existing != null) {
                _uiState.update {
                    it.copy(
                        addLookupLoading = false,
                        addDuplicateKanji = existing.kanji,
                        addError = "「${existing.kanji}」は既に一覧に登録されています（${existing.jlptLabel}）"
                    )
                }
                return@launch
            }
            val remoteResult = repository.lookupSingleKanjiOnline(ch)
            remoteResult.fold(
                onSuccess = { fetched ->
                    _uiState.update {
                        it.copy(
                            addLookupLoading = false,
                            addLookupResult = fetched.copy(
                                jlptLevel = if (fetched.jlptLevel in 1..2) fetched.jlptLevel else 0,
                                familiarity = KanjiFamiliarity.BLACK,
                                isCustom = true
                            )
                        )
                    }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            addLookupLoading = false,
                            addError = "オンライン取得に失敗しました。下の欄から手動で追加できます。"
                        )
                    }
                }
            )
        }
    }

    fun checkDuplicateOnly(input: String, onNotDuplicate: (String) -> Unit) {
        val ch = input.trim()
        if (ch.isEmpty()) {
            _uiState.update { it.copy(addError = "漢字を1文字入力してください") }
            return
        }
        if (ch.codePointCount(0, ch.length) != 1) {
            _uiState.update {
                it.copy(
                    addDuplicateKanji = null,
                    addError = "漢字を1文字だけ入力してください（現在 ${ch.codePointCount(0, ch.length)} 文字）"
                )
            }
            return
        }
        viewModelScope.launch {
            val existing = repository.getKanji(ch)
            if (existing != null) {
                _uiState.update {
                    it.copy(
                        addDuplicateKanji = existing.kanji,
                        addError = "「${existing.kanji}」は既に一覧に登録されています（${existing.jlptLabel}）"
                    )
                }
            } else {
                onNotDuplicate(ch)
            }
        }
    }

    // Quiz configuration & play
    fun setQuizLevelFilter(level: Int?) {
        _uiState.update { it.copy(quizLevelFilter = level, quizSetupError = null) }
    }

    fun toggleQuizColorFilter(color: KanjiFamiliarity) {
        _uiState.update { state ->
            val updated = if (color in state.quizColorFilters) {
                state.quizColorFilters - color
            } else {
                state.quizColorFilters + color
            }
            state.copy(quizColorFilters = updated, quizSetupError = null)
        }
    }

    fun setQuizMode(mode: KanjiQuizQuestionMode) {
        _uiState.update { it.copy(quizMode = mode, quizSetupError = null) }
    }

    fun setQuizTimerOption(option: QuizTimerOption) {
        _uiState.update { it.copy(quizTimerOption = option) }
    }

    fun setQuizQuestionCount(count: Int) {
        _uiState.update { it.copy(quizQuestionCount = count, quizSetupError = null) }
    }

    fun startQuiz() {
        val state = _uiState.value
        val isStreak = state.quizQuestionCount == QUESTION_COUNT_STREAK
        val batchSize = if (isStreak) STREAK_BATCH_SIZE else state.quizQuestionCount
        val gen = generateQuizBatch(state, batchSize)
        if (gen.questions.isEmpty()) {
            _uiState.update { it.copy(quizSetupError = gen.errorMessage ?: "問題を作成できませんでした") }
            return
        }
        val currentBest = statsRepository.kanjiBestStreak.value
        _uiState.update {
            it.copy(
                quizSetupError = null,
                quizBestStreak = currentBest,
                quizSession = KanjiQuizSessionState(
                    questions = gen.questions,
                    currentIndex = 0,
                    timerOption = state.quizTimerOption,
                    isStreakMode = isStreak,
                    bestStreak = currentBest
                )
            )
        }
    }

    private fun generateQuizBatch(state: KanjiUiState, count: Int) =
        KanjiQuizGenerator.generate(
            sourceKanji = allKanji.value.filter { record ->
                val levelOk = state.quizLevelFilter == null || record.jlptLevel == state.quizLevelFilter
                val colorOk = state.quizColorFilters.isEmpty() || record.familiarity in state.quizColorFilters
                levelOk && colorOk
            },
            allKanjiPool = allKanji.value,
            mode = state.quizMode,
            maxQuestions = count
        )

    fun selectQuizAnswer(optionIndex: Int) {
        _uiState.update { state ->
            val session = state.quizSession ?: return@update state
            if (session.selectedOptionIndex != null || session.timedOut || session.finished) {
                return@update state
            }
            val isCorrect = optionIndex == session.currentQuestion?.correctIndex
            val newCorrect = session.correctCount + if (isCorrect) 1 else 0
            if (session.isStreakMode && !isCorrect) {
                val isNewBest = statsRepository.recordKanjiStreak(session.correctCount)
                val best = statsRepository.kanjiBestStreak.value
                state.copy(
                    quizBestStreak = best,
                    quizSession = session.copy(
                        selectedOptionIndex = optionIndex,
                        endedByMistake = true,
                        isNewRecord = isNewBest,
                        bestStreak = best
                    )
                )
            } else {
                val updatedBest = if (session.isStreakMode && newCorrect > session.bestStreak) {
                    statsRepository.recordKanjiStreak(newCorrect)
                    statsRepository.kanjiBestStreak.value
                } else {
                    session.bestStreak
                }
                state.copy(
                    quizBestStreak = updatedBest,
                    quizSession = session.copy(
                        selectedOptionIndex = optionIndex,
                        correctCount = newCorrect,
                        isNewRecord = session.isNewRecord || (session.isStreakMode && newCorrect > session.bestStreak),
                        bestStreak = updatedBest
                    )
                )
            }
        }
    }

    fun markQuizTimedOut() {
        _uiState.update { state ->
            val session = state.quizSession ?: return@update state
            if (session.selectedOptionIndex != null || session.timedOut || session.finished) {
                return@update state
            }
            if (session.isStreakMode) {
                val isNewBest = statsRepository.recordKanjiStreak(session.correctCount)
                val best = statsRepository.kanjiBestStreak.value
                state.copy(
                    quizBestStreak = best,
                    quizSession = session.copy(
                        timedOut = true,
                        endedByMistake = true,
                        isNewRecord = session.isNewRecord || isNewBest,
                        bestStreak = best
                    )
                )
            } else {
                state.copy(quizSession = session.copy(timedOut = true))
            }
        }
    }

    fun nextQuizQuestion() {
        _uiState.update { state ->
            val session = state.quizSession ?: return@update state
            if (session.isStreakMode && session.endedByMistake) {
                return@update state.copy(quizSession = session.copy(finished = true))
            }
            val nextIdx = session.currentIndex + 1
            if (session.isStreakMode) {
                var questions = session.questions
                if (nextIdx >= questions.size - 2) {
                    val more = generateQuizBatch(state, STREAK_BATCH_SIZE).questions
                    if (more.isNotEmpty()) {
                        questions = questions + more
                    }
                }
                if (nextIdx >= questions.size) {
                    state.copy(quizSession = session.copy(finished = true))
                } else {
                    state.copy(
                        quizSession = session.copy(
                            questions = questions,
                            currentIndex = nextIdx,
                            selectedOptionIndex = null,
                            timedOut = false
                        )
                    )
                }
            } else if (nextIdx >= session.questions.size) {
                state.copy(quizSession = session.copy(finished = true))
            } else {
                state.copy(
                    quizSession = session.copy(
                        currentIndex = nextIdx,
                        selectedOptionIndex = null,
                        timedOut = false
                    )
                )
            }
        }
    }

    fun clearQuizSession() {
        _uiState.update {
            it.copy(
                quizSession = null,
                quizSetupError = null,
                quizBestStreak = statsRepository.kanjiBestStreak.value
            )
        }
    }

    companion object {
        const val QUESTION_COUNT_STREAK = 0
        private const val STREAK_BATCH_SIZE = 15
    }
}
