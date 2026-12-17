package com.rajiya.ai

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rajiya.ai.navigation.RajiyaNavGraph
import com.rajiya.ai.ui.theme.RajiyaTheme

class MainActivity : ComponentActivity() {

    private var launchDestination by mutableStateOf<String?>(null)
    private var launchNonce by mutableIntStateOf(0)
    private var sharedMediaUri by mutableStateOf<Uri?>(null)
    private var sharedMediaNonce by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeLaunchIntent(intent)
        setContent {
            RajiyaTheme {
                RajiyaNavGraph(
                    launchDestination = launchDestination,
                    launchNonce = launchNonce,
                    sharedMediaUri = sharedMediaUri,
                    sharedMediaNonce = sharedMediaNonce
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeLaunchIntent(intent)
    }

    private fun consumeLaunchIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (streamUri != null) {
                sharedMediaUri = streamUri
                sharedMediaNonce++
                launchDestination = DEST_CHAT
                launchNonce++
            }
        }
        val dest = intent?.getStringExtra(EXTRA_LAUNCH_DESTINATION)
        if (!dest.isNullOrBlank()) {
            launchDestination = dest
            launchNonce++
            intent.removeExtra(EXTRA_LAUNCH_DESTINATION)
        }
    }

    companion object {
        const val EXTRA_LAUNCH_DESTINATION = "extra_launch_destination"
        const val DEST_VOICE = "voice"
        const val DEST_CHAT = "chat"
    }
}
