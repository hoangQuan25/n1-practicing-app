package com.example.n1readinglock.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val BOLD_TAG_REGEX = Regex("<b>(.*?)</b>")

fun buildHighlightedGrammarText(
    raw: String,
    highlightColor: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in BOLD_TAG_REGEX.findAll(raw)) {
        if (match.range.first > cursor) {
            append(raw.substring(cursor, match.range.first))
        }
        withStyle(
            SpanStyle(
                color = highlightColor,
                fontWeight = FontWeight.Bold
            )
        ) {
            append(match.groupValues[1])
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }
}
