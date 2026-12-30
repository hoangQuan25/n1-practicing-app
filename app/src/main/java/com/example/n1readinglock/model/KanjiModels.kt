package com.example.n1readinglock.model

enum class KanjiFamiliarity(
    val storageValue: String,
    val labelJa: String,
    val shortLabelJa: String,
    val bgColorHex: Long,
    val borderColorHex: Long? = null
) {
    GREEN(
        storageValue = "GREEN",
        labelJa = "緑（定着）",
        shortLabelJa = "緑",
        bgColorHex = 0xFF1B5E3A
    ),
    ORANGE(
        storageValue = "ORANGE",
        labelJa = "橙（やや不安）",
        shortLabelJa = "橙",
        bgColorHex = 0xFFBF6516
    ),
    RED(
        storageValue = "RED",
        labelJa = "赤（苦手）",
        shortLabelJa = "赤",
        bgColorHex = 0xFFA63228
    ),
    BLACK_RED(
        storageValue = "BLACK_RED",
        labelJa = "赤枠（見覚えあり）",
        shortLabelJa = "赤枠",
        bgColorHex = 0xFF171B22,
        borderColorHex = 0xFFE53935
    ),
    BLACK(
        storageValue = "BLACK",
        labelJa = "黒（未習得）",
        shortLabelJa = "黒",
        bgColorHex = 0xFF171B22
    );

    companion object {
        fun fromStorage(value: String): KanjiFamiliarity =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: BLACK

        fun defaultForJlpt(jlptLevel: Int): KanjiFamiliarity =
            if (jlptLevel == 2) GREEN else BLACK
    }
}

data class KanjiWord(
    val id: Long = 0L,
    val kanji: String,
    val word: String,
    val reading: String,
    val meaning: String,
    val isCustom: Boolean = false
)

data class KanjiRecord(
    val kanji: String,
    val jlptLevel: Int,
    val familiarity: KanjiFamiliarity,
    val freqRank: Int?,
    val strokeCount: Int,
    val onReadings: List<String>,
    val kunReadings: List<String>,
    val meaningsEn: String,
    val meaningVi: String,
    val hanViet: String,
    val note: String,
    val isCustom: Boolean,
    val aiEnriched: Boolean,
    val words: List<KanjiWord> = emptyList(),
    val updatedAt: Long = 0L
) {
    val displayMeaning: String
        get() = meaningVi.ifBlank { meaningsEn }

    val jlptLabel: String
        get() = when (jlptLevel) {
            1 -> "N1"
            2 -> "N2"
            else -> "その他"
        }
}

data class KanjiEnrichPayload(
    val kanji: String,
    val hanViet: String,
    val meaningVi: String,
    val words: List<KanjiWord>,
    val onReadings: List<String> = emptyList(),
    val kunReadings: List<String> = emptyList(),
    val strokeCount: Int = 0,
    val meaningsEn: String = ""
)

enum class KanjiQuizTarget(val labelJa: String) {
    KANJI("漢字"),
    WORD("単語")
}

enum class KanjiQuizQuestionMode(
    val labelJa: String,
    val target: KanjiQuizTarget?
) {
    RANDOM("ランダム", null),
    ON_READING("音読み", KanjiQuizTarget.KANJI),
    KUN_READING("訓読み", KanjiQuizTarget.KANJI),
    KANJI_MEANING("漢字の意味", KanjiQuizTarget.KANJI),
    HAN_VIET("漢越音", KanjiQuizTarget.KANJI),
    WORD_READING("単語の読み", KanjiQuizTarget.WORD),
    WORD_MEANING("単語の意味", KanjiQuizTarget.WORD)
}

enum class QuizTimerOption(val seconds: Int?, val labelJa: String) {
    NONE(null, "制限なし"),
    FIVE(5, "5秒"),
    TEN(10, "10秒")
}

enum class QuizQuestionKind(val badgeJa: String) {
    ON_KANJI_TO_READING("音読み"),
    ON_READING_TO_KANJI("音読み→漢字"),
    KUN_KANJI_TO_READING("訓読み"),
    KUN_READING_TO_KANJI("訓読み→漢字"),
    KANJI_TO_MEANING("漢字の意味"),
    MEANING_TO_KANJI("意味→漢字"),
    HAN_VIET_KANJI_TO_HV("漢越音"),
    HAN_VIET_HV_TO_KANJI("漢越音→漢字"),
    WORD_TO_READING("単語の読み"),
    WORD_TO_MEANING("単語の意味")
}

data class KanjiQuizQuestion(
    val kind: QuizQuestionKind,
    val promptMain: String,
    val promptSub: String,
    val options: List<String>,
    val correctIndex: Int,
    val sourceKanji: String,
    val explanation: String
)
