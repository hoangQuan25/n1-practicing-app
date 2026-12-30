package com.example.n1readinglock.data.local

import androidx.room.Entity

@Entity(
    tableName = "daily_slot_logs",
    primaryKeys = ["dateString", "slot"]
)
data class DailySlotEntity(
    val dateString: String,
    val slot: String,
    val status: String,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_EMERGENCY_EXIT = "EMERGENCY_EXIT"
    }
}
