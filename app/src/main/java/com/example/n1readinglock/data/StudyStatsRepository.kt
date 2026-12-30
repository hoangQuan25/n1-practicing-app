package com.example.n1readinglock.data

import android.content.Context
import com.example.n1readinglock.data.local.DailySlotDao
import com.example.n1readinglock.data.local.DailySlotEntity
import com.example.n1readinglock.model.StudySlot
import com.example.n1readinglock.scheduler.ScheduleCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.concurrent.TimeUnit

enum class SlotDisplayState {
    COMPLETED,
    INCOMPLETE_TODAY,
    MISSED_PAST,
    UPCOMING
}

data class WeekSlotItem(
    val slot: StudySlot,
    val state: SlotDisplayState
)

data class WeekDaySchedule(
    val dateString: String,
    val dayLabelJa: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val isPast: Boolean,
    val slots: List<WeekSlotItem>
) {
    val allCompleted: Boolean
        get() = slots.isNotEmpty() && slots.all { it.state == SlotDisplayState.COMPLETED }
}

data class PendingMandatorySlot(
    val dateString: String,
    val slot: StudySlot,
    val wasEmergencyExit: Boolean
)

data class JlptCountdownInfo(
    val daysRemaining: Int,
    val totalDays: Int,
    val elapsedDays: Int,
    val progress: Float,
    val examDateDisplay: String = "2027/07/04",
    val startDateDisplay: String = "2026/12/26"
)

data class DashboardStats(
    val jlptCountdown: JlptCountdownInfo,
    val dayStreak: Int,
    val todayCompletedCount: Int,
    val todayTotalCount: Int,
    val weekSchedule: List<WeekDaySchedule>,
    val pendingMandatorySlotsToday: List<PendingMandatorySlot>,
    val kanjiBestStreak: Int,
    val grammarBestStreak: Int
)

class StudyStatsRepository(
    context: Context,
    private val dailySlotDao: DailySlotDao
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val trackingStartedAtMillis: Long = run {
        val existing = prefs.getLong(KEY_TRACKING_STARTED_AT, 0L)
        if (existing > 0L) {
            existing
        } else {
            val now = System.currentTimeMillis()
            prefs.edit().putLong(KEY_TRACKING_STARTED_AT, now).apply()
            now
        }
    }

    private val _kanjiBestStreak = MutableStateFlow(prefs.getInt(KEY_KANJI_BEST_STREAK, 0))
    val kanjiBestStreak: StateFlow<Int> = _kanjiBestStreak.asStateFlow()

    private val _grammarBestStreak = MutableStateFlow(prefs.getInt(KEY_GRAMMAR_BEST_STREAK, 0))
    val grammarBestStreak: StateFlow<Int> = _grammarBestStreak.asStateFlow()

    private val _refreshTick = MutableStateFlow(0L)

    fun triggerRefresh() {
        _refreshTick.value = System.currentTimeMillis()
    }

    fun recordKanjiStreak(streak: Int): Boolean {
        if (streak > _kanjiBestStreak.value) {
            prefs.edit().putInt(KEY_KANJI_BEST_STREAK, streak).apply()
            _kanjiBestStreak.value = streak
            return true
        }
        return false
    }

    fun recordGrammarStreak(streak: Int): Boolean {
        if (streak > _grammarBestStreak.value) {
            prefs.edit().putInt(KEY_GRAMMAR_BEST_STREAK, streak).apply()
            _grammarBestStreak.value = streak
            return true
        }
        return false
    }

    suspend fun markSlotCompleted(dateString: String, slot: StudySlot) = withContext(Dispatchers.IO) {
        dailySlotDao.upsertLog(
            DailySlotEntity(
                dateString = dateString,
                slot = slot.timeLabel,
                status = DailySlotEntity.STATUS_COMPLETED,
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerRefresh()
    }

    suspend fun markSlotEmergencyExit(dateString: String, slot: StudySlot) = withContext(Dispatchers.IO) {
        dailySlotDao.upsertLog(
            DailySlotEntity(
                dateString = dateString,
                slot = slot.timeLabel,
                status = DailySlotEntity.STATUS_EMERGENCY_EXIT,
                updatedAt = System.currentTimeMillis()
            )
        )
        triggerRefresh()
    }

    suspend fun getCurrentDayStreak(nowMillis: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            val logs = dailySlotDao.getAllLogs()
            computeDayStreak(logs, nowMillis)
        }

    fun observeDashboardStats(): Flow<DashboardStats> = combine(
        dailySlotDao.observeAllLogs(),
        _kanjiBestStreak,
        _grammarBestStreak,
        _refreshTick
    ) { logs, kanjiBest, grammarBest, _ ->
        buildDashboardStats(
            logs = logs,
            kanjiBest = kanjiBest,
            grammarBest = grammarBest,
            nowMillis = System.currentTimeMillis()
        )
    }

    private fun buildDashboardStats(
        logs: List<DailySlotEntity>,
        kanjiBest: Int,
        grammarBest: Int,
        nowMillis: Long
    ): DashboardStats {
        val statusByKey = logs.associate { (it.dateString to it.slot) to it.status }
        val todayStr = ScheduleCalculator.formatDate(nowMillis)
        val todayCal = startOfDay(nowMillis)
        val todaySlots = ScheduleCalculator.slotsForDay(todayCal.get(Calendar.DAY_OF_WEEK))
        val todayCompleted = todaySlots.count { slot ->
            statusByKey[todayStr to slot.timeLabel] == DailySlotEntity.STATUS_COMPLETED
        }

        val pendingToday = todaySlots.mapNotNull { slot ->
            val status = statusByKey[todayStr to slot.timeLabel]
            if (status == DailySlotEntity.STATUS_COMPLETED) return@mapNotNull null
            val triggerAt = slotMillisOnDay(todayCal, slot)
            val isEmergency = status == DailySlotEntity.STATUS_EMERGENCY_EXIT
            val isDueAfterInstall = triggerAt <= nowMillis && triggerAt >= trackingStartedAtMillis
            if (isEmergency || isDueAfterInstall) {
                PendingMandatorySlot(
                    dateString = todayStr,
                    slot = slot,
                    wasEmergencyExit = isEmergency
                )
            } else {
                null
            }
        }

        return DashboardStats(
            jlptCountdown = computeJlptCountdown(nowMillis),
            dayStreak = computeDayStreak(logs, nowMillis),
            todayCompletedCount = todayCompleted,
            todayTotalCount = todaySlots.size,
            weekSchedule = buildCurrentWeekSchedule(statusByKey, nowMillis),
            pendingMandatorySlotsToday = pendingToday,
            kanjiBestStreak = kanjiBest,
            grammarBestStreak = grammarBest
        )
    }

    private fun computeJlptCountdown(nowMillis: Long): JlptCountdownInfo {
        val startCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val examCal = Calendar.getInstance().apply {
            set(2027, Calendar.JULY, 4, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayCal = startOfDay(nowMillis)
        val totalDays = daysBetween(startCal.timeInMillis, examCal.timeInMillis).coerceAtLeast(1)
        val remainingDays = daysBetween(todayCal.timeInMillis, examCal.timeInMillis).coerceAtLeast(0)
        val elapsedDays = (totalDays - remainingDays).coerceIn(0, totalDays)
        val progress = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        return JlptCountdownInfo(
            daysRemaining = remainingDays,
            totalDays = totalDays,
            elapsedDays = elapsedDays,
            progress = progress
        )
    }

    private fun computeDayStreak(
        logs: List<DailySlotEntity>,
        nowMillis: Long
    ): Int {
        val completedKeys = logs
            .filter { it.status == DailySlotEntity.STATUS_COMPLETED }
            .map { it.dateString to it.slot }
            .toSet()

        var streak = 0
        val cursor = startOfDay(nowMillis)

        // Check days strictly before today going backwards
        cursor.add(Calendar.DAY_OF_YEAR, -1)
        for (i in 0 until 400) {
            val dateStr = ScheduleCalculator.formatDate(cursor.timeInMillis)
            val requiredSlots = ScheduleCalculator.slotsForDay(cursor.get(Calendar.DAY_OF_WEEK))
            val allDone = requiredSlots.isNotEmpty() && requiredSlots.all { slot ->
                (dateStr to slot.timeLabel) in completedKeys
            }
            if (allDone) {
                streak++
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }

        // If today's full schedule is already completed, include today in the streak
        val todayCal = startOfDay(nowMillis)
        val todayStr = ScheduleCalculator.formatDate(todayCal.timeInMillis)
        val todaySlots = ScheduleCalculator.slotsForDay(todayCal.get(Calendar.DAY_OF_WEEK))
        if (todaySlots.isNotEmpty() && todaySlots.all { (todayStr to it.timeLabel) in completedKeys }) {
            streak++
        }

        return streak
    }

    private fun buildCurrentWeekSchedule(
        statusByKey: Map<Pair<String, String>, String>,
        nowMillis: Long
    ): List<WeekDaySchedule> {
        val todayCal = startOfDay(nowMillis)
        val todayStr = ScheduleCalculator.formatDate(todayCal.timeInMillis)
        val dayOfWeek = todayCal.get(Calendar.DAY_OF_WEEK)
        // Monday-based offset: Mon=0, Tue=1, ..., Sun=6
        val offsetFromMonday = when (dayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6
            else -> 0
        }
        val mondayCal = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
        }
        val dayLabels = listOf("月", "火", "水", "木", "金", "土", "日")

        return (0..6).map { offset ->
            val cal = (mondayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dateStr = ScheduleCalculator.formatDate(cal.timeInMillis)
            val isToday = dateStr == todayStr
            val isPast = cal.timeInMillis < todayCal.timeInMillis
            val slots = ScheduleCalculator.slotsForDay(cal.get(Calendar.DAY_OF_WEEK)).map { slot ->
                val status = statusByKey[dateStr to slot.timeLabel]
                val triggerAt = slotMillisOnDay(cal, slot)
                val displayState = when {
                    status == DailySlotEntity.STATUS_COMPLETED -> SlotDisplayState.COMPLETED
                    isToday && (status == DailySlotEntity.STATUS_EMERGENCY_EXIT ||
                        (triggerAt <= nowMillis && triggerAt >= trackingStartedAtMillis)) ->
                        SlotDisplayState.INCOMPLETE_TODAY
                    isPast -> SlotDisplayState.MISSED_PAST
                    else -> SlotDisplayState.UPCOMING
                }
                WeekSlotItem(slot = slot, state = displayState)
            }
            WeekDaySchedule(
                dateString = dateStr,
                dayLabelJa = dayLabels[offset],
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                isToday = isToday,
                isPast = isPast,
                slots = slots
            )
        }
    }

    private fun startOfDay(timeMillis: Long): Calendar = Calendar.getInstance().apply {
        timeInMillis = timeMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun slotMillisOnDay(dayCal: Calendar, slot: StudySlot): Long =
        (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, slot.hour)
            set(Calendar.MINUTE, slot.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun daysBetween(fromMillis: Long, toMillis: Long): Int {
        val diff = toMillis - fromMillis
        return TimeUnit.MILLISECONDS.toDays(diff).toInt()
    }

    companion object {
        private const val PREFS_NAME = "study_stats_prefs"
        private const val KEY_TRACKING_STARTED_AT = "tracking_started_at_ms"
        private const val KEY_KANJI_BEST_STREAK = "kanji_best_streak"
        private const val KEY_GRAMMAR_BEST_STREAK = "grammar_best_streak"
    }
}
