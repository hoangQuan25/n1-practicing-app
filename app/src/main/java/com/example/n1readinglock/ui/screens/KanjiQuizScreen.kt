package com.example.n1readinglock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiQuizQuestionMode
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.QuizTimerOption
import com.example.n1readinglock.ui.components.CategoryBadge
import com.example.n1readinglock.ui.viewmodel.KanjiQuizSessionState
import com.example.n1readinglock.ui.viewmodel.KanjiUiState
import kotlinx.coroutines.delay
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KanjiQuizScreen(
    allKanji: List<KanjiRecord>,
    uiState: KanjiUiState,
    onBack: () -> Unit,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleColorFilter: (KanjiFamiliarity) -> Unit,
    onSetMode: (KanjiQuizQuestionMode) -> Unit,
    onSetTimer: (QuizTimerOption) -> Unit,
    onSetQuestionCount: (Int) -> Unit,
    onStartQuiz: () -> Unit,
    onSelectAnswer: (Int) -> Unit,
    onTimedOut: () -> Unit,
    onNextQuestion: () -> Unit,
    onExitSessionToSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val session = uiState.quizSession
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            session == null -> "漢字・単語クイズ設定"
                            session.finished -> "クイズ結果"
                            session.isStreakMode -> "ストリーク（現在 ${session.correctCount} 連続）"
                            else -> "復習クイズ（${session.currentIndex + 1} / ${session.questions.size}）"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (session == null) onBack() else onExitSessionToSetup()
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "戻る")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        if (session == null) {
            QuizSetupContent(
                allKanji = allKanji,
                uiState = uiState,
                onSetLevelFilter = onSetLevelFilter,
                onToggleColorFilter = onToggleColorFilter,
                onSetMode = onSetMode,
                onSetTimer = onSetTimer,
                onSetQuestionCount = onSetQuestionCount,
                onStartQuiz = onStartQuiz,
                modifier = Modifier.padding(innerPadding)
            )
        } else if (session.finished) {
            QuizResultContent(
                session = session,
                onRetry = onStartQuiz,
                onBackToSetup = onExitSessionToSetup,
                modifier = Modifier.padding(innerPadding)
            )
        } else {
            QuizPlayContent(
                session = session,
                onSelectAnswer = onSelectAnswer,
                onTimedOut = onTimedOut,
                onNextQuestion = onNextQuestion,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizSetupContent(
    allKanji: List<KanjiRecord>,
    uiState: KanjiUiState,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleColorFilter: (KanjiFamiliarity) -> Unit,
    onSetMode: (KanjiQuizQuestionMode) -> Unit,
    onSetTimer: (QuizTimerOption) -> Unit,
    onSetQuestionCount: (Int) -> Unit,
    onStartQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val matchingKanji = remember(allKanji, uiState.quizLevelFilter, uiState.quizColorFilters) {
        allKanji.filter { r ->
            val lvlOk = uiState.quizLevelFilter == null || r.jlptLevel == uiState.quizLevelFilter
            val colorOk = uiState.quizColorFilters.isEmpty() || r.familiarity in uiState.quizColorFilters
            lvlOk && colorOk
        }
    }
    val matchingWordCount = remember(matchingKanji) { matchingKanji.sumOf { it.words.size } }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text("出題レベル", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "すべて", 1 to "N1", 2 to "N2", 0 to "その他").forEach { (lvl, label) ->
                        FilterChip(
                            selected = uiState.quizLevelFilter == lvl,
                            onClick = { onSetLevelFilter(lvl) },
                            label = { Text(label) }
                        )
                    }
                }

                Text("習熟度フィルタ（複数選択可・未選択で全部）", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KanjiFamiliarity.entries.forEach { fam ->
                        FilterChip(
                            selected = fam in uiState.quizColorFilters,
                            onClick = { onToggleColorFilter(fam) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(fam.bgColorHex))
                                        .border(
                                            width = if (fam.borderColorHex != null) 1.5.dp else 1.dp,
                                            color = when {
                                                fam.borderColorHex != null -> Color(fam.borderColorHex)
                                                fam == KanjiFamiliarity.BLACK -> Color.White.copy(alpha = 0.5f)
                                                else -> Color.Transparent
                                            },
                                            shape = CircleShape
                                        )
                                )
                            },
                            label = { Text(fam.shortLabelJa) }
                        )
                    }
                }
                Text(
                    text = "出題比率の重み：緑1 : 橙2 : 赤4 : 赤枠5 : 黒6（選択した色の中で配分）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "対象：${matchingKanji.size} 文字 ／ ${matchingWordCount} 単語",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Text("出題形式", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KanjiQuizQuestionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.quizMode == mode,
                            onClick = { onSetMode(mode) },
                            label = { Text(mode.labelJa) }
                        )
                    }
                }

                Text("問題数", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 50).forEach { count ->
                        FilterChip(
                            selected = uiState.quizQuestionCount == count,
                            onClick = { onSetQuestionCount(count) },
                            label = { Text("${count}問") }
                        )
                    }
                    FilterChip(
                        selected = uiState.quizQuestionCount == 0,
                        onClick = { onSetQuestionCount(0) },
                        label = { Text("ストリーク") }
                    )
                }
                if (uiState.quizQuestionCount == 0) {
                    Text(
                        text = "間違えるまで連続出題します（最高記録：${uiState.quizBestStreak} 連続）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text("制限時間（1問あたり）", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuizTimerOption.entries.forEach { timer ->
                        FilterChip(
                            selected = uiState.quizTimerOption == timer,
                            onClick = { onSetTimer(timer) },
                            label = { Text(timer.labelJa) }
                        )
                    }
                }
            }
        }

        if (!uiState.quizSetupError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = uiState.quizSetupError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = onStartQuiz,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("クイズを開始する", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun QuizPlayContent(
    session: KanjiQuizSessionState,
    onSelectAnswer: (Int) -> Unit,
    onTimedOut: () -> Unit,
    onNextQuestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val question = session.currentQuestion ?: return
    val answered = session.selectedOptionIndex != null || session.timedOut
    val labels = listOf("A", "B", "C", "D")

    val timerSeconds = session.timerOption.seconds
    var remainingFraction by remember(session.currentIndex, timerSeconds) { mutableFloatStateOf(1f) }

    LaunchedEffect(session.currentIndex, answered, timerSeconds) {
        if (timerSeconds != null && !answered) {
            val totalMillis = timerSeconds * 1_000L
            val stepMillis = 50L
            var elapsed = 0L
            remainingFraction = 1f
            while (elapsed < totalMillis) {
                delay(stepMillis)
                elapsed += stepMillis
                remainingFraction = (1f - elapsed.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
            }
            onTimedOut()
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            CategoryBadge(label = question.kind.badgeJa)
            Text(
                text = if (session.isStreakMode) {
                    "連続 ${session.correctCount}（最高 ${session.bestStreak}）"
                } else {
                    "正解 ${session.correctCount} / ${session.currentIndex + if (answered) 1 else 0}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (timerSeconds != null) {
            val remainingSec = ceil(remainingFraction * timerSeconds).toInt().coerceAtLeast(0)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = if (remainingFraction < 0.35f) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (session.timedOut) "時間切れ" else "残り ${remainingSec}秒",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (remainingFraction < 0.35f || session.timedOut) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                LinearProgressIndicator(
                    progress = { remainingFraction },
                    color = if (remainingFraction < 0.35f) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        // Question card
        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 26.dp)
            ) {
                Text(
                    text = question.promptMain,
                    fontSize = if (question.promptMain.length <= 2) 48.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = question.promptSub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // 4 unique options
        question.options.forEachIndexed { idx, opt ->
            val isSelected = session.selectedOptionIndex == idx
            val isCorrect = idx == question.correctIndex

            val containerColor = when {
                answered && isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                answered && isSelected -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            }
            val borderColor = when {
                answered && isCorrect -> MaterialTheme.colorScheme.tertiary
                answered && isSelected -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outline
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !answered) { onSelectAnswer(idx) }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "${labels.getOrElse(idx) { "" }}.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = opt,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (answered && isCorrect) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else if (answered && isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (answered) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Button(
                onClick = onNextQuestion,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val showFinish = if (session.isStreakMode) {
                    session.endedByMistake
                } else {
                    session.currentIndex + 1 >= session.questions.size
                }
                Text(
                    text = if (showFinish) "結果を見る" else "次の問題へ",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun QuizResultContent(
    session: KanjiQuizSessionState,
    onRetry: () -> Unit,
    onBackToSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = session.questions.size.coerceAtLeast(1)
    val percent = (session.correctCount * 100) / total
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp)
            ) {
                if (session.isStreakMode) {
                    Text(
                        text = if (session.isNewRecord) "🎉 新記録達成！" else "ストリーク終了",
                        style = MaterialTheme.typography.titleLarge,
                        color = if (session.isNewRecord) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = "${session.correctCount}",
                        fontSize = 52.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "連続正解（最高記録：${session.bestStreak}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "お疲れさまでした",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${session.correctCount} / $total",
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "正答率 $percent%",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
        Button(
            onClick = onRetry,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("同じ条件でもう一度")
        }
        FilledTonalButton(
            onClick = onBackToSetup,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("クイズ設定に戻る")
        }
    }
}
