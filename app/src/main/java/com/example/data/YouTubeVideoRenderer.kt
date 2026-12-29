package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.core.content.res.ResourcesCompat
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "YouTubeVideoRenderer"

data class RenderedBundle(
    val format: YouTubeFormat,
    val mp4File: File,
    val srtFile: File,
    val vttFile: File,
    val metadataFile: File,
    val mediaStoreUri: Uri?,
    val width: Int,
    val height: Int,
    val durationMs: Long
)

class YouTubeVideoRenderer(private val context: Context) {

    suspend fun renderFormat(
        short: ShortProject,
        format: YouTubeFormat,
        channelHandle: String,
        voiceoverFile: File?,
        workspace: ProjectWorkspaceData? = null,
        qualityPreset: ExportQualityPreset = ExportQualityPreset.RES_1080P,
        fpsPreset: ExportFpsPreset = ExportFpsPreset.FPS_30,
        onProgress: (Float) -> Unit = {}
    ): Result<RenderedBundle> = withContext(Dispatchers.Default) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeBase = short.title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(28)
                .ifBlank { "news_short" }
            val stamp = System.currentTimeMillis()
            val mp4File = File(exportDir, "${safeBase}_${format.fileSuffix}_$stamp.mp4")
            val srtFile = File(exportDir, "${safeBase}_${format.fileSuffix}_$stamp.srt")
            val vttFile = File(exportDir, "${safeBase}_${format.fileSuffix}_$stamp.vtt")
            val metaFile = File(exportDir, "${safeBase}_youtube_metadata.txt")

            // Always generate SRT, VTT, and metadata files
            srtFile.writeText(buildSrt(short.captions))
            vttFile.writeText(buildVtt(short.captions))
            metaFile.writeText(buildMetadataText(short))

            val (renderW, renderH) = resolveRenderSize(format, qualityPreset)
            val fps = fpsPreset.fps.coerceIn(24, 60)
            val baseDurationMs = maxOf(
                short.audioDurationMs.coerceIn(6_000L, 960_000L),
                short.captions.lastOrNull()?.endMs?.coerceIn(6_000L, 960_000L) ?: 15_000L
            )
            val speed = short.editConfig.playbackSpeed.coerceIn(0.75, 1.5)
            val effectiveDurationMs = (baseDurationMs / speed).toLong().coerceIn(5_000L, 960_000L)
            val totalFrames = ((effectiveDurationMs / 1000.0) * fps).toInt().coerceAtLeast(24)

            val bgBitmap = loadBackgroundBitmap(
                preset = short.presetEnum,
                customImageFileName = short.editConfig.customImageFileName,
                w = renderW,
                h = renderH
            )
            val slideshowBitmaps = if (short.editConfig.slideshowEnabled) {
                short.editConfig.slideshowImageList.mapNotNull { loadSafeImageBitmap(it, renderW, renderH) }
            } else emptyList()
            val sceneBitmapsByName = mutableMapOf<String, Bitmap>()
            workspace?.storyboard.orEmpty().forEach { sc ->
                if (sc.localImageFileName.isNotBlank() && sc.localImageFileName !in sceneBitmapsByName) {
                    loadSafeImageBitmap(sc.localImageFileName, renderW, renderH)?.let {
                        sceneBitmapsByName[sc.localImageFileName] = it
                    }
                }
            }
            val importedVideoFrames = extractImportedVideoFrames(
                workspace = workspace,
                targetW = renderW,
                targetH = renderH
            )
            val brandLogoBitmap = if (short.editConfig.brandWatermarkEnabled && short.editConfig.brandLogoFileName.isNotBlank()) {
                loadSafeImageBitmap(short.editConfig.brandLogoFileName, 96, 96)
            } else null

            val displayTypeface = loadSafeTypeface(R.font.barlow_condensed, Typeface.DEFAULT_BOLD)
            val bodyTypeface = loadSafeTypeface(R.font.plus_jakarta_sans, Typeface.DEFAULT)
            val tamilTypeface = loadSafeTypeface(R.font.noto_sans_tamil, bodyTypeface)

            // Prepare a real AAC (.m4a) audio track for muxing (supports .m4a/.mp4 directly, .wav via AudioTrackEncoder, or synthesized BGM)
            val tempAacFile = File(exportDir, "tmp_audio_$stamp.m4a")
            val muxAudioFile = prepareAacAudioTrack(
                voiceoverFile = voiceoverFile,
                short = short,
                durationMs = effectiveDurationMs,
                tempOutM4a = tempAacFile
            )

            try {
                encodeMp4(
                    outputFile = mp4File,
                    width = renderW,
                    height = renderH,
                    fps = fps,
                    bitrateBps = qualityPreset.bitrateBps,
                    totalFrames = totalFrames,
                    short = short,
                    format = format,
                    channelHandle = channelHandle,
                    workspace = workspace,
                    bgBitmap = bgBitmap,
                    slideshowBitmaps = slideshowBitmaps,
                    sceneBitmapsByName = sceneBitmapsByName,
                    importedVideoFrames = importedVideoFrames,
                    brandLogoBitmap = brandLogoBitmap,
                    displayTypeface = displayTypeface,
                    bodyTypeface = bodyTypeface,
                    tamilTypeface = tamilTypeface,
                    aacVoiceFile = muxAudioFile,
                    durationMs = effectiveDurationMs,
                    onProgress = onProgress
                )
            } finally {
                bgBitmap?.recycle()
                slideshowBitmaps.forEach { it.recycle() }
                sceneBitmapsByName.values.forEach { it.recycle() }
                importedVideoFrames.forEach { it.recycle() }
                brandLogoBitmap?.recycle()
                if (tempAacFile.exists()) runCatching { tempAacFile.delete() }
            }

            val mediaUri = saveToMediaStore(mp4File, format)
            saveVideoToDownloads(mp4File)
            saveCaptionToDownloads(srtFile, "text/plain")
            saveCaptionToDownloads(vttFile, "text/vtt")

            onProgress(1f)
            Result.success(
                RenderedBundle(
                    format = format,
                    mp4File = mp4File,
                    srtFile = srtFile,
                    vttFile = vttFile,
                    metadataFile = metaFile,
                    mediaStoreUri = mediaUri,
                    width = renderW,
                    height = renderH,
                    durationMs = effectiveDurationMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "renderFormat failed for ${format.name}", e)
            Result.failure(e)
        }
    }

    private fun resolveRenderSize(format: YouTubeFormat, qualityPreset: ExportQualityPreset): Pair<Int, Int> {
        val shortSideTarget = qualityPreset.maxShortSide.coerceIn(720, 2160)
        val (idealW, idealH) = when (format) {
            YouTubeFormat.SHORTS_9_16 -> shortSideTarget to (shortSideTarget * 16 / 9)
            YouTubeFormat.LANDSCAPE_16_9 -> (shortSideTarget * 16 / 9) to shortSideTarget
            YouTubeFormat.SQUARE_1_1 -> shortSideTarget to shortSideTarget
            YouTubeFormat.PORTRAIT_4_5 -> shortSideTarget to (shortSideTarget * 5 / 4)
        }
        val (maxW, maxH) = queryMaxAvcEncoderSize()
        val scale = minOf(
            1.0f,
            maxW.toFloat() / idealW.toFloat(),
            maxH.toFloat() / idealH.toFloat()
        )
        val finalW = ((idealW * scale).toInt() and 1.inv()).coerceAtLeast(480)
        val finalH = ((idealH * scale).toInt() and 1.inv()).coerceAtLeast(480)
        return finalW to finalH
    }

    private fun queryMaxAvcEncoderSize(): Pair<Int, Int> {
        return runCatching {
            val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            val avcCaps = infos.firstOrNull {
                it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
            }?.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)?.videoCapabilities
            val w = avcCaps?.supportedWidths?.upper ?: 1920
            val h = avcCaps?.supportedHeights?.upper ?: 1920
            w.coerceIn(720, 3840) to h.coerceIn(720, 3840)
        }.getOrDefault(1920 to 1920)
    }

    private fun extractImportedVideoFrames(
        workspace: ProjectWorkspaceData?,
        targetW: Int,
        targetH: Int
    ): List<Bitmap> {
        val fileName = workspace?.importedVideoFileName.orEmpty()
        if (fileName.isBlank()) return emptyList()
        val videosDir = File(context.filesDir, "videos")
        val file = File(videosDir, File(fileName).name)
        val safe = runCatching {
            file.canonicalPath.startsWith(videosDir.canonicalPath + File.separator)
        }.getOrDefault(false)
        if (!safe || !file.exists()) return emptyList()

        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            val rawDur = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
            val startMs = (workspace?.importedVideoTrimStartMs ?: 0L).coerceIn(0L, (rawDur - 500L).coerceAtLeast(0L))
            val endCfg = workspace?.importedVideoTrimEndMs ?: 0L
            val endMs = if (endCfg > startMs + 400L) endCfg.coerceAtMost(rawDur) else rawDur
            val span = (endMs - startMs).coerceAtLeast(500L)
            val sampleCount = 10
            val rotDeg = (workspace?.importedVideoRotateDeg ?: 0).toFloat()
            val frames = mutableListOf<Bitmap>()
            for (i in 0 until sampleCount) {
                val tsUs = (startMs + (span * i) / sampleCount.coerceAtLeast(1)) * 1000L
                val bmp = mmr.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val rotated = if (rotDeg != 0f) {
                    val m = Matrix().apply { postRotate(rotDeg) }
                    Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also {
                        if (it != bmp) bmp.recycle()
                    }
                } else bmp
                val scaled = Bitmap.createScaledBitmap(rotated, targetW, targetH, true)
                if (scaled != rotated) rotated.recycle()
                frames.add(scaled)
            }
            frames
        } catch (e: Exception) {
            Log.w(TAG, "extractImportedVideoFrames skipped: ${e.message}")
            emptyList()
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun prepareAacAudioTrack(
        voiceoverFile: File?,
        short: ShortProject,
        durationMs: Long,
        tempOutM4a: File
    ): File? {
        // 1. Existing AAC voiceover (.m4a / .mp4) — verify it holds an AAC track before handing to MediaMuxer
        if (voiceoverFile != null && voiceoverFile.exists() && voiceoverFile.length() > 1024) {
            val ext = voiceoverFile.extension.lowercase()
            if (ext == "m4a" || ext == "mp4") {
                if (hasAacTrack(voiceoverFile)) return voiceoverFile
            } else if (ext == "wav") {
                // 2. Encode .wav voiceover (Gemini TTS / Broadcast Master / Device TTS) directly to AAC .m4a
                val decoded = SkitAudioStitcher.readWavToMonoSamples(voiceoverFile)
                if (decoded != null && decoded.second.isNotEmpty()) {
                    val encoded = AudioTrackEncoder.encodePcmToM4a(
                        samples = decoded.second,
                        sampleRate = decoded.first,
                        outputM4a = tempOutM4a
                    )
                    if (encoded.isSuccess) return encoded.getOrNull()
                }
            }
        }
        // 3. No usable voiceover — encode royalty-free background music bed directly into the MP4
        if (short.editConfig.musicEnum != MusicTrack.NONE && short.editConfig.musicVolume > 0.01) {
            val musicPcm = BackgroundMusicEngine.synthesizePcm(
                track = short.editConfig.musicEnum,
                durationMs = durationMs,
                volume = short.editConfig.musicVolume.toFloat()
            )
            if (musicPcm.isNotEmpty()) {
                val encoded = AudioTrackEncoder.encodePcmToM4a(
                    samples = musicPcm,
                    sampleRate = BackgroundMusicEngine.SAMPLE_RATE,
                    outputM4a = tempOutM4a
                )
                if (encoded.isSuccess) return encoded.getOrNull()
            }
        }
        return null
    }

    private fun hasAacTrack(file: File): Boolean {
        val ex = MediaExtractor()
        return try {
            ex.setDataSource(file.absolutePath)
            var found = false
            for (i in 0 until ex.trackCount) {
                val mime = ex.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)) {
                    found = true
                    break
                }
            }
            found
        } catch (_: Exception) {
            false
        } finally {
            runCatching { ex.release() }
        }
    }

    private fun encodeMp4(
        outputFile: File,
        width: Int,
        height: Int,
        fps: Int,
        bitrateBps: Int,
        totalFrames: Int,
        short: ShortProject,
        format: YouTubeFormat,
        channelHandle: String,
        workspace: ProjectWorkspaceData?,
        bgBitmap: Bitmap?,
        slideshowBitmaps: List<Bitmap>,
        sceneBitmapsByName: Map<String, Bitmap>,
        importedVideoFrames: List<Bitmap>,
        brandLogoBitmap: Bitmap?,
        displayTypeface: Typeface,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface,
        aacVoiceFile: File?,
        durationMs: Long,
        onProgress: (Float) -> Unit
    ) {
        val safeW = width and 1.inv()
        val safeH = height and 1.inv()

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val primaryBitrate = bitrateBps.coerceIn(2_500_000, 14_000_000)
        try {
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, primaryBitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        } catch (firstErr: Exception) {
            Log.w(TAG, "Primary AVC configure failed, retrying baseline bitrate: ${firstErr.message}")
            val fallbackFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, safeW, safeH).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 2_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps.coerceAtMost(30))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            encoder.configure(fallbackFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        }
        val inputSurface = encoder.createInputSurface()
        encoder.start()

        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var muxerStarted = false
        var encoderOutputFormat: MediaFormat? = null
        var lastVideoPtsUs = -1L
        var encodedVideoFrames = 0L

        var voiceExtractor: MediaExtractor? = null
        var voiceTrackIdx = -1
        if (aacVoiceFile != null && aacVoiceFile.exists() && aacVoiceFile.length() > 128L) {
            try {
                val ex = MediaExtractor()
                ex.setDataSource(aacVoiceFile.absolutePath)
                for (i in 0 until ex.trackCount) {
                    val f = ex.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)) {
                        ex.selectTrack(i)
                        voiceExtractor = ex
                        voiceTrackIdx = i
                        break
                    }
                }
                if (voiceExtractor == null) ex.release()
            } catch (e: Exception) {
                Log.w(TAG, "Skipping audio mux due to extractor error: ${e.message}")
            }
        }

        // Render onto one reused software ARGB_8888 bitmap so StaticLayout, gradients, and Tamil fonts
        // never crash GPU hardware-canvas encoders across Android devices.
        val frameBitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        val blitPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        val bufferInfo = MediaCodec.BufferInfo()
        val frameDurationUs = (1_000_000L / fps).coerceAtLeast(1L)

        fun ensureMuxerStarted(latestFormat: MediaFormat) {
            if (muxerStarted) return
            videoTrackIndex = muxer.addTrack(latestFormat)
            val ex = voiceExtractor
            if (ex != null && voiceTrackIdx >= 0) {
                try {
                    audioTrackIndex = muxer.addTrack(ex.getTrackFormat(voiceTrackIdx))
                } catch (audioErr: Exception) {
                    Log.w(TAG, "Audio track incompatible with muxer, continuing video-only: ${audioErr.message}")
                    runCatching { ex.release() }
                    voiceExtractor = null
                    voiceTrackIdx = -1
                    audioTrackIndex = -1
                }
            }
            muxer.start()
            muxerStarted = true
        }

        fun writeEncodedVideoSample(outBuf: ByteBuffer, info: MediaCodec.BufferInfo) {
            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0 || info.size <= 0) return
            ensureMuxerStarted(encoderOutputFormat ?: encoder.outputFormat)
            if (videoTrackIndex < 0) return
            val candidatePts = if (info.presentationTimeUs > lastVideoPtsUs) {
                info.presentationTimeUs
            } else {
                encodedVideoFrames * frameDurationUs
            }
            val safePts = maxOf(candidatePts, if (lastVideoPtsUs < 0L) 0L else lastVideoPtsUs + frameDurationUs)
            lastVideoPtsUs = safePts
            encodedVideoFrames++
            info.presentationTimeUs = safePts
            outBuf.position(info.offset)
            outBuf.limit(info.offset + info.size)
            muxer.writeSampleData(videoTrackIndex, outBuf, info)
        }

        try {
            for (frameIdx in 0 until totalFrames) {
                val progress = frameIdx.toFloat() / totalFrames.coerceAtLeast(1)
                val timeMs = (progress * durationMs).toLong()

                drawVideoFrame(
                    canvas = frameCanvas,
                    width = safeW,
                    height = safeH,
                    timeMs = timeMs,
                    durationMs = durationMs,
                    progress = progress,
                    short = short,
                    format = format,
                    channelHandle = channelHandle,
                    workspace = workspace,
                    bgBitmap = bgBitmap,
                    slideshowBitmaps = slideshowBitmaps,
                    sceneBitmapsByName = sceneBitmapsByName,
                    importedVideoFrames = importedVideoFrames,
                    brandLogoBitmap = brandLogoBitmap,
                    displayTypeface = displayTypeface,
                    bodyTypeface = bodyTypeface,
                    tamilTypeface = tamilTypeface
                )

                val surfaceCanvas = try {
                    inputSurface.lockCanvas(null)
                } catch (_: Exception) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        inputSurface.lockHardwareCanvas()
                    } else {
                        throw IllegalStateException("Could not lock encoder surface canvas.")
                    }
                }
                try {
                    surfaceCanvas.drawBitmap(frameBitmap, 0f, 0f, blitPaint)
                } finally {
                    inputSurface.unlockCanvasAndPost(surfaceCanvas)
                }

                drainEncoder(
                    encoder = encoder,
                    bufferInfo = bufferInfo,
                    endOfStream = false,
                    onFormatChanged = { fmt ->
                        encoderOutputFormat = fmt
                        ensureMuxerStarted(fmt)
                    },
                    onEncoded = ::writeEncodedVideoSample
                )

                if (frameIdx % 6 == 0) {
                    onProgress(progress * 0.85f)
                }
            }

            encoder.signalEndOfInputStream()
            drainEncoder(
                encoder = encoder,
                bufferInfo = bufferInfo,
                endOfStream = true,
                onFormatChanged = { fmt ->
                    encoderOutputFormat = fmt
                    ensureMuxerStarted(fmt)
                },
                onEncoded = ::writeEncodedVideoSample
            )

            // Write AAC audio track samples cleanly with strictly monotonic timestamps
            val ex = voiceExtractor
            if (muxerStarted && ex != null && audioTrackIndex >= 0) {
                try {
                    val audioBuf = ByteBuffer.allocate(256 * 1024)
                    val audioInfo = MediaCodec.BufferInfo()
                    var lastAudioPtsUs = -1L
                    val maxDurationUs = durationMs * 1000L
                    while (true) {
                        val sampleSize = ex.readSampleData(audioBuf, 0)
                        if (sampleSize < 0) break
                        val sampleTime = ex.sampleTime
                        if (sampleTime > maxDurationUs) break
                        val safeAudioPts = maxOf(sampleTime.coerceAtLeast(0L), lastAudioPtsUs + 1L)
                        lastAudioPtsUs = safeAudioPts
                        audioInfo.offset = 0
                        audioInfo.size = sampleSize
                        audioInfo.presentationTimeUs = safeAudioPts
                        audioInfo.flags = ex.sampleFlags
                        audioBuf.position(0)
                        audioBuf.limit(sampleSize)
                        muxer.writeSampleData(audioTrackIndex, audioBuf, audioInfo)
                        ex.advance()
                    }
                } catch (audioWriteErr: Exception) {
                    Log.w(TAG, "Audio mux interrupted cleanly: ${audioWriteErr.message}")
                }
            }

            if (!muxerStarted || encodedVideoFrames == 0L) {
                throw IllegalStateException("Video encoder produced 0 frames on this device.")
            }
        } finally {
            frameBitmap.recycle()
            runCatching { voiceExtractor?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { inputSurface.release() }
            runCatching {
                if (muxerStarted) muxer.stop()
                muxer.release()
            }
        }
    }

    private fun drainEncoder(
        encoder: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        onFormatChanged: (MediaFormat) -> Unit,
        onEncoded: (ByteBuffer, MediaCodec.BufferInfo) -> Unit
    ) {
        val timeoutUs = if (endOfStream) 10_000L else 0L
        var attempts = 0
        val maxAttempts = if (endOfStream) 150 else 40
        while (attempts < maxAttempts) {
            val status = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                status == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) break
                    attempts++
                }
                status == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onFormatChanged(encoder.outputFormat)
                }
                status >= 0 -> {
                    attempts = 0
                    val outBuf = encoder.getOutputBuffer(status)
                    if (outBuf != null) {
                        onEncoded(outBuf, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(status, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    private fun drawVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        timeMs: Long,
        durationMs: Long,
        progress: Float,
        short: ShortProject,
        format: YouTubeFormat,
        channelHandle: String,
        workspace: ProjectWorkspaceData?,
        bgBitmap: Bitmap?,
        slideshowBitmaps: List<Bitmap>,
        sceneBitmapsByName: Map<String, Bitmap>,
        importedVideoFrames: List<Bitmap>,
        brandLogoBitmap: Bitmap?,
        displayTypeface: Typeface,
        bodyTypeface: Typeface,
        tamilTypeface: Typeface
    ) {
        val config = short.editConfig
        val accentHex = config.accentColorEnum.hex.toInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val storyboard = workspace?.storyboard.orEmpty()
        val activeScene: StoryboardScene? = if (storyboard.isNotEmpty()) {
            val scIdx = (progress * storyboard.size).toInt().coerceIn(0, storyboard.lastIndex)
            storyboard[scIdx]
        } else null
        val activeSlide: PresentationSlide? = activeScene?.slideId?.takeIf { it.isNotBlank() }?.let { sId ->
            workspace?.slides.orEmpty().firstOrNull { it.id == sId }
        }
        val sceneCount = storyboard.size.coerceAtLeast(1)
        val sceneProgress = ((progress * sceneCount) % 1f).coerceIn(0f, 1f)

        val activeVideoBitmap = if (importedVideoFrames.isNotEmpty()) {
            val vIdx = (progress * importedVideoFrames.size).toInt().coerceIn(0, importedVideoFrames.lastIndex)
            importedVideoFrames[vIdx]
        } else null

        val activeBgBitmap = activeScene?.localImageFileName?.let { sceneBitmapsByName[it] }
            ?: activeVideoBitmap
            ?: if (slideshowBitmaps.isNotEmpty()) {
                val segIdx = short.captions.indexOfFirst { timeMs in it.startMs..it.endMs }
                val fallbackIdx = (progress * slideshowBitmaps.size).toInt()
                val idx = (if (segIdx >= 0) segIdx else fallbackIdx).coerceAtLeast(0) % slideshowBitmaps.size
                slideshowBitmaps[idx]
            } else bgBitmap

        // 1. Background image/video respecting Storyboard imagePosition & Scene Motion
        canvas.drawColor(Color.parseColor("#0B0E14"))
        val posMode = activeScene?.imagePosition ?: ImagePositionMode.FULL_SCREEN
        if (activeBgBitmap != null) {
            val activeMotion = activeScene?.cameraMotion ?: config.motionEnum
            val scale = when (activeMotion) {
                SceneMotion.KEN_BURNS_ZOOM -> 1.0f + 0.10f * sceneProgress
                SceneMotion.PAN_DRIFT -> 1.10f
                SceneMotion.PULSE_BEATS -> 1.04f + 0.03f * abs(sin(timeMs / 420.0)).toFloat()
                SceneMotion.STATIC_CLEAN -> 1.0f
            }
            val dx = when (activeMotion) {
                SceneMotion.PAN_DRIFT -> (-width * 0.05f) + (width * 0.10f * sceneProgress)
                else -> 0f
            }
            val targetBox = when (posMode) {
                ImagePositionMode.FULL_SCREEN -> RectF(0f, 0f, width.toFloat(), height.toFloat())
                ImagePositionMode.TOP, ImagePositionMode.IMAGE_WITH_EXPLANATION ->
                    RectF(width * 0.04f, height * 0.11f, width * 0.96f, height * 0.50f)
                ImagePositionMode.CENTER ->
                    RectF(width * 0.06f, height * 0.24f, width * 0.94f, height * 0.64f)
                ImagePositionMode.SPLIT_SCREEN ->
                    RectF(width * 0.03f, height * 0.14f, width * 0.49f, height * 0.72f)
                ImagePositionMode.PICTURE_IN_PICTURE ->
                    RectF(0f, 0f, width.toFloat(), height.toFloat())
            }
            canvas.save()
            canvas.clipRect(targetBox)
            val dstW = targetBox.width() * scale
            val dstH = targetBox.height() * scale
            val left = targetBox.centerX() - dstW / 2f + dx
            val top = targetBox.centerY() - dstH / 2f
            canvas.drawBitmap(activeBgBitmap, null, RectF(left, top, left + dstW, top + dstH), paint)
            canvas.restore()
        }

        // Subtle atmospheric gradient scrim for crisp legibility
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(Color.argb(185, 8, 11, 18), Color.argb(105, 11, 14, 20), Color.argb(232, 8, 11, 18)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // Color filter preset tint
        val filterTint = when (config.filterEnum) {
            ColorFilterPreset.CINEMA_WARM -> Color.argb(42, 255, 138, 0)
            ColorFilterPreset.COOL_NEWS -> Color.argb(42, 0, 180, 216)
            ColorFilterPreset.HIGH_CONTRAST -> Color.argb(36, 0, 0, 0)
            ColorFilterPreset.VIGNETTE -> Color.argb(66, 0, 0, 0)
            ColorFilterPreset.NONE -> 0
        }
        if (filterTint != 0) {
            val filterPaint = Paint().apply { color = filterTint }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), filterPaint)
        }

        val templateAccent = config.templateEnum.accentHex.toInt()
        val topAccentPaint = Paint().apply { color = templateAccent }
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.008f, topAccentPaint)

        val pad = width * 0.06f
        val topBadgeY = height * 0.055f

        // 2. Top live badge + format / handle
        val badgeLabel = config.badgeText.ifBlank { short.category.take(12) }.uppercase()
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = templateAccent }
        val badgeRect = RectF(pad, topBadgeY, pad + width * 0.27f, topBadgeY + height * 0.042f)
        canvas.drawRoundRect(badgeRect, 12f, 12f, badgeBg)

        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.templateEnum == NewsTemplate.DAILY_DIGEST_CLEAN) Color.parseColor("#0B0E14") else Color.WHITE
            textSize = min(width, height) * 0.030f
            typeface = displayTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            badgeLabel.take(12),
            badgeRect.centerX(),
            badgeRect.centerY() + badgeText.textSize * 0.34f,
            badgeText
        )

        if (activeScene?.isAiReconstruction == true) {
            MotionGraphicsRenderer.drawAiReconstructionBadge(
                canvas = canvas,
                width = width,
                topY = badgeRect.bottom + height * 0.012f,
                bodyTypeface = bodyTypeface
            )
        }

        val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 245, 247, 250)
            textSize = min(width, height) * 0.028f
            typeface = bodyTypeface
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(channelHandle, width - pad, badgeRect.centerY() + handlePaint.textSize * 0.35f, handlePaint)
        if (brandLogoBitmap != null) {
            val logoSize = min(width, height) * 0.044f
            val textW = handlePaint.measureText(channelHandle)
            val logoRight = (width - pad - textW - 12f).coerceAtLeast(badgeRect.right + logoSize + 12f)
            val logoTop = badgeRect.centerY() - logoSize / 2f
            val logoRect = RectF(logoRight - logoSize, logoTop, logoRight, logoTop + logoSize)
            canvas.drawBitmap(brandLogoBitmap, null, logoRect, paint)
        }

        // 2b. Render active Presentation Slide or 2D/3D Motion Graphics overlay when configured in Storyboard
        if (activeSlide != null ||
            activeScene?.visualType == StoryboardVisualType.GLOBE_MAP_3D ||
            activeScene?.visualType == StoryboardVisualType.ANIMATION_2D
        ) {
            val graphicRect = when (posMode) {
                ImagePositionMode.SPLIT_SCREEN -> RectF(width * 0.51f, height * 0.16f, width - pad, height * 0.56f)
                ImagePositionMode.IMAGE_WITH_EXPLANATION -> RectF(pad, height * 0.52f, width - pad, height * 0.72f)
                else -> RectF(pad, height * 0.24f, width - pad, height * 0.56f)
            }
            when {
                activeScene?.visualType == StoryboardVisualType.GLOBE_MAP_3D && activeSlide == null -> {
                    MotionGraphicsRenderer.drawAnimatedMapRadar(
                        canvas = canvas,
                        bounds = graphicRect,
                        locationLabel = activeScene.visualPromptOrQuery.ifBlank { short.category },
                        points = listOf(activeScene.narrationText.take(100)),
                        progress = sceneProgress,
                        accent = accentHex,
                        bodyTypeface = bodyTypeface,
                        tamilTypeface = tamilTypeface
                    )
                }
                activeScene?.visualType == StoryboardVisualType.ANIMATION_2D && activeSlide == null -> {
                    MotionGraphicsRenderer.drawMotion2DCallout(
                        canvas = canvas,
                        bounds = graphicRect,
                        title = activeScene.visualPromptOrQuery.ifBlank { short.category.uppercase() },
                        body = activeScene.narrationText.take(130),
                        progress = sceneProgress,
                        accent = accentHex,
                        displayTypeface = displayTypeface,
                        tamilTypeface = tamilTypeface
                    )
                }
                activeSlide != null -> {
                    PresentationSlideEngine.drawSlide(
                        canvas = canvas,
                        bounds = graphicRect,
                        slide = activeSlide,
                        progress = sceneProgress,
                        displayTypeface = displayTypeface,
                        bodyTypeface = bodyTypeface,
                        tamilTypeface = tamilTypeface
                    )
                }
            }
        } else if (posMode == ImagePositionMode.PICTURE_IN_PICTURE && activeBgBitmap != null) {
            val pipW = width * 0.32f
            val pipH = height * 0.22f
            val pipRect = RectF(width - pad - pipW, height * 0.13f, width - pad, height * 0.13f + pipH)
            val pipBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = accentHex
            }
            canvas.drawBitmap(activeBgBitmap, null, pipRect, paint)
            canvas.drawRect(pipRect, pipBorder)
        }

        // 3. Layout-specific headline card (pushed up slightly when a chart/slide occupies center)
        val hasCenterGraphic = activeSlide != null ||
            activeScene?.visualType == StoryboardVisualType.GLOBE_MAP_3D ||
            activeScene?.visualType == StoryboardVisualType.ANIMATION_2D
        val headlineText = short.thumbnailHook.ifBlank { short.title }
        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = min(width, height) * (if (format == YouTubeFormat.LANDSCAPE_16_9) 0.062f else 0.056f)
            typeface = if (headlineText.containsTamilScript()) tamilTypeface else displayTypeface
        }
        val headlineTop = when {
            hasCenterGraphic -> height * 0.125f
            config.layoutEnum == VideoLayoutStyle.SPLIT_HEADLINE -> height * 0.14f
            config.layoutEnum == VideoLayoutStyle.TICKER_BROADCAST -> height * 0.13f
            config.layoutEnum == VideoLayoutStyle.FULL_CINEMATIC -> height * 0.19f
            else -> height * 0.22f
        }
        val headlineLayout = StaticLayout.Builder.obtain(
            headlineText, 0, headlineText.length, headlinePaint, (width - pad * 2).toInt().coerceAtLeast(120)
        ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()

        canvas.save()
        canvas.translate(pad, headlineTop)
        headlineLayout.draw(canvas)
        canvas.restore()

        // 4. Active Caption Segment with Animation, Position & Font Style
        val seg = short.captions.firstOrNull { it.text.isNotBlank() && timeMs in it.startMs..it.endMs }
            ?: short.captions.lastOrNull { it.text.isNotBlank() }
        if (seg != null) {
            val segDuration = (seg.endMs - seg.startMs).coerceAtLeast(400L).toFloat()
            val segProgress = ((timeMs - seg.startMs).toFloat() / segDuration).coerceIn(0f, 1f)
            val animFactor = (segProgress / 0.22f).coerceIn(0f, 1f)

            val captionDisplayText = when (config.animationEnum) {
                CaptionAnimation.TYPEWRITER -> {
                    val count = (seg.text.length * (segProgress / 0.65f).coerceIn(0.15f, 1f)).toInt()
                    seg.text.take(count.coerceAtLeast(1))
                }
                else -> seg.text
            }
            val scaleCap = when (config.animationEnum) {
                CaptionAnimation.POP_SCALE -> 0.88f + 0.12f * animFactor
                else -> 1f
            }
            val offsetY = when (config.animationEnum) {
                CaptionAnimation.SLIDE_UP -> (1f - animFactor) * 44f
                else -> 0f
            }
            val alphaCap = when (config.animationEnum) {
                CaptionAnimation.FADE_GLOW -> (animFactor * 255).toInt().coerceIn(80, 255)
                else -> 255
            }

            val capPos = workspace?.captionPosition ?: CaptionPosition.BOTTOM
            val captionCenterY = when (capPos) {
                CaptionPosition.TOP -> height * 0.27f
                CaptionPosition.CENTER -> height * 0.50f
                CaptionPosition.BOTTOM -> height * (if (hasCenterGraphic) 0.65f else if (config.layoutEnum == VideoLayoutStyle.FULL_CINEMATIC) 0.62f else 0.58f)
            }
            val captionCardW = width - pad * 1.8f
            val cardRect = RectF(
                (width - captionCardW) / 2f,
                captionCenterY - height * 0.105f,
                (width + captionCardW) / 2f,
                captionCenterY + height * 0.105f
            )

            if (config.layoutEnum != VideoLayoutStyle.FULL_CINEMATIC) {
                val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(200, 19, 24, 34)
                }
                canvas.drawRoundRect(cardRect, 24f, 24f, cardBg)
                val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = accentHex
                    alpha = 180
                }
                canvas.drawRoundRect(cardRect, 24f, 24f, borderPaint)
            }

            val chosenCapTypeface = when {
                captionDisplayText.containsTamilScript() -> tamilTypeface
                workspace?.captionFontStyle == CaptionFontStyle.BROADCAST_BOLD -> displayTypeface
                else -> bodyTypeface
            }
            val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentHex
                alpha = alphaCap
                textSize = min(width, height) * 0.048f * config.captionScale.toFloat()
                typeface = chosenCapTypeface
            }
            val capLayout = StaticLayout.Builder.obtain(
                captionDisplayText,
                0,
                captionDisplayText.length,
                captionPaint,
                (captionCardW - pad).toInt().coerceAtLeast(100)
            ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(4).build()

            canvas.save()
            canvas.translate(width / 2f, captionCenterY + offsetY)
            canvas.scale(scaleCap, scaleCap)
            canvas.translate(-((captionCardW - pad) / 2f), -capLayout.height / 2f)
            capLayout.draw(canvas)
            canvas.restore()
        }

        // 4b. Viewer Question & Poll Card (drives YouTube Shorts comments)
        if (config.showViewerQuestion && config.viewerQuestion.isNotBlank()) {
            val qCardW = width - pad * 2.2f
            val qTop = if (config.showWaveform) height * 0.705f else height * 0.74f
            val qRect = RectF(
                (width - qCardW) / 2f,
                qTop,
                (width + qCardW) / 2f,
                qTop + height * 0.085f
            )
            val qBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(215, 11, 14, 20) }
            canvas.drawRoundRect(qRect, 18f, 18f, qBg)
            val qBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = templateAccent
                alpha = 210
            }
            canvas.drawRoundRect(qRect, 18f, 18f, qBorder)

            val qTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = min(width, height) * 0.028f
                typeface = if (config.viewerQuestion.containsTamilScript()) tamilTypeface else bodyTypeface
            }
            val qLayout = StaticLayout.Builder.obtain(
                config.viewerQuestion,
                0,
                config.viewerQuestion.length,
                qTextPaint,
                (qCardW - pad).toInt().coerceAtLeast(100)
            ).setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(2).build()
            canvas.save()
            canvas.translate((width - (qCardW - pad)) / 2f, qTop + height * 0.014f)
            qLayout.draw(canvas)
            canvas.restore()

            val pollLabel = listOf(config.viewerOptionA, config.viewerOptionB)
                .filter { it.isNotBlank() }
                .joinToString("   •   ")
            if (pollLabel.isNotBlank()) {
                val pPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentHex
                    textSize = min(width, height) * 0.024f
                    typeface = if (pollLabel.containsTamilScript()) tamilTypeface else displayTypeface
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(pollLabel, width / 2f, qRect.bottom - height * 0.016f, pPaint)
            }
        }

        // 5. Animated Audio Spectrum Waveform
        if (config.showWaveform) {
            val barCount = 24
            val waveW = width - pad * 2f
            val barGap = waveW / barCount
            val waveBottom = if (config.showTickerBar) height * 0.85f else height * 0.90f
            val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00C2D1") }
            for (b in 0 until barCount) {
                val amp = 0.25f + 0.75f * abs(sin(timeMs / 170.0 + b * 0.55)).toFloat()
                val bh = height * 0.055f * amp
                val bx = pad + b * barGap + barGap * 0.2f
                canvas.drawRoundRect(
                    RectF(bx, waveBottom - bh, bx + barGap * 0.58f, waveBottom),
                    6f, 6f, wavePaint
                )
            }
        }

        // 6. Breaking Ticker Bar
        if (config.showTickerBar) {
            val tickerTop = height * 0.885f
            val tickerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = templateAccent }
            canvas.drawRect(0f, tickerTop, width.toFloat(), height * 0.945f, tickerBg)
            val tickerText = "${short.sourceHeadline}   •   ${channelHandle}   •   ${short.category.uppercase()}   "
            val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.templateEnum == NewsTemplate.DAILY_DIGEST_CLEAN) Color.parseColor("#0B0E14") else Color.WHITE
                textSize = min(width, height) * 0.030f
                typeface = if (tickerText.containsTamilScript()) tamilTypeface else displayTypeface
            }
            val textWidth = tPaint.measureText(tickerText).coerceAtLeast(width.toFloat())
            val scrollX = -((timeMs / 12f) % textWidth)
            canvas.drawText(tickerText, scrollX, tickerTop + height * 0.042f, tPaint)
            canvas.drawText(tickerText, scrollX + textWidth, tickerTop + height * 0.042f, tPaint)
        }

        // 7. Top / Bottom Progress Bar
        if (config.showProgressBar) {
            val barH = height * 0.010f
            val trackPaint = Paint().apply { color = Color.argb(90, 255, 255, 255) }
            canvas.drawRect(0f, height - barH, width.toFloat(), height.toFloat(), trackPaint)
            val fillPaint = Paint().apply { color = accentHex }
            canvas.drawRect(0f, height - barH, width * progress, height.toFloat(), fillPaint)
        }
    }

    private fun loadSafeImageBitmap(fileName: String, w: Int, h: Int): Bitmap? {
        if (fileName.isBlank()) return null
        return try {
            val imagesDir = File(context.filesDir, "images")
            val customFile = File(imagesDir, File(fileName).name)
            if (!customFile.canonicalPath.startsWith(imagesDir.canonicalPath + File.separator)) return null
            if (!customFile.exists()) return null
            val decoded = BitmapFactory.decodeFile(customFile.absolutePath) ?: return null
            Bitmap.createScaledBitmap(decoded, w, h, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadBackgroundBitmap(
        preset: BackgroundPreset,
        customImageFileName: String,
        w: Int,
        h: Int
    ): Bitmap? {
        if (customImageFileName.isNotBlank()) {
            loadSafeImageBitmap(customImageFileName, w, h)?.let { return it }
        }
        val resId = when (preset) {
            BackgroundPreset.BREAKING -> R.drawable.img_news_bg_breaking
            BackgroundPreset.TECH -> R.drawable.img_news_bg_tech
            BackgroundPreset.STUDIO -> R.drawable.img_studio_hero
            BackgroundPreset.SPORTS -> R.drawable.img_news_bg_sports
            BackgroundPreset.CINEMA -> R.drawable.img_news_bg_cinema
            BackgroundPreset.BUSINESS -> R.drawable.img_news_bg_business
        }
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val decoded = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
            Bitmap.createScaledBitmap(decoded, w, h, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadSafeTypeface(resId: Int, fallback: Typeface): Typeface =
        try {
            ResourcesCompat.getFont(context, resId) ?: fallback
        } catch (_: Exception) {
            fallback
        }

    private fun String.containsTamilScript(): Boolean = any { it in '\u0B80'..'\u0BFF' }

    private fun saveToMediaStore(mp4File: File, format: YouTubeFormat): Uri? {
        if (!mp4File.exists() || mp4File.length() < 1024L) return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, mp4File.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NewsReelStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                mp4File.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore video save skipped: ${e.message}")
            null
        }
    }

    private fun saveVideoToDownloads(mp4File: File) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        if (!mp4File.exists() || mp4File.length() < 1024L) return
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, mp4File.name)
                put(MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NewsReelStudio")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                mp4File.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (e: Exception) {
            Log.w(TAG, "Downloads MP4 save skipped: ${e.message}")
        }
    }

    private fun saveCaptionToDownloads(file: File, mime: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NewsReelStudio/Captions")
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        fun buildSrt(captions: List<CaptionSegment>): String {
            return captions.mapIndexed { idx, seg ->
                "${idx + 1}\n${formatTime(seg.startMs, ",")} --> ${formatTime(seg.endMs, ",")}\n${seg.text}\n"
            }.joinToString("\n")
        }

        fun buildVtt(captions: List<CaptionSegment>): String {
            val body = captions.joinToString("\n") { seg ->
                "${formatTime(seg.startMs, ".")} --> ${formatTime(seg.endMs, ".")}\n${seg.text}\n"
            }
            return "WEBVTT\n\n$body"
        }

        fun buildMetadataText(short: ShortProject): String {
            val tags = short.hashtags.joinToString(" ")
            return buildString {
                appendLine("TITLE:")
                appendLine(short.youtubeTitle)
                appendLine()
                appendLine("DESCRIPTION:")
                appendLine(short.youtubeDescription)
                appendLine()
                appendLine("HASHTAGS:")
                appendLine(tags)
                appendLine()
                appendLine("SOURCE: ${short.sourceHeadline}")
                if (short.sourceUrl.isNotBlank()) appendLine("LINK: ${short.sourceUrl}")
                if (short.editConfig.viewerQuestion.isNotBlank()) {
                    appendLine()
                    appendLine("PINNED COMMENT QUESTION:")
                    appendLine(short.editConfig.viewerQuestion)
                    val opts = listOf(short.editConfig.viewerOptionA, short.editConfig.viewerOptionB).filter { it.isNotBlank() }
                    if (opts.isNotEmpty()) appendLine("Vote: ${opts.joinToString(" vs ")}")
                }
            }
        }

        private fun formatTime(ms: Long, millisSep: String): String {
            val clamped = ms.coerceAtLeast(0L)
            val h = clamped / 3_600_000
            val m = (clamped % 3_600_000) / 60_000
            val s = (clamped % 60_000) / 1000
            val mil = clamped % 1000
            return String.format("%02d:%02d:%02d%s%03d", h, m, s, millisSep, mil)
        }
    }
}
