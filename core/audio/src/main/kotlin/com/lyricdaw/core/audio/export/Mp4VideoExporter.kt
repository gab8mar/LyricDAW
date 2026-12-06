package com.lyricdaw.core.audio.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.view.Surface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min

@Singleton
class Mp4VideoExporter @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private data class WavHeaderInfo(
        val sampleRate: Int,
        val channels: Int,
        val dataOffset: Int,
        val dataBytes: Int,
        val durationUs: Long
    )

    suspend fun exportAudioWithImageToMp4(
        wavFile: File,
        imageUri: Uri?,
        titleOverlay: String,
        outputMp4File: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val wavInfo = parseWavHeader(wavFile)
                ?: throw IllegalArgumentException("Archivo WAV inválido para exportar MP4")

            outputMp4File.parentFile?.mkdirs()
            val coverBitmap = loadOrGenerateCoverBitmap(imageUri, titleOverlay)

            var videoCodec: MediaCodec? = null
            var audioCodec: MediaCodec? = null
            var inputSurface: Surface? = null
            var muxer: MediaMuxer? = null

            try {
                val videoFormat = MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC,
                    VIDEO_WIDTH,
                    VIDEO_HEIGHT
                ).apply {
                    setInteger(
                        MediaFormat.KEY_COLOR_FORMAT,
                        MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, VIDEO_BITRATE)
                    setInteger(MediaFormat.KEY_FRAME_RATE, VIDEO_FPS)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }

                videoCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                    configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                }
                inputSurface = videoCodec.createInputSurface()
                videoCodec.start()

                val audioFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    wavInfo.sampleRate,
                    wavInfo.channels
                ).apply {
                    setInteger(
                        MediaFormat.KEY_AAC_PROFILE,
                        MediaCodecInfo.CodecProfileLevel.AACObjectLC
                    )
                    setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BITRATE)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
                }

                audioCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                    configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    start()
                }

                muxer = MediaMuxer(
                    outputMp4File.absolutePath,
                    MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
                )

                val frameIntervalUs = 1_000_000L / VIDEO_FPS
                val totalVideoFrames = max(2L, (wavInfo.durationUs / frameIntervalUs) + 1L)
                var nextVideoFrame = 0L

                val videoInfo = MediaCodec.BufferInfo()
                val audioInfo = MediaCodec.BufferInfo()
                var videoTrackIdx = -1
                var audioTrackIdx = -1
                var muxerStarted = false

                var videoInputDone = false
                var videoOutputDone = false
                var audioInputDone = false
                var audioOutputDone = false

                val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
                val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

                val bytesPerSec = wavInfo.sampleRate.toLong() * wavInfo.channels * 2L
                var bytesFed = 0L

                RandomAccessFile(wavFile, "r").use { raf ->
                    raf.seek(wavInfo.dataOffset.toLong())
                    val pcmReadBuf = ByteArray(4096)

                    while (!videoOutputDone || !audioOutputDone) {
                        // Feed video frame step by step
                        if (!videoInputDone && (muxerStarted || nextVideoFrame == 0L)) {
                            if (nextVideoFrame < totalVideoFrames) {
                                drawBitmapToSurface(inputSurface, coverBitmap)
                                nextVideoFrame++
                            } else {
                                videoCodec.signalEndOfInputStream()
                                videoInputDone = true
                            }
                        }

                        // Drain video encoder
                        if (!videoOutputDone) {
                            val vOutIdx = videoCodec.dequeueOutputBuffer(videoInfo, TIMEOUT_US)
                            when {
                                vOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                    videoTrackIdx = muxer.addTrack(videoCodec.outputFormat)
                                    if (audioTrackIdx >= 0 && !muxerStarted) {
                                        muxer.start()
                                        muxerStarted = true
                                        flushPending(muxer, videoTrackIdx, pendingVideoSamples)
                                        flushPending(muxer, audioTrackIdx, pendingAudioSamples)
                                    }
                                }

                                vOutIdx >= 0 -> {
                                    val encodedBuf = videoCodec.getOutputBuffer(vOutIdx)
                                    val isConfig = (videoInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                                    if (encodedBuf != null && videoInfo.size > 0 && !isConfig) {
                                        encodedBuf.position(videoInfo.offset)
                                        encodedBuf.limit(videoInfo.offset + videoInfo.size)
                                        if (muxerStarted) {
                                            muxer.writeSampleData(videoTrackIdx, encodedBuf, videoInfo)
                                        } else {
                                            val copy = ByteArray(videoInfo.size)
                                            encodedBuf.get(copy)
                                            pendingVideoSamples += copy to copyBufferInfo(videoInfo)
                                        }
                                    }
                                    videoCodec.releaseOutputBuffer(vOutIdx, false)
                                    if ((videoInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                        videoOutputDone = true
                                    }
                                }
                            }
                        }

                        // Feed audio encoder
                        if (!audioInputDone) {
                            val aInIdx = audioCodec.dequeueInputBuffer(TIMEOUT_US)
                            if (aInIdx >= 0) {
                                val inBuf = audioCodec.getInputBuffer(aInIdx)
                                val remaining = (wavInfo.dataBytes.toLong() - bytesFed).coerceAtLeast(0L)
                                if (remaining <= 0L || inBuf == null) {
                                    val eosPts = (bytesFed * 1_000_000L) / max(1L, bytesPerSec)
                                    audioCodec.queueInputBuffer(
                                        aInIdx,
                                        0,
                                        0,
                                        eosPts,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    audioInputDone = true
                                } else {
                                    val toRead = min(min(pcmReadBuf.size, inBuf.remaining()).toLong(), remaining).toInt()
                                    val read = raf.read(pcmReadBuf, 0, toRead)
                                    if (read <= 0) {
                                        val eosPts = (bytesFed * 1_000_000L) / max(1L, bytesPerSec)
                                        audioCodec.queueInputBuffer(
                                            aInIdx,
                                            0,
                                            0,
                                            eosPts,
                                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                        )
                                        audioInputDone = true
                                    } else {
                                        val ptsUs = (bytesFed * 1_000_000L) / max(1L, bytesPerSec)
                                        inBuf.clear()
                                        inBuf.put(pcmReadBuf, 0, read)
                                        audioCodec.queueInputBuffer(aInIdx, 0, read, ptsUs, 0)
                                        bytesFed += read.toLong()
                                    }
                                }
                            }
                        }

                        // Drain audio encoder
                        if (!audioOutputDone) {
                            val aOutIdx = audioCodec.dequeueOutputBuffer(audioInfo, TIMEOUT_US)
                            when {
                                aOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                    audioTrackIdx = muxer.addTrack(audioCodec.outputFormat)
                                    if (videoTrackIdx >= 0 && !muxerStarted) {
                                        muxer.start()
                                        muxerStarted = true
                                        flushPending(muxer, videoTrackIdx, pendingVideoSamples)
                                        flushPending(muxer, audioTrackIdx, pendingAudioSamples)
                                    }
                                }

                                aOutIdx >= 0 -> {
                                    val encodedBuf = audioCodec.getOutputBuffer(aOutIdx)
                                    val isConfig = (audioInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                                    if (encodedBuf != null && audioInfo.size > 0 && !isConfig) {
                                        encodedBuf.position(audioInfo.offset)
                                        encodedBuf.limit(audioInfo.offset + audioInfo.size)
                                        if (muxerStarted) {
                                            muxer.writeSampleData(audioTrackIdx, encodedBuf, audioInfo)
                                        } else {
                                            val copy = ByteArray(audioInfo.size)
                                            encodedBuf.get(copy)
                                            pendingAudioSamples += copy to copyBufferInfo(audioInfo)
                                        }
                                    }
                                    audioCodec.releaseOutputBuffer(aOutIdx, false)
                                    if ((audioInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                        audioOutputDone = true
                                    }
                                }
                            }
                        }
                    }
                }
            } finally {
                coverBitmap.recycle()
                runCatching { videoCodec?.stop() }
                runCatching { videoCodec?.release() }
                runCatching { audioCodec?.stop() }
                runCatching { audioCodec?.release() }
                runCatching { inputSurface?.release() }
                runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
            }
        }.onFailure {
            outputMp4File.delete()
        }
    }

    private fun flushPending(
        muxer: MediaMuxer,
        trackIdx: Int,
        pending: MutableList<Pair<ByteArray, MediaCodec.BufferInfo>>
    ) {
        for ((data, info) in pending) {
            val buf = ByteBuffer.wrap(data)
            muxer.writeSampleData(trackIdx, buf, info)
        }
        pending.clear()
    }

    private fun copyBufferInfo(src: MediaCodec.BufferInfo): MediaCodec.BufferInfo =
        MediaCodec.BufferInfo().apply {
            set(0, src.size, src.presentationTimeUs, src.flags)
        }

    private fun drawBitmapToSurface(surface: Surface, bitmap: Bitmap) {
        val canvas: Canvas = surface.lockCanvas(null)
        try {
            canvas.drawBitmap(bitmap, 0f, 0f, null)
        } finally {
            surface.unlockCanvasAndPost(canvas)
        }
    }

    private fun loadOrGenerateCoverBitmap(imageUri: Uri?, titleOverlay: String): Bitmap {
        val result = Bitmap.createBitmap(VIDEO_WIDTH, VIDEO_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        val decoded = imageUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
        }

        if (decoded != null) {
            try {
                val srcAspect = decoded.width.toFloat() / max(1, decoded.height).toFloat()
                val dstAspect = VIDEO_WIDTH.toFloat() / VIDEO_HEIGHT.toFloat()
                val srcRect = if (srcAspect > dstAspect) {
                    val cropW = (decoded.height * dstAspect).toInt()
                    val left = (decoded.width - cropW) / 2
                    Rect(left, 0, left + cropW, decoded.height)
                } else {
                    val cropH = (decoded.width / dstAspect).toInt()
                    val top = (decoded.height - cropH) / 2
                    Rect(0, top, decoded.width, top + cropH)
                }
                canvas.drawBitmap(
                    decoded,
                    srcRect,
                    Rect(0, 0, VIDEO_WIDTH, VIDEO_HEIGHT),
                    Paint(Paint.FILTER_BITMAP_FLAG)
                )
            } finally {
                decoded.recycle()
            }
        } else {
            val bgPaint = Paint().apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    VIDEO_WIDTH.toFloat(),
                    VIDEO_HEIGHT.toFloat(),
                    intArrayOf(
                        Color.rgb(15, 20, 25),
                        Color.rgb(2, 102, 136),
                        Color.rgb(18, 28, 38)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, VIDEO_WIDTH.toFloat(), VIDEO_HEIGHT.toFloat(), bgPaint)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 64f
                textAlign = Paint.Align.CENTER
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(125, 211, 252)
                textSize = 30f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(titleOverlay.ifBlank { "LyricDAW" }, VIDEO_WIDTH / 2f, VIDEO_HEIGHT / 2f, titlePaint)
            canvas.drawText("Creado con LyricDAW", VIDEO_WIDTH / 2f, VIDEO_HEIGHT / 2f + 56f, subtitlePaint)
        }
        return result
    }

    private fun parseWavHeader(file: File): WavHeaderInfo? {
        if (!file.exists() || file.length() < 44L) return null
        val header = ByteArray(44)
        RandomAccessFile(file, "r").use { raf ->
            if (raf.read(header) != 44) return null
        }
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val channels = bb.getShort(22).toInt() and 0xFFFF
        val sampleRate = bb.getInt(24)
        val dataBytes = bb.getInt(40)
        if (sampleRate <= 0 || (channels != 1 && channels != 2) || dataBytes <= 0) return null
        val bytesPerSec = sampleRate.toLong() * channels * 2L
        val durationUs = (dataBytes.toLong() * 1_000_000L) / max(1L, bytesPerSec)
        return WavHeaderInfo(
            sampleRate = sampleRate,
            channels = channels,
            dataOffset = 44,
            dataBytes = dataBytes,
            durationUs = durationUs
        )
    }

    companion object {
        private const val VIDEO_WIDTH = 1280
        private const val VIDEO_HEIGHT = 720
        private const val VIDEO_FPS = 2
        private const val VIDEO_BITRATE = 1_500_000
        private const val AUDIO_BITRATE = 192_000
        private const val TIMEOUT_US = 10_000L
    }
}
