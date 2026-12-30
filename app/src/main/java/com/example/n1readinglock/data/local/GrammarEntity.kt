package com.example.n1readinglock.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "grammar_entries")
data class GrammarEntity(
    @PrimaryKey
    val pattern: String,
    val jlptLevel: Int,
    val connection: String,
    val explanationJa: String,
    val meaningVi: String = "",
    val explanationVi: String = "",
    val mastery: String = "RED",
    val isCustom: Boolean = false,
    val aiEnriched: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
