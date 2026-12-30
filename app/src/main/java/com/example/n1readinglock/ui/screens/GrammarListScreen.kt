package com.example.n1readinglock.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarRecord
import com.example.n1readinglock.ui.viewmodel.GrammarUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarListScreen(
    allGrammar: List<GrammarRecord>,
    uiState: GrammarUiState,
    onSelectGrammar: (String) -> Unit,
    onOpenAddGrammar: () -> Unit,
    onOpenQuiz: () -> Unit,
    onStartBatchEnrich: () -> Unit,
    onStopBatchEnrich: () -> Unit,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleMasteryFilter: (GrammarMastery) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    panelExpanded: Boolean? = null,
    onPanelExpandedChange: ((Boolean) -> Unit)? = null
) {
    var localPanelExpanded by rememberSaveable { mutableStateOf(false) }
    val isPanelExpanded = panelExpanded ?: localPanelExpanded
    val setPanelExpanded: (Boolean) -> Unit = { value ->
        if (onPanelExpandedChange != null) onPanelExpandedChange(value) else localPanelExpanded = value
    }

    val enrichedCount = remember(allGrammar) { allGrammar.count { it.hasMeaningVi } }
    val n2Count = remember(allGrammar) { allGrammar.count { it.jlptLevel == 2 } }
    val n1Count = remember(allGrammar) { allGrammar.count { it.jlptLevel == 1 } }
    val otherCount = remember(allGrammar) { allGrammar.count { it.jlptLevel != 1 && it.jlptLevel != 2 } }
    val masteryCounts = remember(allGrammar) {
        allGrammar.groupingBy { it.mastery }.eachCount()
    }

    val hasActiveFilter = uiState.levelFilter != null ||
        uiState.masteryFilters.isNotEmpty() ||
        uiState.searchQuery.isNotBlank()

    val filtered = remember(
        allGrammar,
        uiState.levelFilter,
        uiState.masteryFilters,
        uiState.searchQuery
    ) {
        if (!hasActiveFilter) {
            allGrammar
        } else {
            val q = uiState.searchQuery.trim().lowercase()
            allGrammar.filter { record ->
                val levelOk = when (uiState.levelFilter) {
                    null -> true
                    0 -> record.jlptLevel != 1 && record.jlptLevel != 2
                    else -> record.jlptLevel == uiState.levelFilter
                }
                val masteryOk = uiState.masteryFilters.isEmpty() ||
                    record.mastery in uiState.masteryFilters
                val searchOk = q.isEmpty() ||
                    record.pattern.lowercase().contains(q) ||
                    record.meaningVi.lowercase().contains(q) ||
                    record.connection.lowercase().contains(q)
                levelOk && masteryOk && searchOk
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Compact header matching KanjiGridScreen
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = "文法",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (allGrammar.isEmpty()) {
                        "オフライン対応（N2・N1）"
                    } else {
                        "${filtered.size}/${allGrammar.size} ・ AI翻訳 $enrichedCount"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenAddGrammar)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "文法を追加",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = onOpenQuiz,
                    enabled = enrichedCount >= 4,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Quiz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("クイズ", style = MaterialTheme.typography.labelLarge)
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isPanelExpanded || hasActiveFilter) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { setPanelExpanded(!isPanelExpanded) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = if (isPanelExpanded) "フィルターを閉じる" else "フィルターを開く",
                            tint = if (isPanelExpanded || hasActiveFilter) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        if (hasActiveFilter && !isPanelExpanded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        // Slim batch progress bar stays visible even when filter panel is collapsed
        AnimatedVisibility(visible = uiState.isBatchEnriching && uiState.batchStatusText != null) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text(
                    text = uiState.batchStatusText.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = {
                        if (allGrammar.isEmpty()) 0f else enrichedCount.toFloat() / allGrammar.size.toFloat()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (uiState.statusMessage != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissStatus,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "閉じる",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Collapsible filter & action panel
        AnimatedVisibility(visible = isPanelExpanded) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("文法・ベトナム語の意味・接続で検索") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "クリア")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Level filter chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = uiState.levelFilter == null,
                            onClick = { onSetLevelFilter(null) },
                            label = { Text("すべて (${allGrammar.size})") }
                        )
                        FilterChip(
                            selected = uiState.levelFilter == 2,
                            onClick = { onSetLevelFilter(2) },
                            label = { Text("N2 ($n2Count)") }
                        )
                        FilterChip(
                            selected = uiState.levelFilter == 1,
                            onClick = { onSetLevelFilter(1) },
                            label = { Text("N1 ($n1Count)") }
                        )
                        if (otherCount > 0) {
                            FilterChip(
                                selected = uiState.levelFilter == 0,
                                onClick = { onSetLevelFilter(0) },
                                label = { Text("その他 ($otherCount)") }
                            )
                        }
                    }

                    // Mastery color filter chips
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        GrammarMastery.entries.forEach { mastery ->
                            val count = masteryCounts[mastery] ?: 0
                            FilterChip(
                                selected = mastery in uiState.masteryFilters,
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

                    // Actions inside panel: AI batch translate + Clear filters
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (uiState.isBatchEnriching) {
                            FilledTonalButton(
                                onClick = onStopBatchEnrich,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("翻訳停止")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onStartBatchEnrich,
                                modifier = Modifier.weight(1f),
                                enabled = allGrammar.isNotEmpty() && enrichedCount < allGrammar.size
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    if (allGrammar.isNotEmpty() && enrichedCount >= allGrammar.size) {
                                        "翻訳完了"
                                    } else {
                                        "AI一括翻訳"
                                    }
                                )
                            }
                        }

                        if (hasActiveFilter) {
                            OutlinedButton(onClick = onClearFilters) {
                                Text("リセット")
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.isSeeding && allGrammar.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("文法データを読み込み中...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "該当する文法がありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = filtered,
                    key = { it.pattern }
                ) { record ->
                    GrammarListItemCard(
                        record = record,
                        onClick = { onSelectGrammar(record.pattern) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GrammarListItemCard(
    record: GrammarRecord,
    onClick: () -> Unit
) {
    val borderColor = Color(record.mastery.borderColorHex)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.8.dp, borderColor),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (record.jlptLevel == 1) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = record.jlptLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (record.jlptLevel == 1) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (record.isCustom) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "AI追加",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "例文 ${record.examples.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (record.hasAllExamplesVi && record.hasMeaningVi) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "完全翻訳済",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    } else if (record.hasMeaningVi) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "VI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "未翻訳",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = record.pattern,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            if (record.hasMeaningVi) {
                Text(
                    text = record.meaningVi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    text = record.connection.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() }
                        ?: "タップして詳細・AI翻訳を表示",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
