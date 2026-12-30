package com.example.n1readinglock.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "kanji_entries")
data class KanjiEntity(
    @PrimaryKey
    val kanji: String,
    val jlptLevel: Int,
    val familiarity: String,
    val freqRank: Int?,
    val strokeCount: Int,
    val onReadingsJson: String,
    val kunReadingsJson: String,
    val meaningsEn: String,
    val meaningVi: String = "",
    val hanViet: String = "",
    val note: String = "",
    val isCustom: Boolean = false,
    val aiEnriched: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
