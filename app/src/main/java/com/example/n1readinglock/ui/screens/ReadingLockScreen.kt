package com.example.n1readinglock.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.n1readinglock.data.ContentSource
import com.example.n1readinglock.model.QuizQuestion
import com.example.n1readinglock.model.VocabLookupResult
import com.example.n1readinglock.ui.components.CategoryBadge
import com.example.n1readinglock.ui.components.InteractiveReadingText
import com.example.n1readinglock.ui.components.StepProgressIndicator
import com.example.n1readinglock.ui.components.extractQuestionHighlights
import com.example.n1readinglock.ui.viewmodel.ArticleEvalState
import com.example.n1readinglock.ui.viewmodel.StudyUiState
import com.example.n1readinglock.ui.viewmodel.StudyViewModel

@Composable
fun ReadingLockScreen(
    uiState: StudyUiState,
    onSelectAnswer: (questionIndex: Int, optionIndex: Int) -> Unit,
    onSubmit: () -> Unit,
    onNextArticle: () -> Unit,
    onLoadReplacement: () -> Unit,
    onExitUnlocked: () -> Unit,
    onOpenLookup: () -> Unit,
    onCloseLookup: () -> Unit,
    onLookupQueryChange: (String) -> Unit,
    onSubmitLookup: () -> Unit,
    onLookupSelectedText: (String) -> Unit = {},
    onRequestExplanation: (Int) -> Unit = {},
    onEmergencyExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val article = uiState.currentArticle
    var showEmergencyDialog by remember { mutableStateOf(false) }

    if (showEmergencyDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyDialog = false },
            title = { Text("緊急退出しますか？") },
            text = {
                Text(
                    "この読解課題は未完了扱いとなります。\n" +
                        "本日中にアプリを再度開くと必ず続きから再開する必要があります。" +
                        "本日中に完了しない場合、連続学習記録（ストリーク）がリセットされます。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEmergencyDialog = false
                        onEmergencyExit()
                    }
                ) {
                    Text("緊急退出する", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text("キャンセル")
                }
            }
        )
    }

    LaunchedEffect(uiState.currentArticleIndex, article?.title) {
        scrollState.scrollTo(0)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        if (uiState.isLoading || article == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "読解問題を準備しています…",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.isTest) {
                        TextButton(onClick = onExitUnlocked) {
                            Text(
                                text = "テストを終了する",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (uiState.canEmergencyExit) {
                        TextButton(onClick = { showEmergencyDialog = true }) {
                            Text(
                                text = "緊急退出",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
            return@Scaffold
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            // Header & Step Indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                StepProgressIndicator(
                    currentStepIndex = uiState.currentArticleIndex,
                    firstPassed = uiState.firstArticlePassed,
                    secondPassed = uiState.secondArticlePassed
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CategoryBadge(
                        label = when {
                            uiState.isTest && uiState.contentSource == ContentSource.GEMINI -> "テスト・AI出題"
                            uiState.isTest && uiState.contentSource == ContentSource.FALLBACK -> "テスト・予備問題"
                            uiState.isTest -> "テスト"
                            uiState.contentSource == ContentSource.GEMINI -> "AI出題"
                            uiState.contentSource == ContentSource.FALLBACK -> "予備問題"
                            else -> uiState.slot.timeLabel
                        },
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenLookup)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "語句を調べる",
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Section Title
            Text(
                text = article.category.sectionTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )

            // Fallback / AI notice if any
            AnimatedVisibility(visible = !uiState.statusNotice.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.statusNotice.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Reading Passage Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "点線の語句をタップすると読み・意味を表示します",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(16.dp))
                    val highlightedPhrases = remember(article.content, article.questions) {
                        extractQuestionHighlights(article.content, article.questions)
                    }
                    InteractiveReadingText(
                        content = article.content,
                        difficultWords = article.difficultWords,
                        highlightedPhrases = highlightedPhrases,
                        onLookupSelectedText = onLookupSelectedText
                    )
                }
            }

            // Result banner (after submission)
            if (uiState.evalState == ArticleEvalState.PASSED) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.sessionUnlocked) {
                                Icons.Rounded.LockOpen
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (uiState.sessionUnlocked) {
                                    "合格！ロックを解除しました"
                                } else {
                                    "第1問 合格（${uiState.correctCount}/${article.questions.size} 正解）"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = if (uiState.sessionUnlocked) {
                                    "本日の読解学習を完了しました。お疲れさまでした！"
                                } else {
                                    "解説を確認したら、第2問へ進んでください。"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            } else if (uiState.evalState == ArticleEvalState.FAILED_ALL) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "全問不正解です。新しい問題に挑戦してください",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Questions
            article.questions.forEachIndexed { qIndex, question ->
                QuestionCard(
                    questionNumber = qIndex + 1,
                    question = question,
                    selectedOptionIndex = uiState.selectedAnswers[qIndex],
                    showResult = uiState.evalState != ArticleEvalState.ANSWERING,
                    isExplaining = qIndex in uiState.explainingQuestionIndices,
                    explanationError = uiState.explanationErrors[qIndex],
                    onSelectOption = { optIndex -> onSelectAnswer(qIndex, optIndex) },
                    onRequestExplanation = { onRequestExplanation(qIndex) }
                )
            }

            // Bottom Action Button
            Spacer(modifier = Modifier.height(4.dp))
            when (uiState.evalState) {
                ArticleEvalState.ANSWERING -> {
                    Button(
                        onClick = onSubmit,
                        enabled = uiState.canSubmit,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "回答を確定する",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                ArticleEvalState.PASSED -> {
                    if (uiState.sessionUnlocked) {
                        Button(
                            onClick = onExitUnlocked,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            ),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "アプリを終了する",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    } else {
                        Button(
                            onClick = onNextArticle,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "第2問：ニュース・報道へ",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                ArticleEvalState.FAILED_ALL -> {
                    Button(
                        onClick = onLoadReplacement,
                        enabled = !uiState.isReplacingArticle,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        contentPadding = PaddingValues(vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (uiState.isReplacingArticle) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("新しい問題を生成中…")
                        } else {
                            Text(
                                text = "次の問題へ",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
            if (uiState.isTest && !uiState.sessionUnlocked) {
                TextButton(
                    onClick = onExitUnlocked,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "テストを終了する",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (!uiState.isTest && !uiState.sessionUnlocked && uiState.canEmergencyExit) {
                TextButton(
                    onClick = { showEmergencyDialog = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(
                        text = "緊急退出",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (uiState.isLookupDialogOpen) {
            VocabLookupDialog(
                query = uiState.lookupQuery,
                isLoading = uiState.isLookingUpWord,
                result = uiState.lookupResult,
                errorMessage = uiState.lookupError,
                onQueryChange = onLookupQueryChange,
                onSubmit = onSubmitLookup,
                onDismiss = onCloseLookup
            )
        }
    }
}

@Composable
private fun VocabLookupDialog(
    query: String,
    isLoading: Boolean,
    result: VocabLookupResult?,
    errorMessage: String?,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "語句を調べる",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "分からない語句を入力してください（最大${StudyViewModel.MAX_LOOKUP_LENGTH}文字・活用形も可）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("例：失う、均衡") },
                    singleLine = true,
                    enabled = !isLoading,
                    supportingText = {
                        Text("${query.length}/${StudyViewModel.MAX_LOOKUP_LENGTH}")
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (result != null) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = result.displayWord,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (result.reading.isNotBlank()) {
                                    Text(
                                        text = "【${result.reading}】",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (result.hanViet.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        text = "Hán Việt: ${result.hanViet.uppercase()}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = result.meaning,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when {
                                    result.isMatchedInContent && result.matchedSurface != result.displayWord ->
                                        "本文中の「${result.matchedSurface}」に点線を追加しました"
                                    result.isMatchedInContent ->
                                        "本文の語句に点線を追加しました"
                                    else ->
                                        "本文中に一致する語句が見つかりませんでした"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (result.isMatchedInContent) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onSubmit,
                enabled = !isLoading && query.isNotBlank(),
                shape = RoundedCornerShape(12.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("検索中…")
                } else {
                    Text("調べる")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isLoading
            ) {
                Text("閉じる")
            }
        }
    )
}

@Composable
private fun QuestionCard(
    questionNumber: Int,
    question: QuizQuestion,
    selectedOptionIndex: Int?,
    showResult: Boolean,
    isExplaining: Boolean,
    explanationError: String?,
    onSelectOption: (Int) -> Unit,
    onRequestExplanation: () -> Unit
) {
    val labels = listOf("A", "B", "C", "D")
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "設問 $questionNumber",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = question.questionText,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            question.options.forEachIndexed { index, optionText ->
                val isSelected = selectedOptionIndex == index
                val isCorrect = index == question.correctIndex

                val containerColor = when {
                    showResult && isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
                    showResult && isSelected -> MaterialTheme.colorScheme.errorContainer
                    isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }
                val borderColor = when {
                    showResult && isCorrect -> MaterialTheme.colorScheme.tertiary
                    showResult && isSelected -> MaterialTheme.colorScheme.error
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !showResult) { onSelectOption(index) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = if (showResult) null else ({ onSelectOption(index) }),
                            colors = RadioButtonDefaults.colors(
                                selectedColor = if (showResult && !isCorrect) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        )
                        Text(
                            text = "${labels.getOrElse(index) { (index + 1).toString() }}. ",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = optionText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (showResult) {
                if (question.explanation.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "解説（正解：${labels.getOrElse(question.correctIndex) { "" }}）",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = question.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilledTonalButton(
                            onClick = onRequestExplanation,
                            enabled = !isExplaining,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            if (isExplaining) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("解説を生成中…")
                            } else {
                                Text("解説を見る")
                            }
                        }
                        if (!explanationError.isNullOrBlank()) {
                            Text(
                                text = explanationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}
