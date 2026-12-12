package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.crypto.SessionCrypto
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.SecretKey
import kotlin.math.sqrt

/**
 * Low-latency encrypted full-duplex UDP voice engine optimized for low-end Android devices.
 * Uses 16 kHz 16-bit mono PCM (20 ms frames = 640 bytes) with AES-GCM frame encryption
 * and hardware AEC/NS/AGC when supported.
 */
class VoiceCallEngine(private val context: Context) {

    companion object {
        const val SAMPLE_RATE = 16000
        const val FRAME_SAMPLES = 320 // 20ms at 16kHz
        const val FRAME_BYTES = FRAME_SAMPLES * 2 // 640 bytes PCM-16
        private const val MAGIC_VOICE = 0x5343 // 'SC'
        private const val KEEP_ALIVE_INTERVAL_MS = 1000L
        private const val PEER_SILENCE_TIMEOUT_MS = 10000L
    }

    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var udpSocket: DatagramSocket? = null
    private var boundPort: Int = 0
    private val isStreaming = AtomicBoolean(false)
    private val isMuted = AtomicBoolean(false)
    private val isSpeakerOn = AtomicBoolean(false)

    private var txThread: Thread? = null
    private var rxThread: Thread? = null
    private var ringtone: Ringtone? = null
    private var aec: AcousticEchoCanceler? = null
    private var ns: NoiseSuppressor? = null
    private var agc: AutomaticGainControl? = null

    fun ensureUdpPortBound(): Int {
        val existing = udpSocket
        if (existing != null && !existing.isClosed && boundPort > 0) {
            return boundPort
        }
        return try {
            val socket = DatagramSocket(0).apply {
                reuseAddress = true
                soTimeout = 1000
                trafficClass = 0xB8 // DSCP EF (Expedited Forwarding) for voice
            }
            udpSocket = socket
            boundPort = socket.localPort
            boundPort
        } catch (_: Exception) {
            0
        }
    }

    fun getBoundPort(): Int = if (boundPort > 0) boundPort else ensureUdpPortBound()

    @SuppressLint("MissingPermission")
    fun startCallAudio(
        remoteIp: String,
        remoteUdpPort: Int,
        voiceKey: SecretKey,
        onLevels: (localLevel: Float, remoteLevel: Float) -> Unit,
        onConnectionLost: () -> Unit
    ) {
        stopCallAudio()
        stopIncomingRingtone()

        val port = ensureUdpPortBound()
        val socket = udpSocket ?: return
        if (port <= 0 || remoteUdpPort <= 0) return

        configureAudioMode(inCall = true, speaker = isSpeakerOn.get())
        isStreaming.set(true)

        val remoteAddress = try {
            InetAddress.getByName(remoteIp)
        } catch (_: Exception) {
            onConnectionLost()
            return
        }

        // Transmit loop (Mic -> AES-GCM -> UDP)
        txThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(FRAME_BYTES * 4)

            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: Exception) {
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                isStreaming.set(false)
                onConnectionLost()
                return@Thread
            }

            attachAudioEffects(recorder.audioSessionId)
            val pcmBuf = ByteArray(FRAME_BYTES)
            val payloadBuf = ByteArray(6 + FRAME_BYTES)
            val headerBuf = ByteBuffer.wrap(payloadBuf)
            var seq = 0
            var lastKeepAlive = 0L

            try {
                recorder.startRecording()
                while (isStreaming.get()) {
                    val read = recorder.read(pcmBuf, 0, FRAME_BYTES)
                    if (read <= 0) continue

                    val now = System.currentTimeMillis()
                    if (isMuted.get()) {
                        onLevels(0f, -1f)
                        if (now - lastKeepAlive >= KEEP_ALIVE_INTERVAL_MS) {
                            lastKeepAlive = now
                            sendKeepAlive(socket, remoteAddress, remoteUdpPort, voiceKey, seq++)
                        }
                        continue
                    }

                    val rms = computeRmsNormalized(pcmBuf, read)
                    onLevels(rms, -1f)

                    headerBuf.clear()
                    headerBuf.putShort(MAGIC_VOICE.toShort())
                    headerBuf.putInt(seq++)
                    System.arraycopy(pcmBuf, 0, payloadBuf, 6, read)

                    val encrypted = SessionCrypto.encryptBytes(payloadBuf, voiceKey, 6 + read)
                    val packet = DatagramPacket(encrypted, encrypted.size, remoteAddress, remoteUdpPort)
                    try {
                        socket.send(packet)
                        lastKeepAlive = now
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            } finally {
                releaseAudioEffects()
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }
        }, "SecureCall-AudioTX").apply { start() }

        // Receive loop (UDP -> AES-GCM -> AudioTrack)
        rxThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
            val minOutBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(FRAME_BYTES * 4)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minOutBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            }

            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                isStreaming.set(false)
                onConnectionLost()
                return@Thread
            }

            val rxRaw = ByteArray(1024)
            val rxPacket = DatagramPacket(rxRaw, rxRaw.size)
            var lastRxTime = System.currentTimeMillis()
            var lastSeq = -1

            try {
                track.play()
                while (isStreaming.get()) {
                    try {
                        socket.receive(rxPacket)
                        lastRxTime = System.currentTimeMillis()
                        val plain = SessionCrypto.decryptBytes(rxRaw, voiceKey, rxPacket.length) ?: continue
                        if (plain.size < 6) continue
                        val buf = ByteBuffer.wrap(plain)
                        val magic = buf.short.toInt() and 0xFFFF
                        if (magic != MAGIC_VOICE) continue
                        val seq = buf.int
                        // Drop old out-of-order packets beyond jitter window
                        if (seq <= lastSeq && lastSeq - seq < 50) continue
                        lastSeq = seq
                        val audioLen = plain.size - 6
                        if (audioLen > 0) {
                            track.write(plain, 6, audioLen)
                            val rms = computeRmsNormalized(plain, audioLen, offset = 6)
                            onLevels(-1f, rms)
                        } else {
                            onLevels(-1f, 0f)
                        }
                    } catch (_: SocketTimeoutException) {
                        if (System.currentTimeMillis() - lastRxTime > PEER_SILENCE_TIMEOUT_MS) {
                            onConnectionLost()
                            break
                        }
                    } catch (_: Exception) {
                        if (isStreaming.get()) {
                            onConnectionLost()
                        }
                        break
                    }
                }
            } finally {
                try {
                    track.stop()
                } catch (_: Exception) {
                }
                track.release()
            }
        }, "SecureCall-AudioRX").apply { start() }
    }

    private fun sendKeepAlive(
        socket: DatagramSocket,
        remoteAddress: InetAddress,
        remotePort: Int,
        key: SecretKey,
        seq: Int
    ) {
        try {
            val buf = ByteBuffer.allocate(6).putShort(MAGIC_VOICE.toShort()).putInt(seq).array()
            val encrypted = SessionCrypto.encryptBytes(buf, key)
            socket.send(DatagramPacket(encrypted, encrypted.size, remoteAddress, remotePort))
        } catch (_: Exception) {
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted.set(muted)
    }

    fun setSpeakerEnabled(enabled: Boolean) {
        isSpeakerOn.set(enabled)
        configureAudioMode(inCall = isStreaming.get(), speaker = enabled)
    }

    fun stopCallAudio() {
        isStreaming.set(false)
        txThread?.interrupt()
        rxThread?.interrupt()
        txThread = null
        rxThread = null
        isMuted.set(false)
        isSpeakerOn.set(false)
        configureAudioMode(inCall = false, speaker = false)
    }

    fun startIncomingRingtone() {
        stopIncomingRingtone()
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ringtone = RingtoneManager.getRingtone(context.applicationContext, uri)?.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
            vibratePulse(true)
        } catch (_: Exception) {
        }
    }

    fun stopIncomingRingtone() {
        try {
            ringtone?.stop()
        } catch (_: Exception) {
        }
        ringtone = null
        vibratePulse(false)
    }

    @Suppress("DEPRECATION")
    private fun vibratePulse(start: Boolean) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (start) {
                val pattern = longArrayOf(0, 450, 550)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    vibrator.vibrate(pattern, 0)
                }
            } else {
                vibrator.cancel()
            }
        } catch (_: Exception) {
        }
    }

    @Suppress("DEPRECATION")
    private fun configureAudioMode(inCall: Boolean, speaker: Boolean) {
        try {
            if (inCall) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val targetType = if (speaker) {
                        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    } else {
                        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                    val devices = audioManager.availableCommunicationDevices
                    val device = devices.firstOrNull { it.type == targetType }
                    if (device != null) {
                        audioManager.setCommunicationDevice(device)
                    } else if (!speaker) {
                        audioManager.clearCommunicationDevice()
                    }
                } else {
                    audioManager.isSpeakerphoneOn = speaker
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                } else {
                    audioManager.isSpeakerphoneOn = false
                }
                audioManager.mode = AudioManager.MODE_NORMAL
            }
        } catch (_: Exception) {
        }
    }

    private fun attachAudioEffects(sessionId: Int) {
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                aec = AcousticEchoCanceler.create(sessionId)?.apply { enabled = true }
            }
            if (NoiseSuppressor.isAvailable()) {
                ns = NoiseSuppressor.create(sessionId)?.apply { enabled = true }
            }
            if (AutomaticGainControl.isAvailable()) {
                agc = AutomaticGainControl.create(sessionId)?.apply { enabled = true }
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseAudioEffects() {
        try { aec?.release() } catch (_: Exception) {}
        try { ns?.release() } catch (_: Exception) {}
        try { agc?.release() } catch (_: Exception) {}
        aec = null
        ns = null
        agc = null
    }

    private fun computeRmsNormalized(bytes: ByteArray, length: Int, offset: Int = 0): Float {
        if (length < 2) return 0f
        var sum = 0.0
        val count = length / 2
        var idx = offset
        for (i in 0 until count) {
            val lo = bytes[idx].toInt() and 0xFF
            val hi = bytes[idx + 1].toInt()
            val sample = (hi shl 8) or lo
            sum += sample * sample
            idx += 2
        }
        val rms = sqrt(sum / count)
        return (rms / 6500.0).toFloat().coerceIn(0f, 1f)
    }

    fun releaseAll() {
        stopCallAudio()
        stopIncomingRingtone()
        try {
            udpSocket?.close()
        } catch (_: Exception) {
        }
        udpSocket = null
        boundPort = 0
    }
}
