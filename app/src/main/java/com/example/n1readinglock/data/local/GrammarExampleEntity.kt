package com.example.n1readinglock.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "grammar_examples",
    foreignKeys = [
        ForeignKey(
            entity = GrammarEntity::class,
            parentColumns = ["pattern"],
            childColumns = ["pattern"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["pattern"]),
        Index(value = ["pattern", "orderIndex"], unique = true)
    ]
)
data class GrammarExampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val pattern: String,
    val orderIndex: Int,
    val sentenceJp: String,
    val meaningEn: String,
    val meaningVi: String = ""
)
