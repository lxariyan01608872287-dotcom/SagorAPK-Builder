package com.rajiya.ai.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

class VoiceAudioManager {

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioManagerSys: AudioManager? = null
    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null

    private var scope: CoroutineScope? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null

    private val playbackQueue = LinkedBlockingQueue<ByteArray>()

    @Volatile
    private var isRunning = false

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(
        context: Context? = null,
        onAudioChunk: (ByteArray) -> Unit,
        onInputLevel: (Float) -> Unit,
        onError: (String) -> Unit
    ) {
        if (isRunning) return

        try {
            if (context != null) {
                val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                if (am != null) {
                    audioManagerSys = am
                    previousAudioMode = am.mode
                    @Suppress("DEPRECATION")
                    previousSpeakerphone = am.isSpeakerphoneOn
                    try {
                        am.mode = AudioManager.MODE_IN_COMMUNICATION
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = true
                    } catch (_: Exception) {
                    }
                }
            }

            val minRecBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minRecBuf <= 0) {
                onError("Microphone hardware format is not supported on this device.")
                return
            }
            val recBufSize = maxOf(minRecBuf * 2, CHUNK_BYTES * 4)

            val record = createAudioRecord(recBufSize)
            if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
                record?.release()
                onError("Could not initialize microphone. Please check audio permissions.")
                return
            }

            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = AcousticEchoCanceler.create(record.audioSessionId)?.apply {
                        enabled = true
                    }
                }
            } catch (_: Exception) {
                echoCanceler = null
            }

            try {
                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = NoiseSuppressor.create(record.audioSessionId)?.apply {
                        enabled = true
                    }
                }
            } catch (_: Exception) {
                noiseSuppressor = null
            }

            val minPlayBuf = AudioTrack.getMinBufferSize(
                OUTPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            // ~500ms jitter buffer at 24kHz 16-bit mono prevents mid-sentence stutters on mobile networks
            val playBufSize = maxOf(minPlayBuf * 4, 24000)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(playBufSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    }
                }
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                record.release()
                onError("Could not initialize speaker audio output.")
                return
            }

            audioRecord = record
            audioTrack = track
            playbackQueue.clear()
            isRunning = true

            record.startRecording()
            track.play()

            val activeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            scope = activeScope

            captureJob = activeScope.launch {
                val buffer = ByteArray(CHUNK_BYTES)
                while (isActive && isRunning) {
                    val read = try {
                        record.read(buffer, 0, buffer.size)
                    } catch (_: Exception) {
                        -1
                    }
                    if (read > 0) {
                        val copy = buffer.copyOf(read)
                        onInputLevel(computeNormalizedLevel(copy, read))
                        onAudioChunk(copy)
                    } else if (read < 0) {
                        break
                    }
                }
            }

            playbackJob = activeScope.launch {
                while (isActive && isRunning) {
                    val chunk = try {
                        playbackQueue.poll(40, TimeUnit.MILLISECONDS)
                    } catch (_: InterruptedException) {
                        null
                    }
                    if (chunk != null && isRunning) {
                        try {
                            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                                track.play()
                            }
                            var offset = 0
                            while (offset < chunk.size && isRunning) {
                                val written = track.write(chunk, offset, chunk.size - offset, AudioTrack.WRITE_BLOCKING)
                                if (written <= 0) break
                                offset += written
                            }
                        } catch (_: Exception) {
                            // Ignore transient write errors during stop/flush
                        }
                    }
                }
            }
        } catch (e: Exception) {
            stop()
            onError(e.message ?: "Failed to start voice audio engine.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSize: Int): AudioRecord? {
        val primary = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (_: Exception) {
            null
        }
        if (primary != null && primary.state == AudioRecord.STATE_INITIALIZED) {
            return primary
        }
        primary?.release()

        return try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
        } catch (_: Exception) {
            null
        }
    }

    fun playAudioChunk(pcmBytes: ByteArray) {
        if (!isRunning || pcmBytes.isEmpty()) return
        playbackQueue.offer(pcmBytes)
    }

    fun flushPlayback() {
        playbackQueue.clear()
        val track = audioTrack ?: return
        try {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.pause()
                track.flush()
                if (isRunning) {
                    track.play()
                }
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun stop() {
        isRunning = false
        playbackQueue.clear()

        captureJob?.cancel()
        playbackJob?.cancel()
        captureJob = null
        playbackJob = null
        scope = null

        try {
            echoCanceler?.release()
        } catch (_: Exception) {
        }
        echoCanceler = null

        try {
            noiseSuppressor?.release()
        } catch (_: Exception) {
        }
        noiseSuppressor = null

        try {
            audioRecord?.let {
                if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    it.stop()
                }
                it.release()
            }
        } catch (_: Exception) {
        }
        audioRecord = null

        try {
            audioTrack?.let {
                if (it.state == AudioTrack.STATE_INITIALIZED) {
                    it.pause()
                    it.flush()
                    it.stop()
                }
                it.release()
            }
        } catch (_: Exception) {
        }
        audioTrack = null

        try {
            audioManagerSys?.let { am ->
                previousAudioMode?.let { am.mode = it }
                @Suppress("DEPRECATION")
                previousSpeakerphone?.let { am.isSpeakerphoneOn = it }
            }
        } catch (_: Exception) {
        }
        audioManagerSys = null
        previousAudioMode = null
        previousSpeakerphone = null
    }

    private fun computeNormalizedLevel(bytes: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        var sumSq = 0.0
        val samples = length / 2
        var i = 0
        while (i + 1 < length) {
            val lo = bytes[i].toInt() and 0xFF
            val hi = bytes[i + 1].toInt()
            val sample = ((hi shl 8) or lo).toShort().toDouble()
            sumSq += sample * sample
            i += 2
        }
        val rms = sqrt(sumSq / samples.coerceAtLeast(1))
        return (rms / 6500.0).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        const val INPUT_SAMPLE_RATE = 16000
        const val OUTPUT_SAMPLE_RATE = 24000
        // 40ms of 16kHz 16-bit mono PCM = 1280 bytes (25 frames/sec: low latency + lower network overhead)
        const val CHUNK_BYTES = 1280
    }
}
