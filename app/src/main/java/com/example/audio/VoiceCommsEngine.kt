package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.abs

private const val TAG = "VoiceCommsEngine"
private const val SAMPLE_RATE = 8000
private const val MAX_CLIP_MS = 6500L

/**
 * Real-time Push-to-Talk voice comms engine using Android AudioRecord + AudioTrack
 * with 4-bit IMA-ADPCM compression (4 KB/sec) so voice bursts travel cleanly over Firestore.
 */
class VoiceCommsEngine(private val context: Context) {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _micAmplitude = MutableStateFlow(0f)
    val micAmplitude: StateFlow<Float> = _micAmplitude.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _activeSpeaker = MutableStateFlow<String?>(null)
    val activeSpeaker: StateFlow<String?> = _activeSpeaker.asStateFlow()

    private var recordJob: Job? = null
    private var recordStartMs: Long = 0L
    private val recordedPcm = ByteArrayOutputStream()
    private val playedPacketIds = LinkedHashSet<String>()

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun startRecording(): Boolean {
        if (!hasMicPermission() || _isRecording.value) return false
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing RECORD_AUDIO permission", e)
            return false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AudioRecord", e)
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        synchronized(recordedPcm) {
            recordedPcm.reset()
        }
        recordStartMs = System.currentTimeMillis()
        _isRecording.value = true

        recordJob = engineScope.launch {
            val buffer = ShortArray(512)
            try {
                recorder.startRecording()
                while (isActive && _isRecording.value) {
                    val elapsed = System.currentTimeMillis() - recordStartMs
                    if (elapsed >= MAX_CLIP_MS) break

                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var peak = 0
                        val byteBuf = ByteArray(read * 2)
                        for (i in 0 until read) {
                            val s = buffer[i]
                            val a = abs(s.toInt())
                            if (a > peak) peak = a
                            byteBuf[i * 2] = (s.toInt() and 0xFF).toByte()
                            byteBuf[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                        }
                        _micAmplitude.value = (peak / 18000f).coerceIn(0f, 1f)
                        synchronized(recordedPcm) {
                            recordedPcm.write(byteBuf)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord loop failed", e)
            } finally {
                try {
                    if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        recorder.stop()
                    }
                } catch (_: Exception) {
                }
                recorder.release()
                _micAmplitude.value = 0f
            }
        }
        return true
    }

    /**
     * Stops recording and returns Pair(base64Adpcm, durationMs) or null if too short.
     */
    suspend fun stopRecordingAndEncode(): Pair<String, Long>? {
        if (!_isRecording.value) return null
        _isRecording.value = false
        recordJob?.join()
        recordJob = null

        val rawBytes: ByteArray = synchronized(recordedPcm) {
            recordedPcm.toByteArray()
        }
        val durationMs = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(150L)
        if (rawBytes.size < 1600) {
            return null // Too short (< 100ms)
        }

        val sampleCount = rawBytes.size / 2
        val pcm = ShortArray(sampleCount)
        for (i in 0 until sampleCount) {
            val lo = rawBytes[i * 2].toInt() and 0xFF
            val hi = rawBytes[i * 2 + 1].toInt()
            pcm[i] = ((hi shl 8) or lo).toShort()
        }
        val compressed = encodeImaAdpcm(pcm)
        val base64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
        return base64 to durationMs
    }

    fun markExistingPacketsAsSeen(packetIds: List<String>) {
        synchronized(playedPacketIds) {
            playedPacketIds.addAll(packetIds)
            while (playedPacketIds.size > 100) {
                playedPacketIds.remove(playedPacketIds.first())
            }
        }
    }

    fun playIncomingIfNew(
        packetId: String,
        senderName: String,
        audioBase64: String,
        sampleRate: Int
    ) {
        val isNew = synchronized(playedPacketIds) {
            if (packetId in playedPacketIds) false
            else {
                playedPacketIds.add(packetId)
                while (playedPacketIds.size > 100) {
                    playedPacketIds.remove(playedPacketIds.first())
                }
                true
            }
        }
        if (!isNew || _isMuted.value || audioBase64.isBlank()) return

        engineScope.launch {
            var track: AudioTrack? = null
            try {
                val compressed = Base64.decode(audioBase64, Base64.NO_WRAP)
                val pcm = decodeImaAdpcm(compressed)
                if (pcm.isEmpty()) return@launch

                _activeSpeaker.value = senderName
                val rate = sampleRate.coerceIn(4000, 48000)
                val minBuf = AudioTrack.getMinBufferSize(
                    rate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(pcm.size * 2)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(rate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (pcm.size * 1000L / rate) + 120L
                kotlinx.coroutines.delay(sleepMs)
            } catch (e: Exception) {
                Log.e(TAG, "Failed playing incoming voice packet", e)
            } finally {
                try {
                    track?.stop()
                } catch (_: Exception) {
                }
                track?.release()
                if (_activeSpeaker.value == senderName) {
                    _activeSpeaker.value = null
                }
            }
        }
    }

    fun release() {
        _isRecording.value = false
        recordJob?.cancel()
        engineScope.cancel()
    }

    // 4-bit IMA ADPCM codec (~4:1 compression, crisp voice intelligibility)
    private fun encodeImaAdpcm(pcm: ShortArray): ByteArray {
        val out = ByteArray((pcm.size + 1) / 2 + 4)
        var predictor = pcm[0].toInt()
        var stepIndex = 0
        out[0] = (predictor and 0xFF).toByte()
        out[1] = ((predictor shr 8) and 0xFF).toByte()
        out[2] = stepIndex.toByte()
        out[3] = 0

        var outIdx = 4
        var highNibble = false
        var currentByte = 0

        for (i in 1 until pcm.size) {
            val sample = pcm[i].toInt()
            var diff = sample - predictor
            var sign = 0
            if (diff < 0) {
                sign = 8
                diff = -diff
            }
            val step = STEP_TABLE[stepIndex]
            var delta = 0
            var vpdiff = step shr 3
            if (diff >= step) {
                delta = 4
                diff -= step
                vpdiff += step
            }
            val step2 = step shr 1
            if (diff >= step2) {
                delta = delta or 2
                diff -= step2
                vpdiff += step2
            }
            val step4 = step shr 2
            if (diff >= step4) {
                delta = delta or 1
                vpdiff += step4
            }
            if (sign != 0) predictor -= vpdiff else predictor += vpdiff
            predictor = predictor.coerceIn(-32768, 32767)
            val nibble = delta or sign
            stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, 88)

            if (!highNibble) {
                currentByte = nibble and 0x0F
                highNibble = true
            } else {
                out[outIdx++] = (currentByte or ((nibble and 0x0F) shl 4)).toByte()
                highNibble = false
            }
        }
        if (highNibble && outIdx < out.size) {
            out[outIdx] = currentByte.toByte()
        }
        return out
    }

    private fun decodeImaAdpcm(data: ByteArray): ShortArray {
        if (data.size < 5) return ShortArray(0)
        var predictor = ((data[1].toInt() shl 8) or (data[0].toInt() and 0xFF)).toShort().toInt()
        var stepIndex = (data[2].toInt() and 0xFF).coerceIn(0, 88)

        val nibbleCount = (data.size - 4) * 2
        val pcm = ShortArray(nibbleCount + 1)
        pcm[0] = predictor.toShort()
        var pcmIdx = 1

        for (i in 4 until data.size) {
            val b = data[i].toInt() and 0xFF
            for (shift in intArrayOf(0, 4)) {
                if (pcmIdx >= pcm.size) break
                val nibble = (b ushr shift) and 0x0F
                val step = STEP_TABLE[stepIndex]
                var diff = step shr 3
                if ((nibble and 4) != 0) diff += step
                if ((nibble and 2) != 0) diff += step shr 1
                if ((nibble and 1) != 0) diff += step shr 2
                if ((nibble and 8) != 0) predictor -= diff else predictor += diff
                predictor = predictor.coerceIn(-32768, 32767)
                stepIndex = (stepIndex + INDEX_TABLE[nibble]).coerceIn(0, 88)
                pcm[pcmIdx++] = predictor.toShort()
            }
        }
        return pcm
    }

    private companion object {
        val INDEX_TABLE = intArrayOf(
            -1, -1, -1, -1, 2, 4, 6, 8,
            -1, -1, -1, -1, 2, 4, 6, 8
        )
        val STEP_TABLE = intArrayOf(
            7, 8, 9, 10, 11, 12, 13, 14, 16, 17, 19, 21, 23, 25, 28, 31,
            34, 37, 41, 45, 50, 55, 60, 66, 73, 80, 88, 97, 107, 118, 130, 143,
            157, 173, 190, 209, 230, 253, 279, 307, 337, 371, 408, 449, 494, 544, 598, 658,
            724, 796, 876, 963, 1060, 1166, 1282, 1411, 1552, 1707, 1878, 2066, 2272, 2499, 2749, 3024,
            3327, 3660, 4026, 4428, 4871, 5358, 5894, 6484, 7132, 7845, 8630, 9493, 10442, 11487, 12635, 13899,
            15289, 16818, 18500, 20350, 22385, 24623, 27086, 29794, 32767
        )
    }
}
