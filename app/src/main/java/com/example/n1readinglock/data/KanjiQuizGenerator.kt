package com.example.n1readinglock.data

import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiQuizQuestion
import com.example.n1readinglock.model.KanjiQuizQuestionMode
import com.example.n1readinglock.model.KanjiRecord
import com.example.n1readinglock.model.KanjiWord
import com.example.n1readinglock.model.QuizQuestionKind
import kotlin.random.Random

data class QuizGenerationResult(
    val questions: List<KanjiQuizQuestion>,
    val errorMessage: String? = null
)

object KanjiQuizGenerator {

    fun generate(
        sourceKanji: List<KanjiRecord>,
        allKanjiPool: List<KanjiRecord>,
        mode: KanjiQuizQuestionMode,
        maxQuestions: Int = 10
    ): QuizGenerationResult {
        if (sourceKanji.isEmpty()) {
            return QuizGenerationResult(
                questions = emptyList(),
                errorMessage = "条件に合う漢字がありません"
            )
        }

        val effectivePool = allKanjiPool.ifEmpty { sourceKanji }
        val allWordsPool = effectivePool.flatMap { it.words }
        val sourceWords = sourceKanji.flatMap { it.words }

        if ((mode == KanjiQuizQuestionMode.WORD_READING || mode == KanjiQuizQuestionMode.WORD_MEANING) &&
            sourceWords.isEmpty()
        ) {
            return QuizGenerationResult(
                questions = emptyList(),
                errorMessage = "対象範囲に単語データがありません。「AI一括補完」を実行するか、単語を手動追加してください。"
            )
        }

        val hasHanVietSource = sourceKanji.any { isValidForHanViet(it) }
        if (mode == KanjiQuizQuestionMode.HAN_VIET && !hasHanVietSource) {
            return QuizGenerationResult(
                questions = emptyList(),
                errorMessage = "対象範囲に漢越音データがありません（国字は除外されます）。「AI一括補完」を実行してください。"
            )
        }

        val candidateKinds = when (mode) {
            KanjiQuizQuestionMode.ON_READING -> listOf(
                QuizQuestionKind.ON_KANJI_TO_READING,
                QuizQuestionKind.ON_READING_TO_KANJI
            )
            KanjiQuizQuestionMode.KUN_READING -> listOf(
                QuizQuestionKind.KUN_KANJI_TO_READING,
                QuizQuestionKind.KUN_READING_TO_KANJI
            )
            KanjiQuizQuestionMode.KANJI_MEANING -> listOf(
                QuizQuestionKind.KANJI_TO_MEANING,
                QuizQuestionKind.MEANING_TO_KANJI
            )
            KanjiQuizQuestionMode.HAN_VIET -> listOf(
                QuizQuestionKind.HAN_VIET_KANJI_TO_HV,
                QuizQuestionKind.HAN_VIET_HV_TO_KANJI
            )
            KanjiQuizQuestionMode.WORD_READING -> listOf(QuizQuestionKind.WORD_TO_READING)
            KanjiQuizQuestionMode.WORD_MEANING -> listOf(QuizQuestionKind.WORD_TO_MEANING)
            KanjiQuizQuestionMode.RANDOM -> buildList {
                add(QuizQuestionKind.ON_KANJI_TO_READING)
                add(QuizQuestionKind.ON_READING_TO_KANJI)
                add(QuizQuestionKind.KUN_KANJI_TO_READING)
                add(QuizQuestionKind.KUN_READING_TO_KANJI)
                add(QuizQuestionKind.KANJI_TO_MEANING)
                add(QuizQuestionKind.MEANING_TO_KANJI)
                if (hasHanVietSource && effectivePool.count { isValidForHanViet(it) } >= 4) {
                    add(QuizQuestionKind.HAN_VIET_KANJI_TO_HV)
                    add(QuizQuestionKind.HAN_VIET_HV_TO_KANJI)
                }
                if (sourceWords.isNotEmpty() && allWordsPool.size >= 4) {
                    add(QuizQuestionKind.WORD_TO_READING)
                    add(QuizQuestionKind.WORD_TO_MEANING)
                }
            }
        }

        val kanjiByColor = sourceKanji.groupBy { it.familiarity }
        val hanVietByColor = sourceKanji
            .filter { isValidForHanViet(it) }
            .groupBy { it.familiarity }
        val familiarityByChar = sourceKanji.associate { it.kanji to it.familiarity }
        val wordsByColor = sourceWords.groupBy { w ->
            familiarityByChar[w.kanji] ?: KanjiFamiliarity.BLACK
        }

        val questions = mutableListOf<KanjiQuizQuestion>()
        val usedKeys = mutableSetOf<String>()

        var attempts = 0
        val maxAttempts = maxQuestions * 16

        while (questions.size < maxQuestions && attempts < maxAttempts) {
            attempts++
            val kind = candidateKinds.random()
            val q = when (kind) {
                QuizQuestionKind.ON_KANJI_TO_READING ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildKanjiToReading(it, effectivePool, isOn = true)
                    }
                QuizQuestionKind.ON_READING_TO_KANJI ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildReadingToKanji(it, effectivePool, isOn = true)
                    }
                QuizQuestionKind.KUN_KANJI_TO_READING ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildKanjiToReading(it, effectivePool, isOn = false)
                    }
                QuizQuestionKind.KUN_READING_TO_KANJI ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildReadingToKanji(it, effectivePool, isOn = false)
                    }
                QuizQuestionKind.KANJI_TO_MEANING ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildKanjiToMeaning(it, effectivePool)
                    }
                QuizQuestionKind.MEANING_TO_KANJI ->
                    pickWeightedFromBuckets(kanjiByColor)?.let {
                        buildMeaningToKanji(it, effectivePool)
                    }
                QuizQuestionKind.HAN_VIET_KANJI_TO_HV ->
                    pickWeightedFromBuckets(hanVietByColor)?.let {
                        buildKanjiToHanViet(it, effectivePool)
                    }
                QuizQuestionKind.HAN_VIET_HV_TO_KANJI ->
                    pickWeightedFromBuckets(hanVietByColor)?.let {
                        buildHanVietToKanji(it, effectivePool)
                    }
                QuizQuestionKind.WORD_TO_READING ->
                    pickWeightedFromBuckets(wordsByColor)?.let {
                        buildWordToReading(it, allWordsPool)
                    }
                QuizQuestionKind.WORD_TO_MEANING ->
                    pickWeightedFromBuckets(wordsByColor)?.let {
                        buildWordToMeaning(it, allWordsPool)
                    }
            } ?: continue

            val dedupKey = "${q.kind.name}|${q.promptMain}|${q.sourceKanji}"
            if (usedKeys.add(dedupKey)) {
                questions.add(q)
            }
        }

        return if (questions.isEmpty()) {
            QuizGenerationResult(
                questions = emptyList(),
                errorMessage = "重複しない4択問題を作成できる十分なデータがありません。条件を広げるかデータを補完してください。"
            )
        } else {
            QuizGenerationResult(questions = questions)
        }
    }

    fun weightForFamiliarity(familiarity: KanjiFamiliarity): Int = when (familiarity) {
        KanjiFamiliarity.GREEN -> 1
        KanjiFamiliarity.ORANGE -> 2
        KanjiFamiliarity.RED -> 4
        KanjiFamiliarity.BLACK_RED -> 5
        KanjiFamiliarity.BLACK -> 6
    }

    private fun <T> pickWeightedFromBuckets(
        buckets: Map<KanjiFamiliarity, List<T>>
    ): T? {
        val nonEmpty = buckets.entries.filter { it.value.isNotEmpty() }
        if (nonEmpty.isEmpty()) return null
        val totalWeight = nonEmpty.sumOf { weightForFamiliarity(it.key) }
        var roll = Random.nextInt(totalWeight)
        for ((color, list) in nonEmpty) {
            roll -= weightForFamiliarity(color)
            if (roll < 0) {
                return list.random()
            }
        }
        return nonEmpty.last().value.random()
    }

    private fun buildKanjiToReading(
        target: KanjiRecord,
        pool: List<KanjiRecord>,
        isOn: Boolean
    ): KanjiQuizQuestion? {
        val targetReadings = if (isOn) target.onReadings else target.kunReadings
        if (targetReadings.isEmpty()) return null
        val correctDisplay = targetReadings.random().trim()
        val correctNorm = normalizeKana(correctDisplay)
        if (correctNorm.isEmpty()) return null

        val forbiddenNorms = allNormalizedReadings(target)
        val distractorDisplays = mutableListOf<String>()
        val usedNorms = mutableSetOf(correctNorm)

        pool.shuffled().forEach { candidate ->
            if (distractorDisplays.size >= 3) return@forEach
            if (candidate.kanji == target.kanji) return@forEach
            val candReadings = if (isOn) candidate.onReadings else candidate.kunReadings
            val pick = candReadings.shuffled().firstOrNull { r ->
                val n = normalizeKana(r)
                n.isNotEmpty() && n !in forbiddenNorms && n !in usedNorms
            } ?: return@forEach
            usedNorms.add(normalizeKana(pick))
            distractorDisplays.add(pick.trim())
        }
        if (distractorDisplays.size < 3) return null

        val (options, correctIndex) = shuffleOptions(correctDisplay, distractorDisplays)
        val kindLabel = if (isOn) "音読み" else "訓読み"
        val explanation = buildKanjiExplanation(target, "正解（$kindLabel）：$correctDisplay")
        return KanjiQuizQuestion(
            kind = if (isOn) QuizQuestionKind.ON_KANJI_TO_READING else QuizQuestionKind.KUN_KANJI_TO_READING,
            promptMain = target.kanji,
            promptSub = "この漢字の${kindLabel}として正しいものはどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = explanation
        )
    }

    private fun buildReadingToKanji(
        target: KanjiRecord,
        pool: List<KanjiRecord>,
        isOn: Boolean
    ): KanjiQuizQuestion? {
        val targetReadings = if (isOn) target.onReadings else target.kunReadings
        if (targetReadings.isEmpty()) return null
        val promptReading = targetReadings.random().trim()
        val promptNorm = normalizeKana(promptReading)
        if (promptNorm.isEmpty()) return null

        val distractorKanji = mutableListOf<String>()
        val usedKanji = mutableSetOf(target.kanji)

        // Strict uniqueness: distractor kanji must NOT contain promptNorm in ANY of its readings.
        pool.shuffled().forEach { candidate ->
            if (distractorKanji.size >= 3) return@forEach
            if (candidate.kanji in usedKanji) return@forEach
            val candNorms = allNormalizedReadings(candidate)
            if (promptNorm in candNorms) return@forEach
            usedKanji.add(candidate.kanji)
            distractorKanji.add(candidate.kanji)
        }
        if (distractorKanji.size < 3) return null

        val (options, correctIndex) = shuffleOptions(target.kanji, distractorKanji)
        val kindLabel = if (isOn) "音読み" else "訓読み"
        val explanation = buildKanjiExplanation(target, "正解：${target.kanji}（$kindLabel：$promptReading）")
        return KanjiQuizQuestion(
            kind = if (isOn) QuizQuestionKind.ON_READING_TO_KANJI else QuizQuestionKind.KUN_READING_TO_KANJI,
            promptMain = promptReading,
            promptSub = "${kindLabel}が「$promptReading」の漢字はどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = explanation
        )
    }

    private fun buildKanjiToMeaning(
        target: KanjiRecord,
        pool: List<KanjiRecord>
    ): KanjiQuizQuestion? {
        val correctMeaning = target.displayMeaning.trim()
        if (correctMeaning.isEmpty()) return null
        val targetTokens = meaningTokens(correctMeaning)

        val distractors = mutableListOf<String>()
        val usedNorms = mutableSetOf(normalizeText(correctMeaning))

        pool.shuffled().forEach { candidate ->
            if (distractors.size >= 3) return@forEach
            if (candidate.kanji == target.kanji) return@forEach
            val candMeaning = candidate.displayMeaning.trim()
            if (candMeaning.isEmpty()) return@forEach
            val candNorm = normalizeText(candMeaning)
            if (candNorm in usedNorms) return@forEach
            if (meaningTokens(candMeaning).any { it in targetTokens }) return@forEach
            usedNorms.add(candNorm)
            distractors.add(candMeaning)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(correctMeaning, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.KANJI_TO_MEANING,
            promptMain = target.kanji,
            promptSub = "この漢字の意味として最も近いものはどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = buildKanjiExplanation(target, "正解：$correctMeaning")
        )
    }

    private fun buildMeaningToKanji(
        target: KanjiRecord,
        pool: List<KanjiRecord>
    ): KanjiQuizQuestion? {
        val promptMeaning = target.displayMeaning.trim()
        if (promptMeaning.isEmpty()) return null
        val targetTokens = meaningTokens(promptMeaning)

        val distractors = mutableListOf<String>()
        val usedKanji = mutableSetOf(target.kanji)

        pool.shuffled().forEach { candidate ->
            if (distractors.size >= 3) return@forEach
            if (candidate.kanji in usedKanji) return@forEach
            val candMeaning = candidate.displayMeaning.trim()
            if (candMeaning.isNotEmpty() && meaningTokens(candMeaning).any { it in targetTokens }) {
                return@forEach
            }
            usedKanji.add(candidate.kanji)
            distractors.add(candidate.kanji)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(target.kanji, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.MEANING_TO_KANJI,
            promptMain = promptMeaning,
            promptSub = "この意味にあたる漢字はどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = buildKanjiExplanation(target, "正解：${target.kanji}")
        )
    }

    private fun buildWordToReading(
        target: KanjiWord,
        allWords: List<KanjiWord>
    ): KanjiQuizQuestion? {
        val reading = target.reading.trim()
        if (target.word.isBlank() || reading.isEmpty()) return null
        val targetNorm = normalizeKana(reading)

        val distractors = mutableListOf<String>()
        val usedNorms = mutableSetOf(targetNorm)

        allWords.shuffled().forEach { cand ->
            if (distractors.size >= 3) return@forEach
            if (cand.word == target.word) return@forEach
            val r = cand.reading.trim()
            val n = normalizeKana(r)
            if (n.isEmpty() || n in usedNorms) return@forEach
            usedNorms.add(n)
            distractors.add(r)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(reading, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.WORD_TO_READING,
            promptMain = target.word,
            promptSub = "この単語の読み方として正しいものはどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = "${target.word}【$reading】：${target.meaning}"
        )
    }

    private fun buildWordToMeaning(
        target: KanjiWord,
        allWords: List<KanjiWord>
    ): KanjiQuizQuestion? {
        val meaning = target.meaning.trim()
        if (target.word.isBlank() || meaning.isEmpty()) return null
        val targetTokens = meaningTokens(meaning)

        val distractors = mutableListOf<String>()
        val usedNorms = mutableSetOf(normalizeText(meaning))

        allWords.shuffled().forEach { cand ->
            if (distractors.size >= 3) return@forEach
            if (cand.word == target.word) return@forEach
            val m = cand.meaning.trim()
            if (m.isEmpty()) return@forEach
            val n = normalizeText(m)
            if (n in usedNorms) return@forEach
            if (meaningTokens(m).any { it in targetTokens }) return@forEach
            usedNorms.add(n)
            distractors.add(m)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(meaning, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.WORD_TO_MEANING,
            promptMain = target.word,
            promptSub = "この単語の意味として正しいものはどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = "${target.word}【${target.reading}】：$meaning"
        )
    }

    private fun isValidForHanViet(record: KanjiRecord): Boolean {
        if (record.hanViet.isBlank()) return false
        if (record.onReadings.isEmpty()) return false
        if (record.meaningsEn.contains("(kokuji)", ignoreCase = true)) return false
        return hanVietTokens(record.hanViet).isNotEmpty()
    }

    private fun hanVietTokens(raw: String): Set<String> =
        raw.uppercase()
            .split('/', ',', ';', '；', '、')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private fun buildKanjiToHanViet(
        target: KanjiRecord,
        pool: List<KanjiRecord>
    ): KanjiQuizQuestion? {
        if (!isValidForHanViet(target)) return null
        val correctHv = target.hanViet.trim().uppercase()
        val forbiddenTokens = hanVietTokens(correctHv)

        val distractors = mutableListOf<String>()
        val usedTokens = forbiddenTokens.toMutableSet()

        pool.shuffled().forEach { candidate ->
            if (distractors.size >= 3) return@forEach
            if (candidate.kanji == target.kanji || !isValidForHanViet(candidate)) return@forEach
            val candHv = candidate.hanViet.trim().uppercase()
            val candTokens = hanVietTokens(candHv)
            if (candTokens.isEmpty() || candTokens.any { it in usedTokens }) return@forEach
            usedTokens.addAll(candTokens)
            distractors.add(candHv)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(correctHv, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.HAN_VIET_KANJI_TO_HV,
            promptMain = target.kanji,
            promptSub = "この漢字の漢越音はどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = buildKanjiExplanation(target, "正解（漢越音）：$correctHv")
        )
    }

    private fun buildHanVietToKanji(
        target: KanjiRecord,
        pool: List<KanjiRecord>
    ): KanjiQuizQuestion? {
        if (!isValidForHanViet(target)) return null
        val promptHv = target.hanViet.trim().uppercase()
        val targetTokens = hanVietTokens(promptHv)

        val distractors = mutableListOf<String>()
        val usedKanji = mutableSetOf(target.kanji)

        pool.shuffled().forEach { candidate ->
            if (distractors.size >= 3) return@forEach
            if (candidate.kanji in usedKanji) return@forEach
            val candHv = candidate.hanViet.trim().uppercase()
            if (candHv.isNotEmpty() && hanVietTokens(candHv).any { it in targetTokens }) {
                return@forEach
            }
            usedKanji.add(candidate.kanji)
            distractors.add(candidate.kanji)
        }
        if (distractors.size < 3) return null

        val (options, correctIndex) = shuffleOptions(target.kanji, distractors)
        return KanjiQuizQuestion(
            kind = QuizQuestionKind.HAN_VIET_HV_TO_KANJI,
            promptMain = promptHv,
            promptSub = "漢越音が「$promptHv」の漢字はどれですか？",
            options = options,
            correctIndex = correctIndex,
            sourceKanji = target.kanji,
            explanation = buildKanjiExplanation(target, "正解：${target.kanji}（$promptHv）")
        )
    }

    private fun shuffleOptions(
        correct: String,
        distractors: List<String>
    ): Pair<List<String>, Int> {
        val combined = (distractors + correct).shuffled()
        return combined to combined.indexOf(correct)
    }

    private fun buildKanjiExplanation(record: KanjiRecord, header: String): String = buildString {
        append(header)
        if (record.hanViet.isNotBlank()) {
            append("\n漢越音：${record.hanViet}")
        }
        if (record.onReadings.isNotEmpty()) {
            append("\n音：${record.onReadings.joinToString("、")}")
        }
        if (record.kunReadings.isNotEmpty()) {
            append("\n訓：${record.kunReadings.joinToString("、")}")
        }
        if (record.displayMeaning.isNotBlank()) {
            append("\n意味：${record.displayMeaning}")
        }
    }

    private fun allNormalizedReadings(record: KanjiRecord): Set<String> =
        (record.onReadings + record.kunReadings)
            .map(::normalizeKana)
            .filter { it.isNotEmpty() }
            .toSet()

    fun normalizeKana(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw.trim()) {
            when {
                ch == '.' || ch == '-' -> Unit
                ch.isWhitespace() -> Unit
                ch in '\u30A1'..'\u30F6' -> sb.append((ch.code - 0x60).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun normalizeText(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun meaningTokens(raw: String): Set<String> =
        raw.lowercase()
            .split(',', ';', '/', '；', '、')
            .map { it.trim() }
            .filter { it.length >= 2 }
            .toSet()
}
