package com.example.audio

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
import com.example.core.AudioSettings
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

/**
 * Configurable full-duplex mono PCM voice engine using AudioRecord + AudioTrack
 * supporting Battery Saver (8kHz), Standard (16kHz), and HD Wi-Fi (24kHz) presets,
 * plus toggleable hardware Acoustic Echo Cancellation and Noise Suppression.
 */
class VoiceAudioEngine(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)

    @Volatile
    private var currentSettings = AudioSettings()

    private var recordThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerState: Boolean = false

    fun applySettings(settings: AudioSettings) {
        currentSettings = settings
        runCatching { echoCanceler?.enabled = settings.echoCancelerEnabled }
        runCatching { noiseSuppressor?.enabled = settings.noiseSuppressorEnabled }
    }

    fun isMuted(): Boolean = muted.get()

    fun setMuted(value: Boolean) {
        muted.set(value)
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphoneOn(enabled: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val desiredType = if (enabled) {
                    android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = audioManager.availableCommunicationDevices
                    .firstOrNull { it.type == desiredType }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                } else {
                    audioManager.isSpeakerphoneOn = enabled
                }
            } else {
                audioManager.isSpeakerphoneOn = enabled
            }
        } catch (_: Exception) {
            // Ignore silently if device audio routing rejects change
        }
    }

    @SuppressLint("MissingPermission")
    fun start(
        writer: VoiceProtocol.Writer,
        onLocalLevel: (Float) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        if (running.getAndSet(true)) return

        try {
            val settings = currentSettings
            previousAudioMode = audioManager.mode
            previousSpeakerState = @Suppress("DEPRECATION") audioManager.isSpeakerphoneOn
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION

            // Gracefully fall back to 16kHz if device hardware doesn't support chosen sample rate
            val preferredRate = settings.quality.sampleRateHz
            val (sampleRate, recorder) = createInitializedRecorder(preferredRate)
                ?: createInitializedRecorder(16000)
                ?: throw IllegalStateException("Microphone initialization failed")

            val frameBytes = ((sampleRate * 2 * 40) / 1000).coerceAtLeast(640)
            val minTrackBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(frameBytes * 2)

            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply {
                    enabled = settings.echoCancelerEnabled
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply {
                    enabled = settings.noiseSuppressorEnabled
                }
            }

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
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minTrackBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioRecord = recorder
            audioTrack = track
            track.play()
            recorder.startRecording()

            recordThread = Thread({
                val buffer = ByteArray(frameBytes)
                try {
                    while (running.get()) {
                        val read = recorder.read(buffer, 0, buffer.size)
                        if (read > 0) {
                            if (muted.get()) {
                                onLocalLevel(0f)
                            } else {
                                onLocalLevel(computeRmsLevel(buffer, read))
                                writer.writeAudio(buffer, read)
                            }
                        }
                    }
                } catch (t: Throwable) {
                    if (running.get()) onError(t)
                }
            }, "TarongoAudioCapture").apply { start() }
        } catch (t: Throwable) {
            stop()
            onError(t)
        }
    }

    @SuppressLint("MissingPermission")
    private fun createInitializedRecorder(sampleRate: Int): Pair<Int, AudioRecord>? {
        val frameBytes = ((sampleRate * 2 * 40) / 1000).coerceAtLeast(640)
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return null
        return runCatching {
            val rec = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf.coerceAtLeast(frameBytes * 2) * 2
            )
            if (rec.state == AudioRecord.STATE_INITIALIZED) {
                sampleRate to rec
            } else {
                rec.release()
                null
            }
        }.getOrNull()
    }

    fun playRemoteAudio(pcmBytes: ByteArray): Float {
        val track = audioTrack ?: return 0f
        if (!running.get() || pcmBytes.isEmpty()) return 0f
        return try {
            track.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_NON_BLOCKING)
            computeRmsLevel(pcmBytes, pcmBytes.size)
        } catch (_: Exception) {
            0f
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        runCatching { recordThread?.interrupt() }
        recordThread = null
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = previousSpeakerState
            }
            audioManager.mode = previousAudioMode
        }
        muted.set(false)
    }

    private fun computeRmsLevel(pcmBytes: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount <= 0) return 0f
        var sum = 0.0
        var i = 0
        while (i + 1 < length) {
            val sample = ((pcmBytes[i + 1].toInt() shl 8) or (pcmBytes[i].toInt() and 0xFF)).toShort()
            val normalized = sample / 32768.0
            sum += normalized * normalized
            i += 2
        }
        val rms = sqrt(sum / sampleCount)
        return (rms * 4.5).toFloat().coerceIn(0f, 1f)
    }
}
