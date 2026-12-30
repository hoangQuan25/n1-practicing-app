package com.example.n1readinglock.scheduler

import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.model.StudySlotKind
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class NextStudyOccurrence(
    val triggerAtMillis: Long,
    val dateString: String,
    val slot: StudySlot
)

object ScheduleCalculator {

    private val dateFormatter
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun formatDate(timeMillis: Long): String = dateFormatter.format(Date(timeMillis))

    fun formatDisplayDate(dateString: String): String = dateString.replace("-", "/")

    /**
     * Weekly schedule:
     * - Mon / Tue / Wed / Fri: 10:00 Reading, 15:00 Kanji Quiz, 20:00 Reading
     * - Sat / Sun: 12:00 Reading, 15:00 Kanji Quiz, 20:00 Reading
     * - Thu: 12:00 Reading, 20:00 Reading (no Quiz)
     */
    fun slotsForDay(dayOfWeek: Int): List<StudySlot> = when (dayOfWeek) {
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.FRIDAY -> listOf(StudySlot.MORNING, StudySlot.QUIZ, StudySlot.EVENING)

        Calendar.SATURDAY,
        Calendar.SUNDAY -> listOf(StudySlot.NOON, StudySlot.QUIZ, StudySlot.EVENING)

        Calendar.THURSDAY -> listOf(StudySlot.NOON, StudySlot.EVENING)

        else -> listOf(StudySlot.MORNING, StudySlot.EVENING)
    }

    fun computeNextOccurrence(nowMillis: Long = System.currentTimeMillis()): NextStudyOccurrence =
        findNext(nowMillis = nowMillis, filterKind = null)

    fun computeNextReadingOccurrence(nowMillis: Long = System.currentTimeMillis()): NextStudyOccurrence =
        findNext(nowMillis = nowMillis, filterKind = StudySlotKind.READING)

    private fun findNext(
        nowMillis: Long,
        filterKind: StudySlotKind?
    ): NextStudyOccurrence {
        for (dayOffset in 0..7) {
            val dayCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val slots = slotsForDay(dayCal.get(Calendar.DAY_OF_WEEK))
                .filter { filterKind == null || it.kind == filterKind }

            for (slot in slots) {
                val candidate = Calendar.getInstance().apply {
                    timeInMillis = dayCal.timeInMillis
                    set(Calendar.HOUR_OF_DAY, slot.hour)
                    set(Calendar.MINUTE, slot.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (candidate.timeInMillis > nowMillis + 1_000L) {
                    return NextStudyOccurrence(
                        triggerAtMillis = candidate.timeInMillis,
                        dateString = formatDate(candidate.timeInMillis),
                        slot = slot
                    )
                }
            }
        }
        val fallback = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, StudySlot.MORNING.hour)
            set(Calendar.MINUTE, StudySlot.MORNING.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return NextStudyOccurrence(
            triggerAtMillis = fallback.timeInMillis,
            dateString = formatDate(fallback.timeInMillis),
            slot = StudySlot.MORNING
        )
    }

    fun inferCurrentSlot(nowMillis: Long = System.currentTimeMillis()): StudySlot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val firstReading = slotsForDay(cal.get(Calendar.DAY_OF_WEEK))
            .firstOrNull { it.kind == StudySlotKind.READING } ?: StudySlot.MORNING
        return if (hour in firstReading.hour..19) firstReading else StudySlot.EVENING
    }

    /**
     * Infers the closest scheduled slot (including 15:00 QUIZ) around [nowMillis].
     * Used only as a defensive fallback if an alarm Intent ever lacks EXTRA_SLOT_LABEL.
     */
    fun inferAlarmSlot(nowMillis: Long = System.currentTimeMillis()): StudySlot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todaySlots = slotsForDay(cal.get(Calendar.DAY_OF_WEEK))
        return todaySlots.minByOrNull { slot ->
            val slotCal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, slot.hour)
                set(Calendar.MINUTE, slot.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            kotlin.math.abs(slotCal.timeInMillis - nowMillis)
        } ?: inferCurrentSlot(nowMillis)
    }

    fun formatCountdown(remainingMillis: Long): String {
        val safeMillis = remainingMillis.coerceAtLeast(0L)
        val totalSeconds = safeMillis / 1_000L
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun isUpcomingSession(
        dateString: String,
        slot: StudySlot,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val parsed = runCatching { dateFormatter.parse(dateString) }.getOrNull() ?: return false
        val scheduled = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, slot.hour)
            set(Calendar.MINUTE, slot.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return scheduled.timeInMillis > nowMillis
    }
}
