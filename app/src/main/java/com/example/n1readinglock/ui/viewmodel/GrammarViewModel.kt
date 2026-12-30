package com.example.n1readinglock.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.n1readinglock.N1ReadingLockApp
import com.example.n1readinglock.data.GrammarQuizGenerator
import com.example.n1readinglock.data.GrammarRepository
import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarQuizQuestion
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.model.GrammarVerifyResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class GrammarQuizSessionState(
    val questions: List<GrammarQuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedOptionIndex: Int? = null,
    val correctCount: Int = 0,
    val finished: Boolean = false,
    val isStreakMode: Boolean = false,
    val endedByMistake: Boolean = false,
    val isNewRecord: Boolean = false,
    val bestStreak: Int = 0
) {
    val currentQuestion: GrammarQuizQuestion?
        get() = questions.getOrNull(currentIndex)
}

data class GrammarUiState(
    val isSeeding: Boolean = false,
    val levelFilter: Int? = null,
    val masteryFilters: Set<GrammarMastery> = emptySet(),
    val searchQuery: String = "",
    val isBatchEnriching: Boolean = false,
    val batchStatusText: String? = null,
    val statusMessage: String? = null,
    val enrichingPatterns: Set<String> = emptySet(),
    // Add grammar by AI
    val addChecking: Boolean = false,
    val addVerifyResult: GrammarVerifyResult? = null,
    val addDuplicatePattern: String? = null,
    val addError: String? = null,
    // Quiz (quizQuestionCount == 0 means endless streak mode)
    val quizLevelFilter: Int? = null,
    val quizMasteryFilters: Set<GrammarMastery> = emptySet(),
    val quizQuestionCount: Int = 10,
    val quizBestStreak: Int = 0,
    val quizSetupError: String? = null,
    val quizSession: GrammarQuizSessionState? = null
)

class GrammarViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as N1ReadingLockApp
    private val repository = app.grammarRepository
    private val statsRepository = app.studyStatsRepository

    val allGrammar: StateFlow<List<GrammarRecord>> = repository.observeAllGrammar()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow(
        GrammarUiState(quizBestStreak = statsRepository.grammarBestStreak.value)
    )
    val uiState: StateFlow<GrammarUiState> = _uiState.asStateFlow()

    private var batchJob: Job? = null

    init {
        ensureSeeded()
    }

    fun ensureSeeded() {
        if (_uiState.value.isSeeding) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSeeding = true) }
            repository.ensureSeededFromAssets().onFailure { error ->
                _uiState.update {
                    it.copy(
                        isSeeding = false,
                        statusMessage = "文法データの読み込みに失敗しました：${error.message?.take(200) ?: "エラー"}"
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isSeeding = false) }
        }
    }

    fun setLevelFilter(level: Int?) {
        _uiState.update { it.copy(levelFilter = level) }
    }

    fun toggleMasteryFilter(mastery: GrammarMastery) {
        _uiState.update { state ->
            val updated = if (mastery in state.masteryFilters) {
                state.masteryFilters - mastery
            } else {
                state.masteryFilters + mastery
            }
            state.copy(masteryFilters = updated)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                levelFilter = null,
                masteryFilters = emptySet(),
                searchQuery = ""
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun updateMastery(pattern: String, mastery: GrammarMastery) {
        viewModelScope.launch {
            repository.updateMastery(pattern, mastery)
        }
    }

    fun deleteGrammar(pattern: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteGrammar(pattern)
            _uiState.update { it.copy(statusMessage = "「$pattern」を削除しました") }
            onDeleted()
        }
    }

    fun startBatchEnrich() {
        if (_uiState.value.isBatchEnriching) return
        if (!repository.hasApiKey) {
            _uiState.update { it.copy(statusMessage = "GEMINI_API_KEY が未設定のため翻訳できません") }
            return
        }
        batchJob = viewModelScope.launch {
            val total = repository.countGrammar()
            if (total == 0) {
                repository.ensureSeededFromAssets()
            }
            val currentTotal = repository.countGrammar()
            if (currentTotal == 0) {
                _uiState.update { it.copy(statusMessage = "文法データがありません") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isBatchEnriching = true,
                    batchStatusText = "AI一括翻訳を準備中...",
                    statusMessage = null
                )
            }
            while (true) {
                val enrichedBefore = repository.countEnriched()
                if (enrichedBefore >= currentTotal) {
                    _uiState.update {
                        it.copy(
                            isBatchEnriching = false,
                            batchStatusText = null,
                            statusMessage = "全 $currentTotal 件の文法翻訳が完了しました"
                        )
                    }
                    break
                }
                _uiState.update {
                    it.copy(
                        batchStatusText = "AI翻訳中... $enrichedBefore / $currentTotal 件完了"
                    )
                }
                val result = repository.enrichNextBatch(GrammarRepository.DEFAULT_BATCH_SIZE)
                var shouldStop = false
                result.fold(
                    onSuccess = { (updated, enrichedAfter) ->
                        _uiState.update {
                            it.copy(batchStatusText = "AI翻訳中... $enrichedAfter / $currentTotal 件完了")
                        }
                        if (updated == 0) {
                            shouldStop = true
                            _uiState.update {
                                it.copy(
                                    isBatchEnriching = false,
                                    batchStatusText = null,
                                    statusMessage = "翻訳対象が更新されなかったため停止しました（$enrichedAfter / $currentTotal 件完了）"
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
                                statusMessage = "AI一括翻訳を停止しました：${error.message?.take(220) ?: "通信エラー"}"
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
                statusMessage = "AI一括翻訳を停止しました（ここまでの内容は保存済みです）"
            )
        }
    }

    fun enrichSingleDetail(record: GrammarRecord, silent: Boolean = false) {
        if (record.pattern in _uiState.value.enrichingPatterns) return
        if (!repository.hasApiKey) {
            if (!silent) {
                _uiState.update { it.copy(statusMessage = "GEMINI_API_KEY が未設定のため翻訳できません") }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    enrichingPatterns = it.enrichingPatterns + record.pattern,
                    statusMessage = if (silent) it.statusMessage else null
                )
            }
            val result = repository.enrichSingleGrammarDetail(record)
            result.fold(
                onSuccess = { payload ->
                    _uiState.update {
                        it.copy(
                            enrichingPatterns = it.enrichingPatterns - record.pattern,
                            statusMessage = if (silent) {
                                it.statusMessage
                            } else {
                                "「${record.pattern}」の意味・解説・例文（${payload.examples.size}件）を翻訳しました"
                            }
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            enrichingPatterns = it.enrichingPatterns - record.pattern,
                            statusMessage = "AI翻訳に失敗しました：${error.message?.take(220) ?: "通信エラー"}"
                        )
                    }
                }
            )
        }
    }

    // Add grammar by AI helpers
    fun resetAddState() {
        _uiState.update {
            it.copy(
                addChecking = false,
                addVerifyResult = null,
                addDuplicatePattern = null,
                addError = null
            )
        }
    }

    fun verifyNewGrammarWithAi(patternInput: String, guidance: String) {
        val trimmed = patternInput.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(addError = "文法パターンを入力してください") }
            return
        }
        if (!repository.hasApiKey) {
            _uiState.update { it.copy(addError = "GEMINI_API_KEY が未設定のためAI確認できません") }
            return
        }
        if (_uiState.value.addChecking) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    addChecking = true,
                    addVerifyResult = null,
                    addDuplicatePattern = null,
                    addError = null
                )
            }
            val existing = repository.findExistingPattern(trimmed)
            if (existing != null) {
                _uiState.update {
                    it.copy(
                        addChecking = false,
                        addDuplicatePattern = existing,
                        addError = "「$existing」はすでにリストに登録されています。"
                    )
                }
                return@launch
            }
            val result = repository.verifyGrammarWithAi(trimmed, guidance)
            result.fold(
                onSuccess = { verify ->
                    if (!verify.exists || verify.preview == null) {
                        _uiState.update {
                            it.copy(
                                addChecking = false,
                                addVerifyResult = verify,
                                addError = verify.reason.ifBlank {
                                    "AIにより有効な日本語文法としては確認できませんでした。"
                                }
                            )
                        }
                    } else {
                        val duplicateNormalized = repository.findExistingPattern(verify.preview.pattern)
                        if (duplicateNormalized != null) {
                            _uiState.update {
                                it.copy(
                                    addChecking = false,
                                    addVerifyResult = null,
                                    addDuplicatePattern = duplicateNormalized,
                                    addError = "AIが正規化した「$duplicateNormalized」はすでにリストに存在します。"
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    addChecking = false,
                                    addVerifyResult = verify,
                                    addError = null
                                )
                            }
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            addChecking = false,
                            addError = "AI確認に失敗しました：${error.message?.take(220) ?: "通信エラー"}"
                        )
                    }
                }
            )
        }
    }

    fun confirmAddGrammar(record: GrammarRecord, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            repository.saveCustomGrammar(record)
            _uiState.update {
                it.copy(
                    addVerifyResult = null,
                    addDuplicatePattern = null,
                    addError = null,
                    statusMessage = "「${record.pattern}」をリストに追加しました"
                )
            }
            onSaved(record.pattern)
        }
    }

    // Quiz helpers
    fun setQuizLevelFilter(level: Int?) {
        _uiState.update { it.copy(quizLevelFilter = level, quizSetupError = null) }
    }

    fun toggleQuizMasteryFilter(mastery: GrammarMastery) {
        _uiState.update { state ->
            val updated = if (mastery in state.quizMasteryFilters) {
                state.quizMasteryFilters - mastery
            } else {
                state.quizMasteryFilters + mastery
            }
            state.copy(quizMasteryFilters = updated, quizSetupError = null)
        }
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
            _uiState.update {
                it.copy(quizSetupError = gen.errorMessage ?: "問題を作成できませんでした")
            }
            return
        }
        val currentBest = statsRepository.grammarBestStreak.value
        _uiState.update {
            it.copy(
                quizSetupError = null,
                quizBestStreak = currentBest,
                quizSession = GrammarQuizSessionState(
                    questions = gen.questions,
                    currentIndex = 0,
                    isStreakMode = isStreak,
                    bestStreak = currentBest
                )
            )
        }
    }

    private fun generateQuizBatch(state: GrammarUiState, count: Int) =
        GrammarQuizGenerator.generate(
            sourceGrammar = allGrammar.value.filter { record ->
                val levelOk = state.quizLevelFilter == null || record.jlptLevel == state.quizLevelFilter
                val masteryOk = state.quizMasteryFilters.isEmpty() || record.mastery in state.quizMasteryFilters
                levelOk && masteryOk
            },
            allGrammarPool = allGrammar.value,
            maxQuestions = count
        )

    fun selectQuizAnswer(optionIndex: Int) {
        _uiState.update { state ->
            val session = state.quizSession ?: return@update state
            if (session.selectedOptionIndex != null || session.finished) return@update state
            val isCorrect = optionIndex == session.currentQuestion?.correctIndex
            val newCorrect = session.correctCount + if (isCorrect) 1 else 0
            if (session.isStreakMode && !isCorrect) {
                val isNewBest = statsRepository.recordGrammarStreak(session.correctCount)
                val best = statsRepository.grammarBestStreak.value
                state.copy(
                    quizBestStreak = best,
                    quizSession = session.copy(
                        selectedOptionIndex = optionIndex,
                        endedByMistake = true,
                        isNewRecord = session.isNewRecord || isNewBest,
                        bestStreak = best
                    )
                )
            } else {
                val updatedBest = if (session.isStreakMode && newCorrect > session.bestStreak) {
                    statsRepository.recordGrammarStreak(newCorrect)
                    statsRepository.grammarBestStreak.value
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

    fun nextQuizQuestion() {
        _uiState.update { state ->
            val session = state.quizSession ?: return@update state
            if (session.selectedOptionIndex == null || session.finished) return@update state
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
                            selectedOptionIndex = null
                        )
                    )
                }
            } else if (nextIdx >= session.questions.size) {
                state.copy(quizSession = session.copy(finished = true))
            } else {
                state.copy(
                    quizSession = session.copy(
                        currentIndex = nextIdx,
                        selectedOptionIndex = null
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
                quizBestStreak = statsRepository.grammarBestStreak.value
            )
        }
    }

    companion object {
        const val QUESTION_COUNT_STREAK = 0
        private const val STREAK_BATCH_SIZE = 15
    }
}
