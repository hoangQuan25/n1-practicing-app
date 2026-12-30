package com.example.n1readinglock

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.StudySlotKind
import com.example.n1readinglock.scheduler.AlarmScheduler
import com.example.n1readinglock.scheduler.LockForegroundService
import com.example.n1readinglock.scheduler.ScheduleCalculator
import com.example.n1readinglock.ui.screens.QuizLockScreen
import com.example.n1readinglock.ui.screens.ReadingLockScreen
import com.example.n1readinglock.ui.theme.N1ReadingLockTheme
import com.example.n1readinglock.ui.viewmodel.QuizLockViewModel
import com.example.n1readinglock.ui.viewmodel.StudyViewModel

class LockActivity : ComponentActivity() {

    private val studyViewModel: StudyViewModel by viewModels()
    private val quizLockViewModel: QuizLockViewModel by viewModels()
    private var lockTaskActive = false
    private var isQuizSlot by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureLockWindow()
        hideSystemBars()
        tryStartLockTask()

        loadFromIntent(intent, forceQuizReload = false)

        setContent {
            N1ReadingLockTheme {
                if (isQuizSlot) {
                    val quizState by quizLockViewModel.uiState.collectAsState()

                    BackHandler(enabled = true) {
                        if (quizState.unlocked) {
                            unlockAndExit()
                        }
                    }

                    QuizLockScreen(
                        uiState = quizState,
                        onSelectAnswer = quizLockViewModel::selectAnswer,
                        onNextQuestion = quizLockViewModel::nextQuestion,
                        onRetry = quizLockViewModel::retryWithNewSet,
                        onExitUnlocked = ::unlockAndExit,
                        onEmergencyExit = {
                            quizLockViewModel.triggerEmergencyExit {
                                emergencyExitToHome()
                            }
                        }
                    )
                } else {
                    val uiState by studyViewModel.uiState.collectAsState()

                    BackHandler(enabled = true) {
                        if (uiState.sessionUnlocked) {
                            unlockAndExit()
                        }
                    }

                    ReadingLockScreen(
                        uiState = uiState,
                        onSelectAnswer = studyViewModel::selectAnswer,
                        onSubmit = studyViewModel::submitCurrentArticle,
                        onNextArticle = studyViewModel::goToSecondArticle,
                        onLoadReplacement = studyViewModel::loadReplacementArticle,
                        onExitUnlocked = ::unlockAndExit,
                        onOpenLookup = studyViewModel::openLookupDialog,
                        onCloseLookup = studyViewModel::closeLookupDialog,
                        onLookupQueryChange = studyViewModel::updateLookupQuery,
                        onSubmitLookup = studyViewModel::submitLookupWord,
                        onLookupSelectedText = studyViewModel::lookupSelectedText,
                        onRequestExplanation = studyViewModel::requestExplanation,
                        onEmergencyExit = {
                            studyViewModel.triggerEmergencyExit {
                                emergencyExitToHome()
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        loadFromIntent(intent, forceQuizReload = true)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun loadFromIntent(intent: Intent, forceQuizReload: Boolean) {
        val dateString = intent.getStringExtra(AlarmScheduler.EXTRA_DATE_STRING)
            ?: ScheduleCalculator.formatDate(System.currentTimeMillis())
        val slotLabel = intent.getStringExtra(AlarmScheduler.EXTRA_SLOT_LABEL)
            ?: ScheduleCalculator.inferAlarmSlot().timeLabel
        val isTest = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_TEST, false)
        val slot = StudySlot.fromTimeLabel(slotLabel)

        isQuizSlot = slot.kind == StudySlotKind.KANJI_QUIZ
        if (isQuizSlot) {
            quizLockViewModel.loadQuiz(
                dateString = dateString,
                slot = slot,
                isTest = isTest,
                forceReload = forceQuizReload
            )
        } else {
            studyViewModel.loadSession(dateString = dateString, slotLabel = slotLabel, isTest = isTest)
        }
    }

    private fun configureLockWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun tryStartLockTask() {
        runCatching {
            startLockTask()
            lockTaskActive = true
        }
    }

    private fun unlockAndExit() {
        if (lockTaskActive) {
            runCatching { stopLockTask() }
            lockTaskActive = false
        }
        LockForegroundService.stop(this)
        finishAndRemoveTask()
    }

    private fun emergencyExitToHome() {
        if (lockTaskActive) {
            runCatching { stopLockTask() }
            lockTaskActive = false
        }
        LockForegroundService.stop(this)
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(homeIntent)
        }
        finishAndRemoveTask()
    }

    companion object {
        fun createIntent(
            context: Context,
            dateString: String,
            slotLabel: String,
            isTest: Boolean
        ): Intent = Intent(context, LockActivity::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_DATE_STRING, dateString)
            putExtra(AlarmScheduler.EXTRA_SLOT_LABEL, slotLabel)
            putExtra(AlarmScheduler.EXTRA_IS_TEST, isTest)
        }
    }
}
