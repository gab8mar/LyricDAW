package com.lyricdaw.core.audio.importer

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class AudioImporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /**
     * Decodes any Android-supported audio URI (.mp3, .m4a, .aac, .wav, .ogg, .flac)
     * into a PCM 16-bit WAV file at [outputWavFile].
     */
    suspend fun importToWav(sourceUri: Uri, outputWavFile: File): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                outputWavFile.parentFile?.mkdirs()

                val extractor = MediaExtractor()
                var codec: MediaCodec? = null
                var totalDataBytes = 0L
                var sampleRate = 48_000
                var channelCount = 1
                var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

                try {
                    extractor.setDataSource(context, sourceUri, null)
                    val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { idx ->
                        val mime = extractor.getTrackFormat(idx).getString(MediaFormat.KEY_MIME)
                        mime?.startsWith("audio/") == true
                    } ?: throw IllegalArgumentException("El archivo no contiene pista de audio")

                    extractor.selectTrack(audioTrackIndex)
                    val inputFormat = extractor.getTrackFormat(audioTrackIndex)
                    val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                        ?: throw IllegalArgumentException("Formato de audio desconocido")

                    if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            .coerceIn(1, 2)
                    }

                    codec = MediaCodec.createDecoderByType(mime).apply {
                        configure(inputFormat, null, null, 0)
                        start()
                    }

                    BufferedOutputStream(FileOutputStream(outputWavFile)).use { out ->
                        // Placeholder 44-byte WAV header
                        out.write(ByteArray(44))

                        val bufferInfo = MediaCodec.BufferInfo()
                        var inputDone = false
                        var outputDone = false
                        val timeoutUs = 10_000L

                        while (!outputDone) {
                            if (!inputDone) {
                                val inIdx = codec.dequeueInputBuffer(timeoutUs)
                                if (inIdx >= 0) {
                                    val inBuf = codec.getInputBuffer(inIdx)
                                    val sampleSize = if (inBuf != null) {
                                        extractor.readSampleData(inBuf, 0)
                                    } else {
                                        -1
                                    }
                                    if (sampleSize < 0) {
                                        codec.queueInputBuffer(
                                            inIdx,
                                            0,
                                            0,
                                            0L,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                        )
                                        inputDone = true
                                    } else {
                                        codec.queueInputBuffer(
                                            inIdx,
                                            0,
                                            sampleSize,
                                            extractor.sampleTime,
                                            0
                                        )
                                        extractor.advance()
                                    }
                                }
                            }

                            val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                            when {
                                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                    val outFormat = codec.outputFormat
                                    if (outFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                        sampleRate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                    }
                                    if (outFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                        channelCount = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                            .coerceIn(1, 2)
                                    }
                                    if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                        pcmEncoding = outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                    }
                                }

                                outIdx >= 0 -> {
                                    val outBuf = codec.getOutputBuffer(outIdx)
                                    if (outBuf != null && bufferInfo.size > 0) {
                                        outBuf.position(bufferInfo.offset)
                                        outBuf.limit(bufferInfo.offset + bufferInfo.size)

                                        val chunkBytes = ByteArray(bufferInfo.size)
                                        outBuf.get(chunkBytes)

                                        val pcm16Bytes = if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                            floatPcmToInt16Le(chunkBytes)
                                        } else {
                                            chunkBytes
                                        }
                                        out.write(pcm16Bytes)
                                        totalDataBytes += pcm16Bytes.size
                                    }
                                    codec.releaseOutputBuffer(outIdx, false)
                                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                        outputDone = true
                                    }
                                }
                            }
                        }
                        out.flush()
                    }

                    check(totalDataBytes > 0L) { "No se decodificaron muestras de audio" }
                    writeWavHeader(outputWavFile, sampleRate, channelCount, totalDataBytes)
                } finally {
                    runCatching { codec?.stop() }
                    runCatching { codec?.release() }
                    runCatching { extractor.release() }
                }
            }.onFailure {
                outputWavFile.delete()
            }
        }

    private fun floatPcmToInt16Le(floatBytes: ByteArray): ByteArray {
        val numSamples = floatBytes.size / 4
        val inBuf = ByteBuffer.wrap(floatBytes).order(ByteOrder.LITTLE_ENDIAN)
        val outBuf = ByteBuffer.allocate(numSamples * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until numSamples) {
            val sample = inBuf.getFloat().coerceIn(-1f, 1f)
            val int16 = (sample * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
            outBuf.putShort(int16)
        }
        return outBuf.array()
    }

    private fun writeWavHeader(
        wavFile: File,
        sampleRate: Int,
        channels: Int,
        dataBytes: Long
    ) {
        val byteRate = sampleRate.toLong() * channels * 2L
        val blockAlign = (channels * 2).toShort()
        val riffSize = (36L + dataBytes).coerceAtMost(UInt.MAX_VALUE.toLong()).toInt()
        val dataSize = dataBytes.coerceAtMost(UInt.MAX_VALUE.toLong()).toInt()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(riffSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort(blockAlign)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        RandomAccessFile(wavFile, "rw").use { raf ->
            raf.seek(0L)
            raf.write(header)
        }
    }
}
