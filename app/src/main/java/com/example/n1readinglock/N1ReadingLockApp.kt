package com.example.n1readinglock

import android.app.Application
import com.example.n1readinglock.data.GrammarRepository
import com.example.n1readinglock.data.KanjiRepository
import com.example.n1readinglock.data.ReadingRepository
import com.example.n1readinglock.data.StudyStatsRepository
import com.example.n1readinglock.data.local.AppDatabase
import com.example.n1readinglock.scheduler.LockForegroundService
import com.example.n1readinglock.scheduler.PrefetchWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class N1ReadingLockApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: AppDatabase
        private set

    lateinit var repository: ReadingRepository
        private set

    lateinit var kanjiRepository: KanjiRepository
        private set

    lateinit var grammarRepository: GrammarRepository
        private set

    lateinit var studyStatsRepository: StudyStatsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        repository = ReadingRepository(this, database.studyDao())
        kanjiRepository = KanjiRepository(database.kanjiDao())
        grammarRepository = GrammarRepository(this, database.grammarDao())
        studyStatsRepository = StudyStatsRepository(this, database.dailySlotDao())

        LockForegroundService.ensureNotificationChannel(this)
        PrefetchWorker.schedulePeriodicAndImmediate(this)

        appScope.launch {
            repository.cleanupOldSessions()
            kanjiRepository.sanitizeStoredWords()
        }
    }
}
