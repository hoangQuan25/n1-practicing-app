package com.example.n1readinglock.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.n1readinglock.model.DifficultWord
import com.example.n1readinglock.model.QuizQuestion
import kotlin.math.roundToInt

private val QUOTED_PHRASE_REGEX = Regex("「([^」]{2,})」")

fun extractQuestionHighlights(
    content: String,
    questions: List<QuizQuestion>
): List<String> {
    if (content.isEmpty() || questions.isEmpty()) return emptyList()
    return questions
        .flatMap { q ->
            QUOTED_PHRASE_REGEX.findAll(q.questionText)
                .map { it.groupValues[1].trim() }
        }
        .filter { it.length >= 2 && content.contains(it) }
        .distinct()
}

private data class TextRange(
    val start: Int,
    val end: Int
)

private data class MatchedWordSpan(
    val start: Int,
    val end: Int,
    val word: DifficultWord
)

private data class ActiveTooltip(
    val span: MatchedWordSpan,
    val anchorRect: Rect
)

private data class SelectionMenuState(
    val rect: Rect,
    val onCopy: (() -> Unit)?,
    val onSelectAll: (() -> Unit)?
)

@Composable
fun InteractiveReadingText(
    content: String,
    difficultWords: List<DifficultWord>,
    modifier: Modifier = Modifier,
    highlightedPhrases: List<String> = emptyList(),
    onLookupSelectedText: ((String) -> Unit)? = null
) {
    val spans = remember(content, difficultWords) {
        findNonOverlappingSpans(content, difficultWords)
    }
    val highlightRanges = remember(content, highlightedPhrases) {
        findHighlightRanges(content, highlightedPhrases)
    }

    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var activeTooltip by remember(content) { mutableStateOf<ActiveTooltip?>(null) }
    var selectionMenu by remember(content) { mutableStateOf<SelectionMenuState?>(null) }
    val context = LocalContext.current
    val parentToolbar = LocalTextToolbar.current

    val customToolbar = remember(parentToolbar, onLookupSelectedText) {
        if (onLookupSelectedText == null) {
            parentToolbar
        } else {
            object : TextToolbar {
                override val status: TextToolbarStatus
                    get() = if (selectionMenu != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

                override fun showMenu(
                    rect: Rect,
                    onCopyRequested: (() -> Unit)?,
                    onPasteRequested: (() -> Unit)?,
                    onCutRequested: (() -> Unit)?,
                    onSelectAllRequested: (() -> Unit)?
                ) {
                    activeTooltip = null
                    selectionMenu = SelectionMenuState(
                        rect = rect,
                        onCopy = onCopyRequested,
                        onSelectAll = onSelectAllRequested
                    )
                }

                override fun hide() {
                    selectionMenu = null
                }
            }
        }
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val highlightBgColor = if (isDark) Color(0xFF4A3D17) else Color(0xFFFFEBA8)
    val highlightTextColor = if (isDark) Color(0xFFFFE6A3) else MaterialTheme.colorScheme.onSurface
    val underlineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)
    val activeUnderlineColor = MaterialTheme.colorScheme.primary
    val activeBgColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    val density = LocalDensity.current
    val dashEffect = remember(density) {
        val dot = with(density) { 1.8.dp.toPx() }
        val gap = with(density) { 3.2.dp.toPx() }
        PathEffect.dashPathEffect(floatArrayOf(dot, gap), 0f)
    }
    val strokeWidthPx = with(density) { 1.6.dp.toPx() }
    val verticalGapPx = with(density) { 10.dp.toPx() }

    val annotated = remember(
        content,
        spans,
        highlightRanges,
        activeTooltip,
        highlightBgColor,
        highlightTextColor,
        activeBgColor,
        activeUnderlineColor
    ) {
        buildAnnotatedString {
            append(content)
            highlightRanges.forEach { range ->
                addStyle(
                    style = SpanStyle(
                        fontWeight = FontWeight.SemiBold,
                        color = highlightTextColor,
                        background = highlightBgColor
                    ),
                    start = range.start,
                    end = range.end
                )
            }
            spans.forEach { span ->
                val isSelected = activeTooltip?.span?.start == span.start &&
                    activeTooltip?.span?.end == span.end
                if (isSelected) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = activeUnderlineColor,
                            background = activeBgColor
                        ),
                        start = span.start,
                        end = span.end
                    )
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        val textContent: @Composable () -> Unit = {
            Text(
                text = annotated,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                onTextLayout = { layoutResult = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val layout = layoutResult ?: return@drawBehind
                        spans.forEach { span ->
                            val isSelected = activeTooltip?.span?.start == span.start &&
                                activeTooltip?.span?.end == span.end
                            val color = if (isSelected) activeUnderlineColor else underlineColor
                            val startLine = layout.getLineForOffset(span.start)
                            val endLine = layout.getLineForOffset((span.end - 1).coerceAtLeast(span.start))
                            for (line in startLine..endLine) {
                                val lineStart = if (line == startLine) span.start else layout.getLineStart(line)
                                val lineEnd = if (line == endLine) span.end else layout.getLineEnd(line, true)
                                if (lineEnd <= lineStart) continue
                                val firstBox = layout.getBoundingBox(lineStart)
                                val lastBox = layout.getBoundingBox((lineEnd - 1).coerceAtLeast(lineStart))
                                val y = layout.getLineBottom(line) - strokeWidthPx * 1.4f
                                drawLine(
                                    color = color,
                                    start = Offset(firstBox.left, y),
                                    end = Offset(lastBox.right, y),
                                    strokeWidth = if (isSelected) strokeWidthPx * 1.35f else strokeWidthPx,
                                    cap = StrokeCap.Round,
                                    pathEffect = dashEffect
                                )
                            }
                        }
                    }
                    .pointerInput(spans) {
                        detectTapGestures { tapOffset ->
                            val layout = layoutResult ?: return@detectTapGestures
                            val charOffset = layout.getOffsetForPosition(tapOffset)
                            val hit = spans.firstOrNull { charOffset in it.start until it.end }
                            if (hit == null) {
                                activeTooltip = null
                            } else if (activeTooltip?.span == hit) {
                                activeTooltip = null
                            } else {
                                val box = layout.getBoundingBox(hit.start)
                                activeTooltip = ActiveTooltip(span = hit, anchorRect = box)
                            }
                        }
                    }
            )
        }

        if (onLookupSelectedText != null) {
            CompositionLocalProvider(LocalTextToolbar provides customToolbar) {
                SelectionContainer {
                    textContent()
                }
            }
        } else {
            textContent()
        }

        selectionMenu?.let { menu ->
            val offsetY = (menu.rect.top - with(density) { 52.dp.toPx() })
                .coerceAtLeast(0f)
                .roundToInt()
            val offsetX = (menu.rect.left - with(density) { 12.dp.toPx() })
                .coerceAtLeast(0f)
                .roundToInt()
            Popup(
                offset = IntOffset(offsetX, offsetY),
                onDismissRequest = { selectionMenu = null },
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val previousClip = clipboard.primaryClip
                                    menu.onCopy?.invoke()
                                    val selectedText = clipboard.primaryClip
                                        ?.getItemAt(0)
                                        ?.text
                                        ?.toString()
                                        ?.trim()
                                        .orEmpty()
                                    if (previousClip != null) {
                                        runCatching { clipboard.setPrimaryClip(previousClip) }
                                    } else {
                                        runCatching { clipboard.setPrimaryClip(ClipData.newPlainText("", "")) }
                                    }
                                    selectionMenu = null
                                    if (selectedText.isNotEmpty()) {
                                        onLookupSelectedText?.invoke(selectedText)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = "選択した語句を調べる",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "調べる",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    menu.onCopy?.invoke()
                                    selectionMenu = null
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "コピー",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        activeTooltip?.let { tooltip ->
            val wordInfo = tooltip.span.word
            val offsetY = (tooltip.anchorRect.bottom + verticalGapPx).roundToInt()
            val offsetX = (tooltip.anchorRect.left).roundToInt().coerceAtLeast(0)
            Popup(
                offset = IntOffset(offsetX, offsetY),
                onDismissRequest = { activeTooltip = null },
                properties = PopupProperties(focusable = true)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .widthIn(min = 200.dp, max = 310.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = wordInfo.word,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (wordInfo.reading.isNotBlank()) {
                                Text(
                                    text = "【${wordInfo.reading}】",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (wordInfo.hanViet.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = "Hán Việt: ${wordInfo.hanViet.uppercase()}",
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
                            text = wordInfo.meaning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun findNonOverlappingSpans(
    content: String,
    difficultWords: List<DifficultWord>
): List<MatchedWordSpan> {
    if (content.isEmpty() || difficultWords.isEmpty()) return emptyList()
    val sortedWords = difficultWords
        .filter { it.word.isNotBlank() && content.contains(it.word) }
        .sortedWith(
            compareByDescending<DifficultWord> { it.isUserAdded }
                .thenByDescending { it.word.length }
        )

    val taken = BooleanArray(content.length)
    val results = mutableListOf<MatchedWordSpan>()

    sortedWords.forEach { item ->
        var searchStart = 0
        while (searchStart < content.length) {
            val index = content.indexOf(item.word, searchStart)
            if (index < 0) break
            val end = index + item.word.length
            val overlaps = (index until end).any { taken[it] }
            if (!overlaps) {
                for (i in index until end) taken[i] = true
                results.add(MatchedWordSpan(index, end, item))
                break
            }
            searchStart = index + 1
        }
    }
    return results.sortedBy { it.start }
}

private fun findHighlightRanges(
    content: String,
    phrases: List<String>
): List<TextRange> {
    if (content.isEmpty() || phrases.isEmpty()) return emptyList()
    val taken = BooleanArray(content.length)
    val results = mutableListOf<TextRange>()
    phrases
        .filter { it.isNotBlank() }
        .sortedByDescending { it.length }
        .forEach { phrase ->
            var searchStart = 0
            while (searchStart < content.length) {
                val idx = content.indexOf(phrase, searchStart)
                if (idx < 0) break
                val end = idx + phrase.length
                val overlaps = (idx until end).any { taken[it] }
                if (!overlaps) {
                    for (i in idx until end) taken[i] = true
                    results.add(TextRange(idx, end))
                }
                searchStart = end
            }
        }
    return results.sortedBy { it.start }
}
