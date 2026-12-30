package com.example.n1readinglock.data

import com.example.n1readinglock.model.GrammarMastery
import com.example.n1readinglock.model.GrammarQuizQuestion
import com.example.n1readinglock.model.GrammarRecord
import kotlin.random.Random

data class GrammarQuizGenerationResult(
    val questions: List<GrammarQuizQuestion>,
    val errorMessage: String? = null
)

object GrammarQuizGenerator {

    fun weightForMastery(mastery: GrammarMastery): Int = mastery.quizWeight

    fun generate(
        sourceGrammar: List<GrammarRecord>,
        allGrammarPool: List<GrammarRecord>,
        maxQuestions: Int = 10
    ): GrammarQuizGenerationResult {
        val eligibleSource = sourceGrammar.filter {
            it.meaningVi.isNotBlank() && it.examples.isNotEmpty()
        }
        val eligiblePool = allGrammarPool.ifEmpty { sourceGrammar }.filter {
            it.meaningVi.isNotBlank()
        }

        if (eligibleSource.isEmpty()) {
            return GrammarQuizGenerationResult(
                questions = emptyList(),
                errorMessage = "対象範囲にベトナム語の意味がある文法がありません。「AI一括翻訳」を実行するか、詳細画面から翻訳してください。"
            )
        }
        if (eligiblePool.size < 4) {
            return GrammarQuizGenerationResult(
                questions = emptyList(),
                errorMessage = "4択クイズを作成するには、ベトナム語の意味が翻訳済みの文法が最低4件必要です。"
            )
        }

        val targetCount = maxQuestions.coerceAtLeast(1)
        val picked = pickWeightedWithoutReplacement(eligibleSource, targetCount)
        val questions = mutableListOf<GrammarQuizQuestion>()

        for (target in picked) {
            val example = target.examples.random()
            val correctMeaning = target.meaningVi.trim()
            val usedMeanings = mutableSetOf(normalize(correctMeaning))

            val sameLevelCandidates = eligiblePool.filter {
                it.pattern != target.pattern && it.jlptLevel == target.jlptLevel
            }.shuffled()
            val otherCandidates = eligiblePool.filter {
                it.pattern != target.pattern && it.jlptLevel != target.jlptLevel
            }.shuffled()

            val distractors = mutableListOf<String>()
            for (candidate in sameLevelCandidates + otherCandidates) {
                if (distractors.size >= 3) break
                val candMeaning = candidate.meaningVi.trim()
                val norm = normalize(candMeaning)
                if (norm.isEmpty() || !usedMeanings.add(norm)) continue
                distractors.add(candMeaning)
            }
            if (distractors.size < 3) continue

            val options = (distractors + correctMeaning).shuffled()
            val correctIndex = options.indexOf(correctMeaning)

            val explanation = buildString {
                append("正解：$correctMeaning")
                if (target.connection.isNotBlank()) {
                    append("\n接続：${target.connection.replace("\n", " / ")}")
                }
                if (target.displayExplanation.isNotBlank()) {
                    append("\n解説：${target.displayExplanation}")
                }
            }

            questions.add(
                GrammarQuizQuestion(
                    pattern = target.pattern,
                    jlptLevel = target.jlptLevel,
                    mastery = target.mastery,
                    exampleJp = example.sentenceJp,
                    exampleMeaning = example.displayMeaning,
                    exampleIsVietnamese = example.hasVietnamese,
                    options = options,
                    correctIndex = correctIndex,
                    explanation = explanation
                )
            )
        }

        return if (questions.isEmpty()) {
            GrammarQuizGenerationResult(
                questions = emptyList(),
                errorMessage = "重複しない4択問題を作成できませんでした。さらに文法を翻訳してください。"
            )
        } else {
            GrammarQuizGenerationResult(questions = questions)
        }
    }

    /**
     * Picks up to [count] unique grammar items using mastery weights (GREEN=1, YELLOW=2, RED=3).
     * Once a bucket is emptied, remaining draws redistribute across non-empty buckets without duplicates.
     */
    private fun pickWeightedWithoutReplacement(
        source: List<GrammarRecord>,
        count: Int
    ): List<GrammarRecord> {
        val buckets: MutableMap<GrammarMastery, MutableList<GrammarRecord>> =
            source.groupBy { it.mastery }
                .mapValues { (_, list) -> list.shuffled().toMutableList() }
                .toMutableMap()

        val result = mutableListOf<GrammarRecord>()
        while (result.size < count) {
            val nonEmpty = buckets.entries.filter { it.value.isNotEmpty() }
            if (nonEmpty.isEmpty()) break

            val totalWeight = nonEmpty.sumOf { weightForMastery(it.key) }
            var roll = Random.nextInt(totalWeight)
            var chosenBucket = nonEmpty.last().value
            for ((mastery, list) in nonEmpty) {
                roll -= weightForMastery(mastery)
                if (roll < 0) {
                    chosenBucket = list
                    break
                }
            }
            result.add(chosenBucket.removeAt(chosenBucket.lastIndex))
        }
        return result
    }

    private fun normalize(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")
}
