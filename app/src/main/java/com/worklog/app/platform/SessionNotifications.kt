package com.worklog.app.platform

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.worklog.app.MainActivity
import com.worklog.app.R
import com.worklog.app.WorklogApplication
import com.worklog.shared.Repository
import com.worklog.shared.elapsedLabel
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object SessionNotifications {
    private const val CHANNEL = "work_sessions"
    private const val ID = 1001
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    fun refresh(context: Context, repository: Repository) { scope.launch { mutex.withLock { try { post(context, repository) } catch (_: SecurityException) { repository.preference("notificationError", "Notifications are blocked by system permissions.") } catch (_: Exception) { runCatching { repository.preference("notificationError", "Could not update the session notification. Open Worklog to manage the saved session.") } } } } }
    suspend fun post(context: Context, repository: Repository, notificationId: Int = ID) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Active work sessions", NotificationManager.IMPORTANCE_LOW).apply { description = "Controls for sessions you explicitly start"; setShowBadge(false) })
        val session = repository.dao.currentSession()
        if (repository.dao.preference("notifications") != "true" || session == null || repository.dao.preference("dismissedSession") == session.id) {
            manager.cancel(notificationId)
            return
        }
        val permitted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val channel = manager.getNotificationChannel(CHANNEL)
        if (!permitted || !manager.areNotificationsEnabled() || channel?.importance == NotificationManager.IMPORTANCE_NONE) {
            manager.cancel(notificationId)
            repository.dao.putPreference(com.worklog.shared.PreferenceRow("notificationError", "Session notifications are blocked. Enable Worklog and Active work sessions in system notification settings."))
            return
        }
        // Extras do not identify PendingIntents. Separate sessions and test posts must not overwrite each other's actions.
        fun action(name: String): PendingIntent = PendingIntent.getBroadcast(context, name.hashCode(), Intent(context, SessionActionReceiver::class.java).setAction("com.worklog.$name").setData(android.net.Uri.parse("worklog://session/${session.id}/$notificationId/$name")).putExtra("session", session.id).putExtra("revision", session.revision), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java).setAction(EntryActions.OPEN_ACTIVE_SESSION).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val quick = PendingIntent.getActivity(context, 2, Intent(context, MainActivity::class.java).setAction(EntryActions.CAPTURE).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val timer = PendingIntent.getActivity(context, 3, Intent(context, MainActivity::class.java).setAction(EntryActions.OPEN_ACTIVE_SESSION).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val active = session.state == "ACTIVE"
        val elapsed = repository.elapsed(session)
        val showContext = repository.dao.preference("notificationsProjectNames") != "false"
        val workType = if (showContext) repository.dao.workTypeList().find { it.id == session.workTypeId }?.name else null
        val title = workType ?: "Work session"
        // OxygenOS uses this collapsed content for its pill. Keep context in the app,
        // and let Android own the running chronometer instead of posting text ticks.
        val content = if (active) null else elapsedLabel(elapsed)
        val fallback = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_worklog_notification).setContentTitle("Worklog session").setContentText("Open Worklog to manage your session").setVisibility(NotificationCompat.VISIBILITY_PUBLIC).build()
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_worklog_notification).setContentTitle(title)
            .setContentText(content)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true).setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(fallback)
            .setContentIntent(open).setDeleteIntent(action("dismiss"))
            .setWhen(System.currentTimeMillis() - elapsed).setShowWhen(true).setUsesChronometer(active)
            .addAction(0, "Timer", timer)
            .addAction(0, "Add entry", quick)
            .addAction(0, if (active) "Pause" else "Resume", action(if (active) "pause" else "resume"))
            .addAction(0, "End", action("end"))
        val liveAlertsEnabled = active && repository.dao.preference("liveAlerts") == "true"
        if (liveAlertsEnabled) {
            builder.setRequestPromotedOngoing(true)
        }
        manager.notify(notificationId, builder.build())
        repository.dao.deletePreference("notificationError")
    }
}
class SessionActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = (context.applicationContext as WorklogApplication).sharedRepository
                val id = intent.getStringExtra("session") ?: return@launch
                val action = intent.action?.substringAfterLast('.') ?: return@launch
                if (action == "dismiss") repository.preference("dismissedSession", id)
                else repository.changeSession(id, action, intent.getLongExtra("revision", -1))
            } catch (_: IllegalArgumentException) { /* A stale or already-ended action needs no mutation. */ }
            catch (_: Exception) { android.util.Log.e("Worklog", "Could not apply a session action. Open Worklog to retry.") }
            finally { pending.finish() }
        }
    }
}
class SessionBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repository = (context.applicationContext as WorklogApplication).sharedRepository
                repository.initialize()
                SessionNotifications.post(context, repository)
            } catch (_: Exception) { android.util.Log.e("Worklog", "Could not restore session notification after restart.") } finally { pending.finish() }
        }
    }
}
