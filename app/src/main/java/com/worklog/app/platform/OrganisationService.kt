package com.worklog.app.platform

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.worklog.app.MainActivity
import com.worklog.app.R
import com.worklog.app.WorklogApplication
import com.worklog.shared.cancelAllOrganisation
import com.worklog.shared.ExtractionRow
import kotlinx.coroutines.*

/** Explicitly user-started local inference queue. Never starts at boot or downloads a model. */
class OrganisationService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var task: Job? = null
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "CANCEL") {
            scope.launch {
                try { (application as WorklogApplication).sharedRepository.cancelAllOrganisation() }
                finally { task?.cancel(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            }
            return START_NOT_STICKY
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("organisation", "Local note organisation", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 31, Intent(this, MainActivity::class.java).setAction("com.worklog.REVIEW"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val cancel = PendingIntent.getService(this, 32, Intent(this, OrganisationService::class.java).setAction("CANCEL"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val builder = NotificationCompat.Builder(this, "organisation").setSmallIcon(R.drawable.ic_worklog_notification)
            .setContentTitle("Organising saved notes").setContentText("Working locally. Your note text stays private.")
            .setContentIntent(open).setOngoing(true).setSilent(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setProgress(0, 0, true).addAction(0, "Stop processing", cancel)
        val notification = builder.build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1100, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1100, notification)
        if (task?.isActive != true) task = scope.launch {
            try {
                val r = (application as WorklogApplication).sharedRepository
                r.initialize()
                val initial = r.dao.runList().groupBy { it.revisionId }.values
                    .count { attempts -> attempts.maxByOrNull { it.createdAt }?.status in listOf("QUEUED", "RUNNING") }
                val progress = launch {
                    var total = initial
                    var previousRemaining = initial
                    while (isActive) {
                        val latest = r.dao.runList().groupBy { it.revisionId }.values.mapNotNull { it.maxByOrNull(ExtractionRow::createdAt) }
                        val remaining = latest.count { it.status in listOf("QUEUED", "RUNNING") }
                        if (remaining > previousRemaining) total += remaining - previousRemaining
                        previousRemaining = remaining
                        val complete = (total - remaining).coerceIn(0, total)
                        val text = if (total > 0) "Note ${complete + if (remaining > 0) 1 else 0} of $total · working locally" else "Working locally. Your note text stays private."
                        manager.notify(1100, builder.setContentText(text).setProgress(total, complete, total == 0).build())
                        delay(1_500)
                    }
                }
                try { r.processPending() } finally { progress.cancel() }
            } catch (_: CancellationException) { /* Repository records interrupted/cancelled state; raw notes are retained. */ }
            catch (_: Exception) { /* Durable queue remains visible and retryable in the app. */ }
            finally { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }
    override fun onTimeout(startId: Int) { task?.cancel(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
