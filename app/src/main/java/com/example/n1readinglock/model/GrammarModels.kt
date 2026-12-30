package com.example.n1readinglock.model

enum class GrammarMastery(
    val storageValue: String,
    val labelJa: String,
    val shortLabelJa: String,
    val borderColorHex: Long,
    val quizWeight: Int
) {
    GREEN(
        storageValue = "GREEN",
        labelJa = "緑（定着）",
        shortLabelJa = "緑",
        borderColorHex = 0xFF2E9E5B,
        quizWeight = 1
    ),
    YELLOW(
        storageValue = "YELLOW",
        labelJa = "黄（やや不安）",
        shortLabelJa = "黄",
        borderColorHex = 0xFFE5A91A,
        quizWeight = 2
    ),
    RED(
        storageValue = "RED",
        labelJa = "赤（苦手・未定着）",
        shortLabelJa = "赤",
        borderColorHex = 0xFFE53935,
        quizWeight = 3
    );

    companion object {
        fun fromStorage(value: String): GrammarMastery =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: RED
    }
}

data class GrammarExample(
    val id: Long = 0L,
    val pattern: String,
    val orderIndex: Int,
    val sentenceJp: String,
    val meaningEn: String,
    val meaningVi: String = ""
) {
    val hasVietnamese: Boolean
        get() = meaningVi.isNotBlank()

    val displayMeaning: String
        get() = meaningVi.ifBlank { meaningEn }
}

data class GrammarRecord(
    val pattern: String,
    val jlptLevel: Int,
    val connection: String,
    val explanationJa: String,
    val meaningVi: String = "",
    val explanationVi: String = "",
    val mastery: GrammarMastery = GrammarMastery.RED,
    val isCustom: Boolean = false,
    val aiEnriched: Boolean = false,
    val examples: List<GrammarExample> = emptyList(),
    val updatedAt: Long = 0L
) {
    val jlptLabel: String
        get() = when (jlptLevel) {
            1 -> "N1"
            2 -> "N2"
            else -> "その他"
        }

    val hasMeaningVi: Boolean
        get() = meaningVi.isNotBlank()

    val hasExplanationVi: Boolean
        get() = explanationVi.isNotBlank()

    val hasAllExamplesVi: Boolean
        get() = examples.isNotEmpty() && examples.all { it.hasVietnamese }

    val displayExplanation: String
        get() = explanationVi.ifBlank { explanationJa }
}

data class GrammarEnrichBatchItem(
    val pattern: String,
    val meaningVi: String,
    val explanationVi: String
)

data class GrammarExampleTranslation(
    val orderIndex: Int,
    val meaningVi: String
)

data class GrammarDetailEnrichPayload(
    val pattern: String,
    val meaningVi: String,
    val explanationVi: String,
    val examples: List<GrammarExampleTranslation>
)

data class GrammarVerifyResult(
    val exists: Boolean,
    val reason: String = "",
    val preview: GrammarRecord? = null
)

data class GrammarQuizQuestion(
    val pattern: String,
    val jlptLevel: Int,
    val mastery: GrammarMastery,
    val exampleJp: String,
    val exampleMeaning: String,
    val exampleIsVietnamese: Boolean,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)
