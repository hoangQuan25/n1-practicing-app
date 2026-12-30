package com.example.n1readinglock.model

enum class StudySlotKind {
    READING,
    KANJI_QUIZ
}

enum class StudySlot(
    val timeLabel: String,
    val hour: Int,
    val minute: Int,
    val sessionType: String,
    val displayLabel: String,
    val kind: StudySlotKind
) {
    MORNING(
        timeLabel = "10:00",
        hour = 10,
        minute = 0,
        sessionType = "MORNING",
        displayLabel = "10:00（読解・午前）",
        kind = StudySlotKind.READING
    ),
    NOON(
        timeLabel = "12:00",
        hour = 12,
        minute = 0,
        sessionType = "NOON",
        displayLabel = "12:00（読解・昼）",
        kind = StudySlotKind.READING
    ),
    QUIZ(
        timeLabel = "15:00",
        hour = 15,
        minute = 0,
        sessionType = "QUIZ",
        displayLabel = "15:00（漢字クイズ）",
        kind = StudySlotKind.KANJI_QUIZ
    ),
    EVENING(
        timeLabel = "20:00",
        hour = 20,
        minute = 0,
        sessionType = "EVENING",
        displayLabel = "20:00（読解・夜）",
        kind = StudySlotKind.READING
    );

    companion object {
        fun fromTimeLabel(label: String): StudySlot =
            entries.firstOrNull { it.timeLabel == label } ?: MORNING

        fun fromSessionType(type: String): StudySlot =
            entries.firstOrNull { it.sessionType.equals(type, ignoreCase = true) } ?: MORNING
    }
}

enum class ArticleCategory(
    val wireName: String,
    val sectionTitle: String,
    val shortLabel: String
) {
    LITERATURE_PHILOSOPHY(
        wireName = "LITERATURE_PHILOSOPHY",
        sectionTitle = "第1問：文学・哲学",
        shortLabel = "文学・哲学"
    ),
    NEWS(
        wireName = "NEWS",
        sectionTitle = "第2問：ニュース・報道",
        shortLabel = "ニュース・報道"
    );

    companion object {
        fun fromWireName(value: String): ArticleCategory =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) }
                ?: LITERATURE_PHILOSOPHY
    }
}

data class DifficultWord(
    val word: String,
    val reading: String,
    val meaning: String,
    val hanViet: String = "",
    val isUserAdded: Boolean = false
)

data class VocabLookupResult(
    val displayWord: String,
    val reading: String,
    val hanViet: String,
    val meaning: String,
    val matchedSurface: String = "",
    val matchedReading: String = ""
) {
    val isMatchedInContent: Boolean
        get() = matchedSurface.isNotBlank()

    fun toArticleWord(): DifficultWord = DifficultWord(
        word = matchedSurface.ifBlank { displayWord },
        reading = if (matchedSurface.isNotBlank()) matchedReading.ifBlank { reading } else reading,
        meaning = meaning,
        hanViet = hanViet,
        isUserAdded = true
    )
}

data class QuizQuestion(
    val questionText: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class ReadingArticle(
    val id: Long = 0L,
    val sessionId: Long = 0L,
    val category: ArticleCategory,
    val title: String,
    val content: String,
    val difficultWords: List<DifficultWord>,
    val questions: List<QuizQuestion>,
    val translationVi: String = ""
)

data class StudySessionRecord(
    val id: Long,
    val dateString: String,
    val slot: StudySlot,
    val dayNumber: Int,
    val isCompleted: Boolean,
    val createdAt: Long,
    val articles: List<ReadingArticle>
)

data class GeneratedSessionPayload(
    val sessionType: String,
    val articles: List<ReadingArticle>
)
