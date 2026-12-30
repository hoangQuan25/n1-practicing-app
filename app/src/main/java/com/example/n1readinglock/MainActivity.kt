package com.example.n1readinglock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.n1readinglock.scheduler.AlarmScheduler
import com.example.n1readinglock.scheduler.ScheduleCalculator
import com.example.n1readinglock.ui.screens.GrammarAddScreen
import com.example.n1readinglock.ui.screens.GrammarDetailScreen
import com.example.n1readinglock.ui.screens.GrammarListScreen
import com.example.n1readinglock.ui.screens.GrammarQuizScreen
import com.example.n1readinglock.ui.screens.HistoryScreen
import com.example.n1readinglock.ui.screens.HomeScreen
import com.example.n1readinglock.ui.screens.KanjiDetailScreen
import com.example.n1readinglock.ui.screens.KanjiEditScreen
import com.example.n1readinglock.ui.screens.KanjiGridScreen
import com.example.n1readinglock.ui.screens.KanjiQuizScreen
import com.example.n1readinglock.ui.screens.ListeningPlaceholderScreen
import com.example.n1readinglock.ui.screens.PermissionsScreen
import com.example.n1readinglock.ui.screens.ReadingTabScreen
import com.example.n1readinglock.ui.theme.N1ReadingLockTheme
import com.example.n1readinglock.ui.viewmodel.GrammarViewModel
import com.example.n1readinglock.ui.viewmodel.HomeViewModel
import com.example.n1readinglock.ui.viewmodel.KanjiViewModel

private enum class MainTab {
    READING,
    KANJI,
    HOME,
    BUNPOU,
    LISTENING
}

private enum class MainDestination {
    ROOT,
    PERMISSIONS,
    HISTORY,
    KANJI_DETAIL,
    KANJI_ADD,
    KANJI_EDIT,
    KANJI_QUIZ,
    GRAMMAR_DETAIL,
    GRAMMAR_ADD,
    GRAMMAR_QUIZ
}

class MainActivity : ComponentActivity() {

    private val homeViewModel: HomeViewModel by viewModels()
    private val kanjiViewModel: KanjiViewModel by viewModels()
    private val grammarViewModel: GrammarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlarmScheduler.scheduleNextStudyAlarm(this)
        enableEdgeToEdge()
        setContent {
            N1ReadingLockTheme {
                val uiState by homeViewModel.uiState.collectAsState()
                val history by homeViewModel.history.collectAsState()
                val dashboardStats by homeViewModel.dashboardStats.collectAsState()
                val allKanji by kanjiViewModel.allKanji.collectAsState()
                val kanjiState by kanjiViewModel.uiState.collectAsState()
                val allGrammar by grammarViewModel.allGrammar.collectAsState()
                val grammarState by grammarViewModel.uiState.collectAsState()

                var activeTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
                var destination by rememberSaveable { mutableStateOf(MainDestination.ROOT) }
                var selectedKanjiChar by rememberSaveable { mutableStateOf<String?>(null) }
                var selectedGrammarPattern by rememberSaveable { mutableStateOf<String?>(null) }
                val kanjiGridState = rememberLazyGridState()
                var kanjiPanelExpanded by rememberSaveable { mutableStateOf(false) }
                val grammarListState = rememberLazyListState()
                var grammarPanelExpanded by rememberSaveable { mutableStateOf(false) }

                BackHandler(enabled = destination != MainDestination.ROOT) {
                    when (destination) {
                        MainDestination.KANJI_EDIT -> destination = MainDestination.KANJI_DETAIL
                        MainDestination.KANJI_QUIZ -> {
                            kanjiViewModel.clearQuizSession()
                            destination = MainDestination.ROOT
                        }
                        MainDestination.GRAMMAR_QUIZ -> {
                            grammarViewModel.clearQuizSession()
                            destination = MainDestination.ROOT
                        }
                        else -> destination = MainDestination.ROOT
                    }
                }

                // Mandatory catch-up popup if any scheduled slot today is incomplete
                val pendingSlots = dashboardStats.pendingMandatorySlotsToday
                val nextPending = pendingSlots.firstOrNull()
                if (nextPending != null) {
                    AlertDialog(
                        onDismissRequest = {},
                        properties = DialogProperties(
                            dismissOnBackPress = false,
                            dismissOnClickOutside = false
                        ),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(30.dp)
                            )
                        },
                        title = {
                            Text(
                                text = "未完了の課題があります",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "本日中に完了しない場合、連続学習記録（ストリーク）が途切れます。",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                pendingSlots.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = buildString {
                                                append("・${item.slot.displayLabel}")
                                                if (item.wasEmergencyExit) append("（緊急退出）")
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val intent = LockActivity.createIntent(
                                        context = this@MainActivity,
                                        dateString = nextPending.dateString,
                                        slotLabel = nextPending.slot.timeLabel,
                                        isTest = false
                                    )
                                    startActivity(intent)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("続ける", fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }

                when (destination) {
                    MainDestination.ROOT -> {
                        Scaffold(
                            bottomBar = {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = activeTab == MainTab.READING,
                                        onClick = { activeTab = MainTab.READING },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoStories,
                                                contentDescription = "読解"
                                            )
                                        },
                                        label = { Text("読解") }
                                    )
                                    NavigationBarItem(
                                        selected = activeTab == MainTab.KANJI,
                                        onClick = { activeTab = MainTab.KANJI },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = "漢字"
                                            )
                                        },
                                        label = { Text("漢字") }
                                    )
                                    NavigationBarItem(
                                        selected = activeTab == MainTab.HOME,
                                        onClick = { activeTab = MainTab.HOME },
                                        colors = NavigationBarItemDefaults.colors(
                                            indicatorColor = Color.Transparent
                                        ),
                                        icon = {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (activeTab == MainTab.HOME) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.secondary
                                                },
                                                shadowElevation = if (activeTab == MainTab.HOME) 6.dp else 2.dp,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Home,
                                                        contentDescription = "ホーム",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(26.dp)
                                                    )
                                                }
                                            }
                                        },
                                        label = null
                                    )
                                    NavigationBarItem(
                                        selected = activeTab == MainTab.BUNPOU,
                                        onClick = { activeTab = MainTab.BUNPOU },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                                                contentDescription = "文法"
                                            )
                                        },
                                        label = { Text("文法") }
                                    )
                                    NavigationBarItem(
                                        selected = activeTab == MainTab.LISTENING,
                                        onClick = { activeTab = MainTab.LISTENING },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Headphones,
                                                contentDescription = "聴解"
                                            )
                                        },
                                        label = { Text("聴解") }
                                    )
                                }
                            }
                        ) { rootPadding ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(rootPadding)
                            ) {
                                when (activeTab) {
                                    MainTab.HOME -> HomeScreen(
                                        uiState = uiState,
                                        stats = dashboardStats,
                                        onOpenPermissions = { destination = MainDestination.PERMISSIONS },
                                        onOpenKanjiQuiz = {
                                            kanjiViewModel.clearQuizSession()
                                            kanjiViewModel.setQuizQuestionCount(KanjiViewModel.QUESTION_COUNT_STREAK)
                                            destination = MainDestination.KANJI_QUIZ
                                        },
                                        onOpenGrammarQuiz = {
                                            grammarViewModel.clearQuizSession()
                                            grammarViewModel.setQuizQuestionCount(GrammarViewModel.QUESTION_COUNT_STREAK)
                                            destination = MainDestination.GRAMMAR_QUIZ
                                        }
                                    )

                                    MainTab.READING -> ReadingTabScreen(
                                        uiState = uiState,
                                        history = history,
                                        onOpenHistory = { destination = MainDestination.HISTORY },
                                        onStartTestNow = {
                                            val now = System.currentTimeMillis()
                                            val intent = LockActivity.createIntent(
                                                context = this@MainActivity,
                                                dateString = ScheduleCalculator.formatDate(now),
                                                slotLabel = ScheduleCalculator.inferCurrentSlot(now).timeLabel,
                                                isTest = true
                                            )
                                            startActivity(intent)
                                        },
                                        onPrefetchNow = homeViewModel::prefetchNow
                                    )

                                    MainTab.KANJI -> KanjiGridScreen(
                                        allKanji = allKanji,
                                        uiState = kanjiState,
                                        onSelectKanji = { ch ->
                                            selectedKanjiChar = ch
                                            kanjiViewModel.clearStatusMessage()
                                            destination = MainDestination.KANJI_DETAIL
                                        },
                                        onOpenAddKanji = {
                                            kanjiViewModel.resetAddState()
                                            destination = MainDestination.KANJI_ADD
                                        },
                                        onOpenQuiz = {
                                            kanjiViewModel.clearQuizSession()
                                            destination = MainDestination.KANJI_QUIZ
                                        },
                                        onSyncApi = kanjiViewModel::syncFromKanjiApi,
                                        onStartBatchEnrich = kanjiViewModel::startBatchEnrich,
                                        onStopBatchEnrich = kanjiViewModel::stopBatchEnrich,
                                        onSetLevelFilter = kanjiViewModel::setLevelFilter,
                                        onToggleColorFilter = kanjiViewModel::toggleColorFilter,
                                        onSearchQueryChange = kanjiViewModel::updateSearchQuery,
                                        onClearFilters = kanjiViewModel::clearFilters,
                                        onDismissStatus = kanjiViewModel::clearStatusMessage,
                                        gridState = kanjiGridState,
                                        panelExpanded = kanjiPanelExpanded,
                                        onPanelExpandedChange = { kanjiPanelExpanded = it }
                                    )

                                    MainTab.BUNPOU -> GrammarListScreen(
                                        allGrammar = allGrammar,
                                        uiState = grammarState,
                                        onSelectGrammar = { pattern ->
                                            selectedGrammarPattern = pattern
                                            grammarViewModel.clearStatusMessage()
                                            destination = MainDestination.GRAMMAR_DETAIL
                                        },
                                        onOpenAddGrammar = {
                                            grammarViewModel.resetAddState()
                                            destination = MainDestination.GRAMMAR_ADD
                                        },
                                        onOpenQuiz = {
                                            grammarViewModel.clearQuizSession()
                                            destination = MainDestination.GRAMMAR_QUIZ
                                        },
                                        onStartBatchEnrich = grammarViewModel::startBatchEnrich,
                                        onStopBatchEnrich = grammarViewModel::stopBatchEnrich,
                                        onSetLevelFilter = grammarViewModel::setLevelFilter,
                                        onToggleMasteryFilter = grammarViewModel::toggleMasteryFilter,
                                        onSearchQueryChange = grammarViewModel::updateSearchQuery,
                                        onClearFilters = grammarViewModel::clearFilters,
                                        onDismissStatus = grammarViewModel::clearStatusMessage,
                                        listState = grammarListState,
                                        panelExpanded = grammarPanelExpanded,
                                        onPanelExpandedChange = { grammarPanelExpanded = it }
                                    )

                                    MainTab.LISTENING -> ListeningPlaceholderScreen()
                                }
                            }
                        }
                    }

                    MainDestination.PERMISSIONS -> PermissionsScreen(
                        permissions = uiState.permissions,
                        onRefresh = homeViewModel::refreshPermissions,
                        onBack = { destination = MainDestination.ROOT }
                    )

                    MainDestination.HISTORY -> HistoryScreen(
                        sessions = history,
                        translationLoadingIds = uiState.translationLoadingIds,
                        translationErrors = uiState.translationErrors,
                        onRequestTranslation = homeViewModel::requestArticleTranslation,
                        explainingQuestionKeys = uiState.explainingQuestionKeys,
                        explanationErrors = uiState.explanationErrors,
                        onRequestExplanation = homeViewModel::requestQuestionExplanation,
                        onBack = { destination = MainDestination.ROOT }
                    )

                    MainDestination.KANJI_DETAIL -> {
                        val record = selectedKanjiChar?.let { ch ->
                            allKanji.firstOrNull { it.kanji == ch }
                        }
                        if (record == null) {
                            destination = MainDestination.ROOT
                        } else {
                            KanjiDetailScreen(
                                record = record,
                                isEnriching = kanjiState.isEnrichingSingle,
                                statusMessage = kanjiState.statusMessage,
                                onBack = { destination = MainDestination.ROOT },
                                onEdit = {
                                    kanjiViewModel.resetAddState()
                                    destination = MainDestination.KANJI_EDIT
                                },
                                onDeleteKanji = {
                                    kanjiViewModel.deleteKanji(record.kanji) {
                                        destination = MainDestination.ROOT
                                    }
                                },
                                onChangeFamiliarity = { fam ->
                                    kanjiViewModel.updateFamiliarity(record.kanji, fam)
                                },
                                onEnrichWithAi = { kanjiViewModel.enrichSingleKanji(record) },
                                onSaveWord = kanjiViewModel::saveWord,
                                onDeleteWord = kanjiViewModel::deleteWord
                            )
                        }
                    }

                    MainDestination.KANJI_ADD -> KanjiEditScreen(
                        initialRecord = null,
                        isNew = true,
                        lookupLoading = kanjiState.addLookupLoading,
                        lookupResult = kanjiState.addLookupResult,
                        duplicateExistingKanji = kanjiState.addDuplicateKanji,
                        addError = kanjiState.addError,
                        onBack = { destination = MainDestination.ROOT },
                        onCheckAndFetch = kanjiViewModel::checkAndFetchNewKanji,
                        onOpenExisting = { ch ->
                            selectedKanjiChar = ch
                            destination = MainDestination.KANJI_DETAIL
                        },
                        onCheckDuplicateBeforeSave = kanjiViewModel::checkDuplicateOnly,
                        onSave = { record ->
                            kanjiViewModel.saveKanji(record) {
                                selectedKanjiChar = record.kanji
                                destination = MainDestination.KANJI_DETAIL
                            }
                        }
                    )

                    MainDestination.KANJI_EDIT -> {
                        val record = selectedKanjiChar?.let { ch ->
                            allKanji.firstOrNull { it.kanji == ch }
                        }
                        KanjiEditScreen(
                            initialRecord = record,
                            isNew = false,
                            lookupLoading = false,
                            lookupResult = null,
                            duplicateExistingKanji = null,
                            addError = null,
                            onBack = { destination = MainDestination.KANJI_DETAIL },
                            onCheckAndFetch = {},
                            onOpenExisting = {},
                            onCheckDuplicateBeforeSave = { _, _ -> },
                            onSave = { updated ->
                                kanjiViewModel.saveKanji(updated) {
                                    destination = MainDestination.KANJI_DETAIL
                                }
                            }
                        )
                    }

                    MainDestination.KANJI_QUIZ -> KanjiQuizScreen(
                        allKanji = allKanji,
                        uiState = kanjiState,
                        onBack = {
                            kanjiViewModel.clearQuizSession()
                            destination = MainDestination.ROOT
                        },
                        onSetLevelFilter = kanjiViewModel::setQuizLevelFilter,
                        onToggleColorFilter = kanjiViewModel::toggleQuizColorFilter,
                        onSetMode = kanjiViewModel::setQuizMode,
                        onSetTimer = kanjiViewModel::setQuizTimerOption,
                        onSetQuestionCount = kanjiViewModel::setQuizQuestionCount,
                        onStartQuiz = kanjiViewModel::startQuiz,
                        onSelectAnswer = kanjiViewModel::selectQuizAnswer,
                        onTimedOut = kanjiViewModel::markQuizTimedOut,
                        onNextQuestion = kanjiViewModel::nextQuizQuestion,
                        onExitSessionToSetup = kanjiViewModel::clearQuizSession
                    )

                    MainDestination.GRAMMAR_DETAIL -> {
                        val record = selectedGrammarPattern?.let { p ->
                            allGrammar.firstOrNull { it.pattern == p }
                        }
                        if (record == null) {
                            destination = MainDestination.ROOT
                        } else {
                            GrammarDetailScreen(
                                record = record,
                                isEnriching = record.pattern in grammarState.enrichingPatterns,
                                statusMessage = grammarState.statusMessage,
                                onBack = { destination = MainDestination.ROOT },
                                onChangeMastery = { mastery ->
                                    grammarViewModel.updateMastery(record.pattern, mastery)
                                },
                                onAutoEnrichWithAi = {
                                    grammarViewModel.enrichSingleDetail(record, silent = true)
                                },
                                onManualEnrichWithAi = {
                                    grammarViewModel.enrichSingleDetail(record, silent = false)
                                },
                                onDeleteGrammar = {
                                    grammarViewModel.deleteGrammar(record.pattern) {
                                        destination = MainDestination.ROOT
                                    }
                                },
                                onDismissStatus = grammarViewModel::clearStatusMessage
                            )
                        }
                    }

                    MainDestination.GRAMMAR_ADD -> GrammarAddScreen(
                        isChecking = grammarState.addChecking,
                        verifyResult = grammarState.addVerifyResult,
                        duplicatePattern = grammarState.addDuplicatePattern,
                        errorMessage = grammarState.addError,
                        onBack = {
                            grammarViewModel.resetAddState()
                            destination = MainDestination.ROOT
                        },
                        onVerifyWithAi = grammarViewModel::verifyNewGrammarWithAi,
                        onOpenExisting = { pattern ->
                            selectedGrammarPattern = pattern
                            grammarViewModel.resetAddState()
                            destination = MainDestination.GRAMMAR_DETAIL
                        },
                        onConfirmAdd = { record ->
                            grammarViewModel.confirmAddGrammar(record) { savedPattern ->
                                selectedGrammarPattern = savedPattern
                                destination = MainDestination.GRAMMAR_DETAIL
                            }
                        }
                    )

                    MainDestination.GRAMMAR_QUIZ -> GrammarQuizScreen(
                        allGrammar = allGrammar,
                        uiState = grammarState,
                        onBack = {
                            grammarViewModel.clearQuizSession()
                            destination = MainDestination.ROOT
                        },
                        onSetLevelFilter = grammarViewModel::setQuizLevelFilter,
                        onToggleMasteryFilter = grammarViewModel::toggleQuizMasteryFilter,
                        onSetQuestionCount = grammarViewModel::setQuizQuestionCount,
                        onStartQuiz = grammarViewModel::startQuiz,
                        onSelectAnswer = grammarViewModel::selectQuizAnswer,
                        onNextQuestion = grammarViewModel::nextQuizQuestion,
                        onExitSessionToSetup = grammarViewModel::clearQuizSession
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        homeViewModel.refreshPermissions()
        homeViewModel.refreshDashboard()
    }
}
