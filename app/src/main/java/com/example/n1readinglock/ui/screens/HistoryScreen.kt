package com.example.n1readinglock.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.n1readinglock.model.ReadingArticle
import com.example.n1readinglock.model.StudySessionRecord
import com.example.n1readinglock.scheduler.ScheduleCalculator
import com.example.n1readinglock.ui.components.CategoryBadge
import com.example.n1readinglock.ui.components.InteractiveReadingText
import com.example.n1readinglock.ui.components.extractQuestionHighlights

private enum class ArticleLanguageTab {
    JAPANESE,
    VIETNAMESE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    sessions: List<StudySessionRecord>,
    translationLoadingIds: Set<Long>,
    translationErrors: Map<Long, String>,
    onRequestTranslation: (ReadingArticle) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    explainingQuestionKeys: Set<String> = emptySet(),
    explanationErrors: Map<String, String> = emptyMap(),
    onRequestExplanation: (ReadingArticle, Int) -> Unit = { _, _ -> }
) {
    var selectedSessionId by rememberSaveable { mutableStateOf<Long?>(null) }

    val currentDetail = selectedSessionId?.let { id -> sessions.firstOrNull { it.id == id } }
    if (currentDetail != null) {
        BackHandler { selectedSessionId = null }
        HistoryDetailScreen(
            session = currentDetail,
            translationLoadingIds = translationLoadingIds,
            translationErrors = translationErrors,
            explainingQuestionKeys = explainingQuestionKeys,
            explanationErrors = explanationErrors,
            onRequestTranslation = onRequestTranslation,
            onRequestExplanation = onRequestExplanation,
            onBack = { selectedSessionId = null },
            modifier = modifier
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("過去の学習履歴") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "戻る"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        if (sessions.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp)
            ) {
                Text(
                    text = "まだ学習履歴がありません。\n直近10日分の問題と解説がここに保存されます。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            item {
                Text(
                    text = "直近10日間の学習記録（10日より古い記録は自動削除されます）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            items(sessions, key = { it.id }) { session ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { selectedSessionId = session.id }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${session.dayNumber}日目",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${ScheduleCalculator.formatDisplayDate(session.dateString)} - ${session.slot.timeLabel}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = session.articles.joinToString(" / ") { it.title },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val isUpcoming = !session.isCompleted &&
                                ScheduleCalculator.isUpcomingSession(session.dateString, session.slot)
                            CategoryBadge(
                                label = when {
                                    session.isCompleted -> "完了済み"
                                    isUpcoming -> "先読み済み"
                                    else -> "未完了"
                                },
                                containerColor = when {
                                    session.isCompleted -> MaterialTheme.colorScheme.tertiaryContainer
                                    isUpcoming -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = when {
                                    session.isCompleted -> MaterialTheme.colorScheme.onTertiaryContainer
                                    isUpcoming -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDetailScreen(
    session: StudySessionRecord,
    translationLoadingIds: Set<Long>,
    translationErrors: Map<Long, String>,
    explainingQuestionKeys: Set<String>,
    explanationErrors: Map<String, String>,
    onRequestTranslation: (ReadingArticle) -> Unit,
    onRequestExplanation: (ReadingArticle, Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "${session.dayNumber}日目（${ScheduleCalculator.formatDisplayDate(session.dateString)} ${session.slot.timeLabel}）",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "戻る"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = if (session.isCompleted) {
                    "点線の語句をタップすると、読みと意味を確認できます。タブでベトナム語訳にも切り替えられます。"
                } else {
                    "点線の語句をタップすると、読みと意味を確認できます。設問・解説・ベトナム語訳は学習完了後に表示されます。"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            session.articles.forEach { article ->
                HistoryArticleCard(
                    article = article,
                    isSessionCompleted = session.isCompleted,
                    isTranslating = article.id in translationLoadingIds,
                    translationError = translationErrors[article.id],
                    explainingQuestionKeys = explainingQuestionKeys,
                    explanationErrors = explanationErrors,
                    onRequestTranslation = { onRequestTranslation(article) },
                    onRequestExplanation = { qIdx -> onRequestExplanation(article, qIdx) }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HistoryArticleCard(
    article: ReadingArticle,
    isSessionCompleted: Boolean,
    isTranslating: Boolean,
    translationError: String?,
    explainingQuestionKeys: Set<String>,
    explanationErrors: Map<String, String>,
    onRequestTranslation: () -> Unit,
    onRequestExplanation: (Int) -> Unit
) {
    val labels = listOf("A", "B", "C", "D")
    var selectedTab by rememberSaveable(article.id) { mutableStateOf(ArticleLanguageTab.JAPANESE) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            CategoryBadge(label = article.category.sectionTitle)
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (isSessionCompleted) {
                LanguageTabSwitcher(
                    selectedTab = selectedTab,
                    onSelectTab = { tab ->
                        selectedTab = tab
                        if (tab == ArticleLanguageTab.VIETNAMESE &&
                            article.translationVi.isBlank() &&
                            !isTranslating
                        ) {
                            onRequestTranslation()
                        }
                    }
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (!isSessionCompleted || selectedTab == ArticleLanguageTab.JAPANESE) {
                val highlightedPhrases = remember(
                    article.content,
                    article.questions,
                    isSessionCompleted
                ) {
                    if (isSessionCompleted) {
                        extractQuestionHighlights(article.content, article.questions)
                    } else {
                        emptyList()
                    }
                }
                InteractiveReadingText(
                    content = article.content,
                    difficultWords = article.difficultWords,
                    highlightedPhrases = highlightedPhrases
                )
            } else {
                when {
                    article.translationVi.isNotBlank() -> {
                        Text(
                            text = article.translationVi,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    isTranslating -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 12.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "ベトナム語に翻訳しています…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    translationError != null -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = translationError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            FilledTonalButton(
                                onClick = onRequestTranslation,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("再試行")
                            }
                        }
                    }

                    else -> {
                        FilledTonalButton(
                            onClick = onRequestTranslation,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("ベトナム語訳を取得する")
                        }
                    }
                }
            }
            if (isSessionCompleted) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                article.questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = "設問 ${idx + 1}：${q.questionText}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            q.options.forEachIndexed { optIdx, opt ->
                                val isCorrect = optIdx == q.correctIndex
                                Text(
                                    text = "${labels.getOrElse(optIdx) { "" }}. $opt" +
                                        if (isCorrect) "（正解）" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCorrect) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (q.explanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "解説：${q.explanation}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                val expKey = "${article.id}_$idx"
                                val isExplaining = expKey in explainingQuestionKeys
                                val expError = explanationErrors[expKey]
                                Spacer(modifier = Modifier.height(4.dp))
                                FilledTonalButton(
                                    onClick = { onRequestExplanation(idx) },
                                    enabled = !isExplaining,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    if (isExplaining) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("解説を生成中…")
                                    } else {
                                        Text("解説を見る")
                                    }
                                }
                                if (!expError.isNullOrBlank()) {
                                    Text(
                                        text = expError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "設問・解説・ベトナム語訳は学習完了後に表示されます",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageTabSwitcher(
    selectedTab: ArticleLanguageTab,
    onSelectTab: (ArticleLanguageTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(4.dp)
        ) {
            TabPill(
                label = "日本語",
                selected = selectedTab == ArticleLanguageTab.JAPANESE,
                onClick = { onSelectTab(ArticleLanguageTab.JAPANESE) },
                modifier = Modifier.weight(1f)
            )
            TabPill(
                label = "Tiếng Việt",
                selected = selectedTab == ArticleLanguageTab.VIETNAMESE,
                onClick = { onSelectTab(ArticleLanguageTab.VIETNAMESE) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
