package com.example.n1readinglock.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "kanji_words",
    foreignKeys = [
        ForeignKey(
            entity = KanjiEntity::class,
            parentColumns = ["kanji"],
            childColumns = ["kanji"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["kanji"])]
)
data class KanjiWordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val kanji: String,
    val word: String,
    val reading: String,
    val meaning: String,
    val isCustom: Boolean = false
)
