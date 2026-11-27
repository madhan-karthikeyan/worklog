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
        val notification = NotificationCompat.Builder(this, "organisation").setSmallIcon(R.drawable.ic_worklog_notification)
            .setContentTitle("Organising saved notes").setContentText("Working locally. You can keep using Worklog or other apps.")
            .setContentIntent(open).setOngoing(true).setSilent(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setProgress(0, 0, true).addAction(0, "Stop processing", cancel).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1100, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1100, notification)
        if (task?.isActive != true) task = scope.launch {
            try {
                val r = (application as WorklogApplication).sharedRepository
                r.initialize()
                r.processPending()
            } catch (_: CancellationException) { /* Repository records interrupted/cancelled state; raw notes are retained. */ }
            catch (_: Exception) { /* Durable queue remains visible and retryable in the app. */ }
            finally { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }
    override fun onTimeout(startId: Int) { task?.cancel(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
    override fun onDestroy() { scope.cancel(); super.onDestroy() }
}
