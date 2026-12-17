package com.rajiya.ai.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class ChatTtsManager(
    context: Context,
    private val onSpeakingStateChanged: (messageId: String?) -> Unit
) {
    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = (status == TextToSpeech.SUCCESS)
            if (isReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        onSpeakingStateChanged(utteranceId)
                    }

                    override fun onDone(utteranceId: String?) {
                        onSpeakingStateChanged(null)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        onSpeakingStateChanged(null)
                    }
                })
            }
        }
    }

    fun speak(messageId: String, rawText: String) {
        val engine = tts ?: return
        if (!isReady) return

        val cleanText = cleanForSpeech(rawText)
        if (cleanText.isBlank()) return

        val hasBangla = cleanText.any { it in '\u0980'..'\u09FF' }
        val targetLocale = if (hasBangla) Locale("bn", "BD") else Locale.US
        val res = engine.setLanguage(targetLocale)
        if (hasBangla && (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED)) {
            engine.setLanguage(Locale("bn", "IN"))
        }

        val params = Bundle()
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, params, messageId)
        onSpeakingStateChanged(messageId)
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        onSpeakingStateChanged(null)
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isReady = false
    }

    private fun cleanForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), " code block ")
            .replace("`", "")
            .replace("**", "")
            .replace("__", "")
            .replace(Regex("(?m)^#{1,6}\\s+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
