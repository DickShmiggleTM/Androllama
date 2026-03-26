package com.dickshmiggletm.androllama

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AndrollamaApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // Initialize PDFBox for PDF parsing
        PDFBoxResourceLoader.init(applicationContext)
        // Create notification channels
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_OLLAMA,
                    "Ollama Connection",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Shows Ollama connection status" }
            )

            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_TOOLS,
                    "Tool Execution",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = "Tool execution progress and results" }
            )
        }
    }

    companion object {
        const val CHANNEL_OLLAMA = "ollama_connection"
        const val CHANNEL_TOOLS = "tool_execution"
    }
}
