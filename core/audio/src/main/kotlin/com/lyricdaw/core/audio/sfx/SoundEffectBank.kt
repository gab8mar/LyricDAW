package com.lyricdaw.core.audio.sfx

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffectPreset(
    val id: String,
    val displayName: String,
    val category: String,
    val durationMs: Int
) {
    CLAP("clap", "Aplauso / Clap", "Percusión", 350),
    SNAP("snap", "Chasquido / Snap", "Percusión", 250),
    BOOM_808("boom_808", "Impacto 808", "Bajo / Impacto", 1200),
    RISER("riser", "Subida / Riser", "Transición", 2000),
    WHOOSH("whoosh", "Whoosh", "Transición", 900),
    VINYL("vinyl", "Vinilo Lo-Fi (4s)", "Ambiente", 4000),
    RAIN("rain", "Lluvia suave (4s)", "Ambiente", 4000),
    CHIME("chime", "Campana / Chime", "Melódico", 1600),
    METRONOME("metronome", "Conteo 4 clics", "Ritmo", 2000),
    DROP_HORN("drop_horn", "Synth Drop", "Impacto", 1400)
}

object SoundEffectGenerator {

    suspend fun generateWav(
        preset: SoundEffectPreset,
        outputFile: File,
        sampleRate: Int = 48_000
    ): Result<File> = withContext(Dispatchers.Default) {
        runCatching {
            val totalFrames = ((preset.durationMs.toLong() * sampleRate) / 1000L).toInt().coerceAtLeast(1)
            val buffer = FloatArray(totalFrames)
            val rng = Random(preset.ordinal * 7919 + 42)

            when (preset) {
                SoundEffectPreset.CLAP -> synthesizeClap(buffer, sampleRate, rng)
                SoundEffectPreset.SNAP -> synthesizeSnap(buffer, sampleRate, rng)
                SoundEffectPreset.BOOM_808 -> synthesizeBoom808(buffer, sampleRate)
                SoundEffectPreset.RISER -> synthesizeRiser(buffer, sampleRate, rng)
                SoundEffectPreset.WHOOSH -> synthesizeWhoosh(buffer, sampleRate, rng)
                SoundEffectPreset.VINYL -> synthesizeVinyl(buffer, sampleRate, rng)
                SoundEffectPreset.RAIN -> synthesizeRain(buffer, sampleRate, rng)
                SoundEffectPreset.CHIME -> synthesizeChime(buffer, sampleRate)
                SoundEffectPreset.METRONOME -> synthesizeMetronome(buffer, sampleRate)
                SoundEffectPreset.DROP_HORN -> synthesizeDropHorn(buffer, sampleRate)
            }

            normalize(buffer, targetPeak = 0.88f)
            outputFile.parentFile?.mkdirs()
            writeMonoWavPcm16(outputFile, sampleRate, buffer)
            outputFile
        }
    }

    private fun synthesizeClap(buf: FloatArray, sr: Int, rng: Random) {
        val bursts = listOf(0.0f, 0.011f, 0.023f)
        var lp = 0f
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val noise = rng.nextFloat() * 2f - 1f
            lp = 0.65f * lp + 0.35f * noise
            val hp = noise - lp
            var env = 0f
            for (b in bursts) {
                if (t >= b) {
                    env += exp(-(t - b) * 45f) * 0.4f
                }
            }
            if (t >= 0.030f) {
                env += exp(-(t - 0.030f) * 14f) * 0.65f
            }
            buf[i] = hp * env
        }
    }

    private fun synthesizeSnap(buf: FloatArray, sr: Int, rng: Random) {
        var phase = 0.0
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val freq = 1800.0 * exp(-t * 18.0) + 450.0
            phase += 2.0 * PI * freq / sr
            val tone = sin(phase).toFloat() * exp(-t * 36f)
            val click = (rng.nextFloat() * 2f - 1f) * exp(-t * 95f)
            buf[i] = tone * 0.7f + click * 0.5f
        }
    }

    private fun synthesizeBoom808(buf: FloatArray, sr: Int) {
        var phase = 0.0
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val freq = 140.0 * exp(-t * 14.0) + 45.0
            phase += 2.0 * PI * freq / sr
            val env = exp(-t * 2.8f) * (1f - exp(-t * 220f))
            val sub = sin(phase).toFloat()
            val harm = sin(phase * 2.0).toFloat() * 0.18f * exp(-t * 9f)
            buf[i] = (sub + harm) * env
        }
    }

    private fun synthesizeRiser(buf: FloatArray, sr: Int, rng: Random) {
        val totalSec = buf.size.toFloat() / sr
        var phase = 0.0
        var lp = 0f
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val p = (t / totalSec).coerceIn(0f, 1f)
            val freq = 180.0 * (2.0.pow(p * 3.5))
            phase += 2.0 * PI * freq / sr
            val noise = rng.nextFloat() * 2f - 1f
            lp = (1f - p * 0.6f) * lp + (p * 0.6f) * noise
            val env = p.pow(1.6f) * (1f - exp(-(totalSec - t) * 28f))
            buf[i] = (sin(phase).toFloat() * 0.5f + (noise - lp) * 0.5f) * env
        }
    }

    private fun synthesizeWhoosh(buf: FloatArray, sr: Int, rng: Random) {
        val totalSec = buf.size.toFloat() / sr
        var lp = 0f
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val norm = (t / totalSec).coerceIn(0f, 1f)
            val env = sin(PI * norm).toFloat().pow(1.4f)
            val noise = rng.nextFloat() * 2f - 1f
            val alpha = 0.05f + 0.45f * env
            lp += alpha * (noise - lp)
            buf[i] = lp * env
        }
    }

    private fun synthesizeVinyl(buf: FloatArray, sr: Int, rng: Random) {
        var lp = 0f
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val fade = (t / 0.15f).coerceIn(0f, 1f) * ((buf.size - i).toFloat() / (sr * 0.15f)).coerceIn(0f, 1f)
            val hiss = (rng.nextFloat() * 2f - 1f) * 0.08f
            lp = 0.85f * lp + 0.15f * hiss
            val crackle = if (rng.nextFloat() < 0.0025f) (rng.nextFloat() * 2f - 1f) * 0.6f else 0f
            buf[i] = (lp + crackle) * fade
        }
    }

    private fun synthesizeRain(buf: FloatArray, sr: Int, rng: Random) {
        var lp1 = 0f
        var lp2 = 0f
        for (i in buf.indices) {
            val fade = (i.toFloat() / (sr * 0.2f)).coerceIn(0f, 1f) *
                ((buf.size - i).toFloat() / (sr * 0.25f)).coerceIn(0f, 1f)
            val white = rng.nextFloat() * 2f - 1f
            lp1 = 0.90f * lp1 + 0.10f * white
            lp2 = 0.96f * lp2 + 0.04f * lp1
            val droplet = if (rng.nextFloat() < 0.0018f) (rng.nextFloat() * 2f - 1f) * 0.35f else 0f
            buf[i] = (lp1 - lp2 * 0.5f + droplet) * fade
        }
    }

    private fun synthesizeChime(buf: FloatArray, sr: Int) {
        val partials = listOf(880.0 to 1.0f, 1320.0 to 0.55f, 1760.0 to 0.35f, 2640.0 to 0.18f)
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            var sample = 0f
            for ((idx, pair) in partials.withIndex()) {
                val (freq, amp) = pair
                val decay = exp(-t * (2.2f + idx * 1.1f))
                sample += sin(2.0 * PI * freq * t).toFloat() * amp * decay
            }
            buf[i] = sample * (1f - exp(-t * 180f))
        }
    }

    private fun synthesizeMetronome(buf: FloatArray, sr: Int) {
        val stepFrames = sr / 2 // 4 clicks across 2000ms (120 BPM)
        for (clickIdx in 0 until 4) {
            val start = clickIdx * stepFrames
            val freq = if (clickIdx == 0) 1500.0 else 1000.0
            val len = minOf(sr / 20, buf.size - start)
            for (j in 0 until len) {
                val t = j.toFloat() / sr
                buf[start + j] += sin(2.0 * PI * freq * t).toFloat() * exp(-t * 85f)
            }
        }
    }

    private fun synthesizeDropHorn(buf: FloatArray, sr: Int) {
        var p1 = 0.0
        var p2 = 0.0
        for (i in buf.indices) {
            val t = i.toFloat() / sr
            val freq = 220.0 * exp(-t * 1.4f) + 55.0
            p1 += 2.0 * PI * freq / sr
            p2 += 2.0 * PI * (freq * 1.015) / sr
            val s1 = sin(p1).toFloat() + 0.4f * sin(p1 * 2.0).toFloat()
            val s2 = sin(p2).toFloat() + 0.4f * sin(p2 * 2.0).toFloat()
            val env = exp(-t * 2.2f) * (1f - exp(-t * 120f))
            buf[i] = 0.5f * (s1 + s2) * env
        }
    }

    private fun normalize(buf: FloatArray, targetPeak: Float) {
        var maxAbs = 0f
        for (s in buf) {
            val a = kotlin.math.abs(s)
            if (a > maxAbs) maxAbs = a
        }
        if (maxAbs > 1e-6f) {
            val scale = targetPeak / maxAbs
            for (i in buf.indices) {
                buf[i] *= scale
            }
        }
    }

    private fun writeMonoWavPcm16(outFile: File, sampleRate: Int, samples: FloatArray) {
        val dataBytes = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        BufferedOutputStream(FileOutputStream(outFile)).use { out ->
            out.write(header)
            val pcm = ByteBuffer.allocate(4096 * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (s in samples) {
                val clamped = (s.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
                pcm.putShort(clamped)
                if (!pcm.hasRemaining()) {
                    out.write(pcm.array())
                    pcm.clear()
                }
            }
            if (pcm.position() > 0) {
                out.write(pcm.array(), 0, pcm.position())
            }
        }
    }
}
