package com.lyricdaw.core.audio.export

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tanh

data class MixTrackInput(
    val wavFile: File,
    val startOffsetMs: Long = 0L,
    val volumeDb: Float = 0f,
    val pan: Float = 0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val noiseReducerEnabled: Boolean = true,
    val noiseReducerThresholdDb: Float = -38f
)

object OfflineWavMixer {

    internal data class ParsedWav(
        val sampleRate: Int,
        val channels: Int,
        val samples: ShortArray
    ) {
        val numFrames: Int
            get() = samples.size / channels
    }

    suspend fun bounceToWav(
        tracks: List<MixTrackInput>,
        outputWavFile: File,
        targetSampleRate: Int = 48_000
    ): Result<Long> = withContext(Dispatchers.IO) {
        runCatching {
            val anySolo = tracks.any { it.isSolo }
            val audibleTracks = tracks.filter { track ->
                !track.isMuted && (!anySolo || track.isSolo) && track.wavFile.exists()
            }
            require(audibleTracks.isNotEmpty()) {
                "No hay pistas audibles para exportar"
            }

            val loaded = audibleTracks.mapNotNull { input ->
                val parsed = readWavPcm16(input.wavFile) ?: return@mapNotNull null
                val resampled = if (parsed.sampleRate != targetSampleRate) {
                    resampleLinear(parsed, targetSampleRate)
                } else {
                    parsed
                }
                input to resampled
            }
            require(loaded.isNotEmpty()) {
                "No se pudieron leer las pistas WAV"
            }

            val totalFrames = loaded.maxOf { (input, wav) ->
                val offsetFrames = ((input.startOffsetMs.coerceAtLeast(0L) * targetSampleRate) / 1000L).toInt()
                offsetFrames + wav.numFrames
            }.coerceAtLeast(1)

            val mixL = FloatArray(totalFrames)
            val mixR = FloatArray(totalFrames)

            for ((input, wav) in loaded) {
                val offsetFrames = ((input.startOffsetMs.coerceAtLeast(0L) * targetSampleRate) / 1000L).toInt()
                val gain = if (input.volumeDb <= -60f) 0f else 10.0.pow(input.volumeDb / 20.0).toFloat()
                val clampedPan = input.pan.coerceIn(-1f, 1f)
                val angle = ((clampedPan + 1f) * 0.5f * (PI / 2.0)).toFloat()
                val panL = cos(angle) * gain
                val panR = sin(angle) * gain

                val frames = wav.numFrames
                val gateThresh = 10.0.pow(input.noiseReducerThresholdDb.coerceIn(-60f, -15f) / 20.0).toFloat()
                var hpPrevX = 0f
                var hpPrevY = 0f
                var hpPrevXR = 0f
                var hpPrevYR = 0f
                var env = 0f
                var gateGain = 1f
                if (wav.channels == 1) {
                    for (i in 0 until frames) {
                        val dst = offsetFrames + i
                        if (dst in 0 until totalFrames) {
                            var s = wav.samples[i] / 32768f
                            if (input.noiseReducerEnabled) {
                                val hp = s - hpPrevX + 0.988f * hpPrevY
                                hpPrevX = s
                                hpPrevY = hp
                                val absS = kotlin.math.abs(hp)
                                env = if (absS > env) 0.9f * env + 0.1f * absS else 0.999f * env + 0.001f * absS
                                val target = if (env < gateThresh) 0.02f else 1f
                                gateGain = 0.995f * gateGain + 0.005f * target
                                s = hp * gateGain
                            }
                            mixL[dst] += s * panL
                            mixR[dst] += s * panR
                        }
                    }
                } else {
                    for (i in 0 until frames) {
                        val dst = offsetFrames + i
                        if (dst in 0 until totalFrames) {
                            var sL = wav.samples[i * 2] / 32768f
                            var sR = wav.samples[i * 2 + 1] / 32768f
                            if (input.noiseReducerEnabled) {
                                val hpL = sL - hpPrevX + 0.988f * hpPrevY
                                hpPrevX = sL
                                hpPrevY = hpL
                                val hpR = sR - hpPrevXR + 0.988f * hpPrevYR
                                hpPrevXR = sR
                                hpPrevYR = hpR
                                val absMax = max(kotlin.math.abs(hpL), kotlin.math.abs(hpR))
                                env = if (absMax > env) 0.9f * env + 0.1f * absMax else 0.999f * env + 0.001f * absMax
                                val target = if (env < gateThresh) 0.02f else 1f
                                gateGain = 0.995f * gateGain + 0.005f * target
                                sL = hpL * gateGain
                                sR = hpR * gateGain
                            }
                            mixL[dst] += sL * panL
                            mixR[dst] += sR * panR
                        }
                    }
                }
            }

            outputWavFile.parentFile?.mkdirs()
            writeStereoWavPcm16(outputWavFile, targetSampleRate, mixL, mixR)
            ((totalFrames.toLong() * 1000L) / targetSampleRate).coerceAtLeast(1L)
        }
    }

    internal fun readWavPcm16(file: File): ParsedWav? {
        if (!file.exists() || file.length() < 44L) return null
        val bytes = BufferedInputStream(FileInputStream(file)).use { it.readBytes() }
        if (bytes.size < 44) return null

        val header = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        if (header != "RIFF" || wave != "WAVE") return null

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 12
        var channels = 1
        var sampleRate = 48_000
        var bitsPerSample = 16
        var audioFormat = 1
        var foundFmt = false
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = bb.getInt(pos + 4)
            pos += 8
            if (chunkSize < 0 || pos + chunkSize > bytes.size) break

            when (chunkId) {
                "fmt " -> {
                    if (chunkSize < 16) return null
                    audioFormat = bb.getShort(pos).toInt() and 0xFFFF
                    channels = bb.getShort(pos + 2).toInt() and 0xFFFF
                    sampleRate = bb.getInt(pos + 4)
                    bitsPerSample = bb.getShort(pos + 14).toInt() and 0xFFFF
                    foundFmt = true
                }

                "data" -> {
                    dataOffset = pos
                    dataSize = chunkSize
                    break
                }
            }
            pos += chunkSize + (chunkSize and 1)
        }

        if (!foundFmt || dataOffset < 0 || audioFormat != 1 || bitsPerSample != 16 ||
            (channels != 1 && channels != 2) || sampleRate <= 0
        ) {
            return null
        }

        val sampleCount = dataSize / 2
        val samples = ShortArray(sampleCount)
        bb.position(dataOffset)
        bb.asShortBuffer().get(samples)
        return ParsedWav(sampleRate = sampleRate, channels = channels, samples = samples)
    }

    private fun resampleLinear(src: ParsedWav, targetRate: Int): ParsedWav {
        val srcFrames = src.numFrames
        if (srcFrames <= 0) return src.copy(sampleRate = targetRate)
        val ratio = targetRate.toDouble() / src.sampleRate.toDouble()
        val dstFrames = max(1, (srcFrames * ratio).roundToLong().toInt())
        val dst = ShortArray(dstFrames * src.channels)
        val step = src.sampleRate.toDouble() / targetRate.toDouble()

        for (i in 0 until dstFrames) {
            val srcPos = i * step
            val idx0 = min(srcPos.toInt(), srcFrames - 1)
            val idx1 = min(idx0 + 1, srcFrames - 1)
            val frac = (srcPos - idx0).toFloat()

            for (ch in 0 until src.channels) {
                val s0 = src.samples[idx0 * src.channels + ch].toFloat()
                val s1 = src.samples[idx1 * src.channels + ch].toFloat()
                val v = (s0 + frac * (s1 - s0)).roundToInt().coerceIn(-32768, 32767)
                dst[i * src.channels + ch] = v.toShort()
            }
        }
        return ParsedWav(sampleRate = targetRate, channels = src.channels, samples = dst)
    }

    private fun writeStereoWavPcm16(
        outFile: File,
        sampleRate: Int,
        mixL: FloatArray,
        mixR: FloatArray
    ) {
        val frames = mixL.size
        val dataBytes = frames.toLong() * 4L
        val byteRate = sampleRate * 4
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt((36L + dataBytes).toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(2)
            putInt(sampleRate)
            putInt(byteRate)
            putShort(4)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes.toInt())
        }.array()

        BufferedOutputStream(FileOutputStream(outFile)).use { out ->
            out.write(header)
            val chunkBuf = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until frames) {
                val l = (tanh(mixL[i].toDouble()) * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort()
                val r = (tanh(mixR[i].toDouble()) * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort()
                chunkBuf.putShort(l)
                chunkBuf.putShort(r)
                if (!chunkBuf.hasRemaining()) {
                    out.write(chunkBuf.array())
                    chunkBuf.clear()
                }
            }
            if (chunkBuf.position() > 0) {
                out.write(chunkBuf.array(), 0, chunkBuf.position())
            }
        }
    }
}
