package com.example.n1readinglock.data.remote

import com.example.n1readinglock.model.KanjiFamiliarity
import com.example.n1readinglock.model.KanjiRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class KanjiApiClient {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun fetchJlptEnriched(level: Int): Result<List<KanjiRecord>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$BASE_URL/kanji/jlpt-$level-enriched"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    throw IOException("kanjiapi.dev error (${response.code}) for JLPT N$level")
                }
                val trimmed = body.trim()
                val results = mutableListOf<KanjiRecord>()
                if (trimmed.startsWith("[")) {
                    val array = JSONArray(trimmed)
                    for (i in 0 until array.length()) {
                        val obj = array.optJSONObject(i) ?: continue
                        parseKanjiObject(obj, fallbackJlpt = level)?.let(results::add)
                    }
                } else {
                    val mapObj = JSONObject(trimmed)
                    val keys = mapObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val obj = mapObj.optJSONObject(key) ?: continue
                        parseKanjiObject(obj, fallbackJlpt = level)?.let(results::add)
                    }
                }
                results
            }
        }
    }

    suspend fun fetchSingleKanji(kanji: String): Result<KanjiRecord> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(kanji.trim(), "UTF-8")
            val url = "$BASE_URL/kanji/$encoded"
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                val body = response.body.string()
                if (!response.isSuccessful) {
                    throw IOException("kanjiapi.dev で「$kanji」が見つかりませんでした (${response.code})")
                }
                val obj = JSONObject(body)
                parseKanjiObject(obj, fallbackJlpt = 0)
                    ?: throw IOException("漢字データの解析に失敗しました")
            }
        }
    }

    private fun parseKanjiObject(obj: JSONObject, fallbackJlpt: Int): KanjiRecord? {
        val ch = obj.optString("kanji").trim()
        if (ch.isEmpty()) return null
        val jlpt = if (obj.has("jlpt") && !obj.isNull("jlpt")) {
            obj.optInt("jlpt", fallbackJlpt)
        } else {
            fallbackJlpt
        }
        val freq = if (obj.has("freq_mainichi_shinbun") && !obj.isNull("freq_mainichi_shinbun")) {
            obj.optInt("freq_mainichi_shinbun", -1).takeIf { it > 0 }
        } else {
            null
        }
        val strokeCount = obj.optInt("stroke_count", 0)
        val onReadings = readStringArray(obj.optJSONArray("on_readings"))
        val kunReadings = readStringArray(obj.optJSONArray("kun_readings"))
        val meaningsEn = readStringArray(obj.optJSONArray("meanings")).joinToString(", ")

        return KanjiRecord(
            kanji = ch,
            jlptLevel = jlpt,
            familiarity = KanjiFamiliarity.defaultForJlpt(jlpt),
            freqRank = freq,
            strokeCount = strokeCount,
            onReadings = onReadings,
            kunReadings = kunReadings,
            meaningsEn = meaningsEn,
            meaningVi = "",
            hanViet = "",
            note = "",
            isCustom = false,
            aiEnriched = false,
            words = emptyList(),
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun readStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val value = array.optString(i).trim()
                if (value.isNotEmpty()) add(value)
            }
        }
    }

    companion object {
        private const val BASE_URL = "https://kanjiapi.dev/v1"
    }
}
