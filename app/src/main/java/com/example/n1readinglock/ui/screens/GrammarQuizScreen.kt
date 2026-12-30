package com.example.n1readinglock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.ui.viewmodel.GrammarQuizSessionState
import com.example.n1readinglock.ui.viewmodel.GrammarUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrammarQuizScreen(
    allGrammar: List<GrammarRecord>,
    uiState: GrammarUiState,
    onBack: () -> Unit,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleMasteryFilter: (GrammarMastery) -> Unit,
    onSetQuestionCount: (Int) -> Unit,
    onStartQuiz: () -> Unit,
    onSelectAnswer: (Int) -> Unit,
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
                            session == null -> "文法クイズ設定"
                            session.finished -> "クイズ結果"
                            session.isStreakMode -> "ストリーク（現在 ${session.correctCount} 連続）"
                            else -> "文法クイズ（${session.currentIndex + 1} / ${session.questions.size}）"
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
        when {
            session == null -> GrammarQuizSetupContent(
                allGrammar = allGrammar,
                uiState = uiState,
                onSetLevelFilter = onSetLevelFilter,
                onToggleMasteryFilter = onToggleMasteryFilter,
                onSetQuestionCount = onSetQuestionCount,
                onStartQuiz = onStartQuiz,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            session.finished -> GrammarQuizResultContent(
                session = session,
                onRetry = onStartQuiz,
                onBackToList = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            else -> GrammarQuizQuestionContent(
                session = session,
                onSelectAnswer = onSelectAnswer,
                onNextQuestion = onNextQuestion,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrammarQuizSetupContent(
    allGrammar: List<GrammarRecord>,
    uiState: GrammarUiState,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleMasteryFilter: (GrammarMastery) -> Unit,
    onSetQuestionCount: (Int) -> Unit,
    onStartQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eligiblePool = remember(allGrammar) {
        allGrammar.filter { it.hasMeaningVi && it.examples.isNotEmpty() }
    }
    val eligibleN2 = remember(eligiblePool) { eligiblePool.count { it.jlptLevel == 2 } }
    val eligibleN1 = remember(eligiblePool) { eligiblePool.count { it.jlptLevel == 1 } }
    val selectedEligible = remember(eligiblePool, uiState.quizLevelFilter, uiState.quizMasteryFilters) {
        eligiblePool.count { record ->
            val levelOk = uiState.quizLevelFilter == null || record.jlptLevel == uiState.quizLevelFilter
            val masteryOk = uiState.quizMasteryFilters.isEmpty() || record.mastery in uiState.quizMasteryFilters
            levelOk && masteryOk
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "出題形式・重み付け",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "文法パターンとランダムな例文を表示し、4択から正しいベトナム語の意味を選びます。\n出題重み：緑 1 ・ 黄 2 ・ 赤 3（重複なし）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "レベル",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = uiState.quizLevelFilter == null,
                        onClick = { onSetLevelFilter(null) },
                        label = { Text("すべて (${eligiblePool.size})") }
                    )
                    FilterChip(
                        selected = uiState.quizLevelFilter == 2,
                        onClick = { onSetLevelFilter(2) },
                        label = { Text("N2 ($eligibleN2)") }
                    )
                    FilterChip(
                        selected = uiState.quizLevelFilter == 1,
                        onClick = { onSetLevelFilter(1) },
                        label = { Text("N1 ($eligibleN1)") }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "習得度（未選択＝すべて）",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GrammarMastery.entries.forEach { mastery ->
                        val count = eligiblePool.count {
                            it.mastery == mastery &&
                                (uiState.quizLevelFilter == null || it.jlptLevel == uiState.quizLevelFilter)
                        }
                        FilterChip(
                            selected = mastery in uiState.quizMasteryFilters,
                            onClick = { onToggleMasteryFilter(mastery) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color(mastery.borderColorHex))
                                )
                            },
                            label = { Text("${mastery.shortLabelJa} ($count)") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "問題数",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (uiState.quizQuestionCount == 0) {
                        "間違えるまで連続出題します（対象：${selectedEligible}件・最高記録：${uiState.quizBestStreak} 連続）"
                    } else {
                        "対象（翻訳済）：${selectedEligible}件（実際の出題数は最大${minOf(selectedEligible, uiState.quizQuestionCount)}問）"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (uiState.quizQuestionCount == 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        if (uiState.quizSetupError != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(12.dp),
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
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = selectedEligible > 0 && eligiblePool.size >= 4
        ) {
            Text(
                text = "クイズ開始",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun GrammarQuizQuestionContent(
    session: GrammarQuizSessionState,
    onSelectAnswer: (Int) -> Unit,
    onNextQuestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val question = session.currentQuestion ?: return
    val answered = session.selectedOptionIndex != null
    var showHintMeaning by remember(session.currentIndex) { mutableStateOf(false) }
    val progress = (session.currentIndex + 1).toFloat() / session.questions.size.toFloat()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (session.isStreakMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "連続正解：${session.correctCount}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "最高記録：${session.bestStreak}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.8.dp, Color(question.mastery.borderColorHex)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = if (question.jlptLevel == 1) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = when (question.jlptLevel) {
                                1 -> "N1"
                                2 -> "N2"
                                else -> "その他"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (question.jlptLevel == 1) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "この文法の意味はどれですか？",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = question.pattern,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "例文",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = buildHighlightedGrammarText(
                                raw = question.exampleJp,
                                highlightColor = MaterialTheme.colorScheme.primary
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            lineHeight = 24.sp
                        )

                        if (question.exampleMeaning.isNotBlank()) {
                            if (answered || showHintMeaning) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = if (question.exampleIsVietnamese) {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = if (question.exampleIsVietnamese) "VI" else "EN",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (question.exampleIsVietnamese) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                    Text(
                                        text = question.exampleMeaning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Spacer(modifier = Modifier.height(4.dp))
                                TextButton(onClick = { showHintMeaning = true }) {
                                    Text("例文訳をヒント表示")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Options
        question.options.forEachIndexed { index, option ->
            val isSelected = session.selectedOptionIndex == index
            val isCorrect = index == question.correctIndex

            val containerColor = when {
                !answered -> MaterialTheme.colorScheme.surface
                isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                isSelected -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            }
            val borderColor = when {
                !answered -> MaterialTheme.colorScheme.outlineVariant
                isCorrect -> MaterialTheme.colorScheme.tertiary
                isSelected -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = BorderStroke(1.5.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !answered) { onSelectAnswer(index) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = listOf("A", "B", "C", "D").getOrElse(index) { "${index + 1}" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    if (answered && isCorrect) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "正解",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else if (answered && isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = "不正解",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (answered) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(14.dp)
                )
            }

            Button(
                onClick = onNextQuestion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                val isFinish = if (session.isStreakMode) {
                    session.endedByMistake
                } else {
                    session.currentIndex + 1 >= session.questions.size
                }
                Text(
                    text = if (isFinish) "結果を見る" else "次の問題へ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun GrammarQuizResultContent(
    session: GrammarQuizSessionState,
    onRetry: () -> Unit,
    onBackToList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = session.questions.size.coerceAtLeast(1)
    val percent = (session.correctCount * 100) / total

    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (session.isStreakMode) {
            Text(
                text = if (session.isNewRecord) "🎉 新記録達成！" else "ストリーク終了",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (session.isNewRecord) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "${session.correctCount}",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "連続正解（最高記録：${session.bestStreak}）",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        } else {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${session.correctCount} / ${session.questions.size} 問正解",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
        }
        Spacer(modifier = Modifier.height(28.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("もう一度挑戦", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        FilledTonalButton(
            onClick = onBackToList,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("文法一覧に戻る")
        }
    }
}
