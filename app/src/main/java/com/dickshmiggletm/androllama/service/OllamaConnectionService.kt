package com.dickshmiggletm.androllama.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.dickshmiggletm.androllama.AndrollamaApp
import com.dickshmiggletm.androllama.MainActivity
import com.dickshmiggletm.androllama.R
import com.dickshmiggletm.androllama.data.api.OllamaClient
import com.dickshmiggletm.androllama.data.repository.LogRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Optional foreground service that maintains an Ollama health-check loop
 * so the app can warn users when Ollama goes offline mid-session.
 */
@AndroidEntryPoint
class OllamaConnectionService : Service() {

    @Inject lateinit var ollamaClient: OllamaClient
    @Inject lateinit var logRepository: LogRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification("Monitoring Ollama..."))
        startHealthCheckLoop()
    }

    private fun startHealthCheckLoop() {
        scope.launch {
            while (true) {
                val healthy = ollamaClient.checkHealth()
                logRepository.d("ConnectionService", "Ollama health: $healthy")
                updateNotification(if (healthy) "Ollama connected" else "Ollama not reachable")
                delay(30_000)  // check every 30 seconds
            }
        }
    }

    private fun buildNotification(status: String): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, AndrollamaApp.CHANNEL_OLLAMA)
            .setContentTitle("Androllama")
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(status: String) {
        val notifManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notifManager.notify(NOTIF_ID, buildNotification(status))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val NOTIF_ID = 1001
    }
}
