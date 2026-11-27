package com.worklog.app.platform

import com.worklog.shared.Repository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Explicit launch actions. No background work or independently maintained timer state. */
object EntryActions {
    const val CAPTURE = "com.worklog.CAPTURE"
    const val START_OR_RESUME_TIMER = "com.worklog.START_OR_RESUME_TIMER"
    const val OPEN_ACTIVE_SESSION = "com.worklog.OPEN_ACTIVE_SESSION"
    const val ATTACH = "com.worklog.ATTACH"
    private val processMutex = Mutex()

    enum class TimerResult { STARTED, RESUMED, OPENED, NEEDS_RECOVERY }

    suspend fun timer(repository: Repository, startOrResume: Boolean): TimerResult = processMutex.withLock {
        repository.initialize()
        val current = repository.dao.currentSession()
        if (current == null) {
            if (!startOrResume) return@withLock TimerResult.OPENED
            try { repository.startSession(null); TimerResult.STARTED }
            catch (stale: IllegalArgumentException) {
                // The foreground UI may have started a timer after our read. Never end or replace it.
                if (repository.dao.currentSession() == null) throw stale
                TimerResult.OPENED
            }
        } else if (current.recoveryRequired || current.state == "INTERRUPTED") {
            TimerResult.NEEDS_RECOVERY
        } else if (startOrResume && current.state == "PAUSED") {
            repository.changeSession(current.id, "resume", current.revision)
            TimerResult.RESUMED
        } else TimerResult.OPENED
    }
}
