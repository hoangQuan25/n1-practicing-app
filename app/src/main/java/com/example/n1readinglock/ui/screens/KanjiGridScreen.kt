package com.example.n1readinglock.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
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
import androidx.compose.ui.unit.sp
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.ui.viewmodel.KanjiUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KanjiGridScreen(
    allKanji: List<KanjiRecord>,
    uiState: KanjiUiState,
    onSelectKanji: (String) -> Unit,
    onOpenAddKanji: () -> Unit,
    onOpenQuiz: () -> Unit,
    onSyncApi: () -> Unit,
    onStartBatchEnrich: () -> Unit,
    onStopBatchEnrich: () -> Unit,
    onSetLevelFilter: (Int?) -> Unit,
    onToggleColorFilter: (KanjiFamiliarity) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onDismissStatus: () -> Unit,
    modifier: Modifier = Modifier,
    gridState: LazyGridState = rememberLazyGridState(),
    panelExpanded: Boolean? = null,
    onPanelExpandedChange: ((Boolean) -> Unit)? = null
) {
    var localPanelExpanded by rememberSaveable { mutableStateOf(false) }
    val isPanelExpanded = panelExpanded ?: localPanelExpanded
    val setPanelExpanded: (Boolean) -> Unit = { value ->
        if (onPanelExpandedChange != null) onPanelExpandedChange(value) else localPanelExpanded = value
    }

    val enrichedCount = remember(allKanji) { allKanji.count { it.aiEnriched } }
    val hasActiveFilter = uiState.levelFilter != null ||
        uiState.colorFilters.isNotEmpty() ||
        uiState.searchQuery.isNotBlank()

    val filteredKanji = remember(
        allKanji,
        uiState.levelFilter,
        uiState.colorFilters,
        uiState.searchQuery
    ) {
        if (!hasActiveFilter) {
            allKanji
        } else {
            val q = uiState.searchQuery.trim().lowercase()
            allKanji.filter { item ->
                val levelOk = uiState.levelFilter == null || item.jlptLevel == uiState.levelFilter
                val colorOk = uiState.colorFilters.isEmpty() || item.familiarity in uiState.colorFilters
                val searchOk = q.isEmpty() ||
                    item.kanji.contains(q) ||
                    item.onReadings.any { it.lowercase().contains(q) } ||
                    item.kunReadings.any { it.lowercase().contains(q) } ||
                    item.meaningVi.lowercase().contains(q) ||
                    item.meaningsEn.lowercase().contains(q) ||
                    item.hanViet.lowercase().contains(q)
                levelOk && colorOk && searchOk
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Compact 1-row header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "漢字学習",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = if (allKanji.isEmpty()) {
                        "オフライン対応（N1・N2）"
                    } else {
                        "${filteredKanji.size}/${allKanji.size} ・ AI補完 $enrichedCount"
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
                        .clickable(onClick = onOpenAddKanji)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "漢字を追加",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Button(
                    onClick = onOpenQuiz,
                    enabled = allKanji.size >= 4,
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
                    Text("復習", style = MaterialTheme.typography.labelLarge)
                }

                if (allKanji.isNotEmpty()) {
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
                                contentDescription = if (isPanelExpanded) "メニューを閉じる" else "メニューを開く",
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
        }

        // Batch progress bar stays slim & visible even when panel is collapsed
        AnimatedVisibility(visible = uiState.isBatchEnriching && uiState.batchStatusText != null) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = uiState.batchStatusText.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                LinearProgressIndicator(
                    progress = {
                        if (allKanji.isEmpty()) 0f else enrichedCount.toFloat() / allKanji.size.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        // Status message banner
        AnimatedVisibility(visible = !uiState.statusMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = uiState.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissStatus, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "閉じる",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Empty state
        if (allKanji.isEmpty()) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDownload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "漢字データがまだありません",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "kanjiapi.dev からN1・N2の漢字をまとめて取得し、端末に保存してオフライン学習できます。（N2は緑、N1は黒で初期化されます）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onSyncApi,
                        enabled = !uiState.isSyncingApi,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (uiState.isSyncingApi) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("取得中…")
                        } else {
                            Text("N1・N2漢字を取得する")
                        }
                    }
                }
            }
            return@Column
        }

        // Compact active filter indicator when panel is collapsed
        AnimatedVisibility(visible = !isPanelExpanded && hasActiveFilter) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    val summary = buildList {
                        if (uiState.searchQuery.isNotBlank()) add("「${uiState.searchQuery.trim()}」")
                        uiState.levelFilter?.let {
                            add(
                                when (it) {
                                    1 -> "N1"
                                    2 -> "N2"
                                    else -> "その他"
                                }
                            )
                        }
                        if (uiState.colorFilters.isNotEmpty()) {
                            add(uiState.colorFilters.joinToString("・") { it.shortLabelJa })
                        }
                    }.joinToString(" / ")
                    Text(
                        text = "絞り込み：$summary",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearFilters,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "絞り込み解除",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Collapsible control panel (pushes grid down, never overlaps results)
        AnimatedVisibility(visible = isPanelExpanded) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    // Sync + Batch AI Enrich
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onSyncApi,
                            enabled = !uiState.isSyncingApi && !uiState.isBatchEnriching,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (uiState.isSyncingApi) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CloudDownload,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("データ同期", style = MaterialTheme.typography.labelMedium)
                        }

                        if (uiState.isBatchEnriching) {
                            FilledTonalButton(
                                onClick = onStopBatchEnrich,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("一括補完を停止", style = MaterialTheme.typography.labelMedium)
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onStartBatchEnrich,
                                enabled = enrichedCount < allKanji.size,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (enrichedCount >= allKanji.size) "AI補完済み" else "AI一括補完",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // Search input
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("漢字・読み・意味で検索", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "クリア",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Level filters
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val levels = listOf(null to "すべて", 1 to "N1", 2 to "N2", 0 to "その他")
                        levels.forEach { (lvl, label) ->
                            FilterChip(
                                selected = uiState.levelFilter == lvl,
                                onClick = { onSetLevelFilter(lvl) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }

                    // Color familiarity filters (dot shows red ring for BLACK_RED and subtle outline for BLACK)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        KanjiFamiliarity.entries.forEach { fam ->
                            val selected = fam in uiState.colorFilters
                            FilterChip(
                                selected = selected,
                                onClick = { onToggleColorFilter(fam) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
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
                                label = { Text(fam.shortLabelJa, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }
        }

        // Mesh grid
        if (filteredKanji.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = "該当する漢字がありません",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(5),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(bottom = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = filteredKanji,
                    key = { it.kanji },
                    contentType = { "kanji" }
                ) { record ->
                    KanjiMeshTile(
                        record = record,
                        onClick = { onSelectKanji(record.kanji) }
                    )
                }
            }
        }
    }
}

private val KanjiTileShape = RoundedCornerShape(12.dp)
private val EnrichedDotColor = Color.White.copy(alpha = 0.55f)

@Composable
private fun KanjiMeshTile(
    record: KanjiRecord,
    onClick: () -> Unit
) {
    val bg = Color(record.familiarity.bgColorHex)
    val outlineColor = MaterialTheme.colorScheme.outline
    val borderHex = record.familiarity.borderColorHex
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .clip(KanjiTileShape)
            .background(bg)
            .then(
                when {
                    borderHex != null -> Modifier.border(2.dp, Color(borderHex), KanjiTileShape)
                    record.familiarity == KanjiFamiliarity.BLACK -> Modifier.border(1.dp, outlineColor, KanjiTileShape)
                    else -> Modifier
                }
            )
            .clickable(onClick = onClick)
    ) {
        Text(
            text = record.kanji,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )
        if (record.aiEnriched) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(EnrichedDotColor)
            )
        }
    }
}
