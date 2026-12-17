package com.rajiya.ai.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import com.rajiya.ai.MainActivity
import com.rajiya.ai.R

class WakeWordService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile
    private var running = false

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        startForeground(NOTIF_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!running) {
            running = true
            handler.post { startListeningCycle() }
        }
        return START_STICKY
    }

    private fun startListeningCycle() {
        if (!running) return
        if (isPausedForLiveVoice) {
            handler.postDelayed({ startListeningCycle() }, 1500L)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }
        try {
            recognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    if (running) handler.postDelayed({ startListeningCycle() }, 900L)
                }

                override fun onResults(results: Bundle?) {
                    handleMatches(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
                    if (running) handler.postDelayed({ startListeningCycle() }, 400L)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    handleMatches(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            sr.startListening(intent)
        } catch (_: Exception) {
            if (running) handler.postDelayed({ startListeningCycle() }, 1500L)
        }
    }

    private fun handleMatches(matches: List<String>?) {
        if (matches.isNullOrEmpty() || isPausedForLiveVoice) return
        val hit = matches.any { raw ->
            val s = raw.lowercase()
            s.contains("hey sadiya") || s.contains("hi sadiya") || s.contains("ok sadiya") ||
                s.contains("হেই সাদিয়া") || s.contains("হে সাদিয়া") || s.contains("ওকে সাদিয়া") ||
                s.trim() == "sadiya" || s.trim() == "সাদিয়া"
        }
        if (hit) {
            isPausedForLiveVoice = true
            try { recognizer?.destroy() } catch (_: Exception) {}
            recognizer = null
            val cb = onWakeTriggered
            if (cb != null) {
                cb.invoke()
            } else {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(MainActivity.EXTRA_LAUNCH_DESTINATION, MainActivity.DEST_VOICE)
                }
                startActivity(launch)
            }
        }
    }

    private fun buildNotification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val chId = "sadiya_wake_word"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(chId, "Hey Sagor Wake Word", NotificationManager.IMPORTANCE_LOW)
            nm.createNotificationChannel(ch)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, chId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SAGOR AI Listening")
            .setContentText("Say 'Hey Sagor' anytime to start voice")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        running = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.rajiya.ai.STOP_WAKE_WORD"
        private const val NOTIF_ID = 4092

        @Volatile
        var isRunning = false
            private set

        @Volatile
        var isPausedForLiveVoice = false

        @Volatile
        var onWakeTriggered: (() -> Unit)? = null

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
        }
    }
}
