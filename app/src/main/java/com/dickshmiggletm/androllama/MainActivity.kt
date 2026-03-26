package com.dickshmiggletm.androllama

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.dickshmiggletm.androllama.ui.navigation.AndrollamaNavHost
import com.dickshmiggletm.androllama.ui.theme.AndrollamaTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var sharedFileUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle incoming shared files (for RAG ingestion)
        handleIncomingIntent(intent)

        setContent {
            AndrollamaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AndrollamaNavHost(sharedFileUri = sharedFileUri)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            sharedFileUri = intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
    }
}
