package com.example.n1readinglock.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiRecord

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KanjiEditScreen(
    initialRecord: KanjiRecord?,
    isNew: Boolean,
    lookupLoading: Boolean,
    lookupResult: KanjiRecord?,
    duplicateExistingKanji: String?,
    addError: String?,
    onBack: () -> Unit,
    onCheckAndFetch: (String) -> Unit,
    onOpenExisting: (String) -> Unit,
    onSave: (KanjiRecord) -> Unit,
    onCheckDuplicateBeforeSave: (String, onOk: (String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var kanjiChar by remember(initialRecord) { mutableStateOf(initialRecord?.kanji.orEmpty()) }
    var jlptLevel by remember(initialRecord) { mutableStateOf(initialRecord?.jlptLevel ?: 0) }
    var familiarity by remember(initialRecord) {
        mutableStateOf(initialRecord?.familiarity ?: KanjiFamiliarity.BLACK)
    }
    var strokeCountText by remember(initialRecord) {
        mutableStateOf(initialRecord?.strokeCount?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var freqRankText by remember(initialRecord) {
        mutableStateOf(initialRecord?.freqRank?.toString().orEmpty())
    }
    var onReadingsText by remember(initialRecord) {
        mutableStateOf(initialRecord?.onReadings?.joinToString("、").orEmpty())
    }
    var kunReadingsText by remember(initialRecord) {
        mutableStateOf(initialRecord?.kunReadings?.joinToString("、").orEmpty())
    }
    var hanVietText by remember(initialRecord) { mutableStateOf(initialRecord?.hanViet.orEmpty()) }
    var meaningViText by remember(initialRecord) { mutableStateOf(initialRecord?.meaningVi.orEmpty()) }
    var meaningsEnText by remember(initialRecord) { mutableStateOf(initialRecord?.meaningsEn.orEmpty()) }
    var noteText by remember(initialRecord) { mutableStateOf(initialRecord?.note.orEmpty()) }

    LaunchedEffect(lookupResult) {
        lookupResult?.let { r ->
            kanjiChar = r.kanji
            jlptLevel = r.jlptLevel
            strokeCountText = r.strokeCount.takeIf { it > 0 }?.toString().orEmpty()
            freqRankText = r.freqRank?.toString().orEmpty()
            onReadingsText = r.onReadings.joinToString("、")
            kunReadingsText = r.kunReadings.joinToString("、")
            meaningsEnText = r.meaningsEn
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "漢字を追加" else "漢字を編集（${initialRecord?.kanji.orEmpty()}）") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            if (isNew) {
                val trimmedKanji = kanjiChar.trim()
                val isOverOneChar = trimmedKanji.isNotEmpty() &&
                    trimmedKanji.codePointCount(0, trimmedKanji.length) > 1
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = kanjiChar,
                        onValueChange = { kanjiChar = it },
                        label = { Text("漢字（1文字）") },
                        isError = isOverOneChar,
                        supportingText = if (isOverOneChar) {
                            { Text("漢字1文字のみにしてください（かな変換中はそのまま入力可）") }
                        } else {
                            null
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = { onCheckAndFetch(kanjiChar) },
                        enabled = !lookupLoading && trimmedKanji.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        if (lookupLoading) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        } else {
                            Text("確認・取得")
                        }
                    }
                }

                if (!addError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = addError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (duplicateExistingKanji != null) {
                                FilledTonalButton(
                                    onClick = { onOpenExisting(duplicateExistingKanji) },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("「$duplicateExistingKanji」を開く")
                                }
                            }
                        }
                    }
                }
            }

            Text("JLPTレベル", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "N1", 2 to "N2", 0 to "その他").forEach { (lvl, label) ->
                    FilterChip(
                        selected = jlptLevel == lvl,
                        onClick = { jlptLevel = lvl },
                        label = { Text(label) }
                    )
                }
            }

            Text("習熟度（色）", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KanjiFamiliarity.entries.forEach { fam ->
                    FilterChip(
                        selected = familiarity == fam,
                        onClick = { familiarity = fam },
                        label = { Text(fam.shortLabelJa) }
                    )
                }
            }

            OutlinedTextField(
                value = onReadingsText,
                onValueChange = { onReadingsText = it },
                label = { Text("音読み（、または , 区切り）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = kunReadingsText,
                onValueChange = { kunReadingsText = it },
                label = { Text("訓読み（、または , 区切り）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = hanVietText,
                onValueChange = { hanVietText = it },
                label = { Text("漢越音（大文字）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = meaningViText,
                onValueChange = { meaningViText = it },
                label = { Text("意味（ベトナム語）") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = meaningsEnText,
                onValueChange = { meaningsEnText = it },
                label = { Text("意味（英語）") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = strokeCountText,
                    onValueChange = { strokeCountText = it.filter(Char::isDigit).take(2) },
                    label = { Text("画数") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = freqRankText,
                    onValueChange = { freqRankText = it.filter(Char::isDigit).take(5) },
                    label = { Text("報道頻度") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("メモ") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                enabled = kanjiChar.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                onClick = {
                    val buildRecord: (String) -> KanjiRecord = { ch ->
                        KanjiRecord(
                            kanji = ch,
                            jlptLevel = jlptLevel,
                            familiarity = familiarity,
                            freqRank = freqRankText.toIntOrNull(),
                            strokeCount = strokeCountText.toIntOrNull() ?: 0,
                            onReadings = splitList(onReadingsText),
                            kunReadings = splitList(kunReadingsText),
                            meaningsEn = meaningsEnText.trim(),
                            meaningVi = meaningViText.trim(),
                            hanViet = hanVietText.trim().uppercase(),
                            note = noteText.trim(),
                            isCustom = initialRecord?.isCustom ?: true,
                            aiEnriched = initialRecord?.aiEnriched ?: meaningViText.isNotBlank(),
                            words = initialRecord?.words.orEmpty(),
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                    if (isNew) {
                        onCheckDuplicateBeforeSave(kanjiChar) { validCh ->
                            onSave(buildRecord(validCh))
                        }
                    } else {
                        onSave(buildRecord(initialRecord?.kanji ?: kanjiChar))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("保存する")
            }
            Spacer(modifier = Modifier.width(4.dp))
        }
    }
}

private fun splitList(raw: String): List<String> =
    raw.split('、', ',', ';', '；', '/')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
