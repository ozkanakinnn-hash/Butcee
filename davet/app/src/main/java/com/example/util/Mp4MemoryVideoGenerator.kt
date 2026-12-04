package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.Surface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.DavetimEvent
import com.example.data.model.MemoryItem
import java.io.File
import java.io.FileInputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

enum class VideoThemeStyle(
    val key: String,
    val labelTr: String,
    val descriptionTr: String,
    val bgTopColor: Int,
    val bgBottomColor: Int,
    val accentColor: Int,
    val titleColor: Int,
    val subtitleColor: Int,
    val captionBgColor: Int
) {
    ROMANTIC_EDITORIAL(
        key = "romantic_editorial",
        labelTr = "Romantik Editoryal",
        descriptionTr = "Krem, pudra ve mercan dergi estetiği",
        bgTopColor = Color.rgb(248, 243, 239),
        bgBottomColor = Color.rgb(236, 214, 202),
        accentColor = Color.rgb(241, 107, 83),
        titleColor = Color.rgb(40, 37, 34),
        subtitleColor = Color.rgb(112, 101, 94),
        captionBgColor = Color.argb(195, 40, 37, 34)
    ),
    GOLD_ATELIER(
        key = "gold_atelier",
        labelTr = "Altın Atölye",
        descriptionTr = "Şampanya fildişi ve sıcak altın çizgiler",
        bgTopColor = Color.rgb(252, 247, 238),
        bgBottomColor = Color.rgb(236, 221, 193),
        accentColor = Color.rgb(196, 150, 76),
        titleColor = Color.rgb(43, 35, 25),
        subtitleColor = Color.rgb(117, 98, 70),
        captionBgColor = Color.argb(195, 43, 35, 25)
    ),
    MIDNIGHT_VELVET(
        key = "midnight_velvet",
        labelTr = "Gece Kadifesi",
        descriptionTr = "Sinematik gece tonu ve sıcak mercan",
        bgTopColor = Color.rgb(28, 24, 23),
        bgBottomColor = Color.rgb(52, 36, 33),
        accentColor = Color.rgb(244, 125, 103),
        titleColor = Color.rgb(248, 243, 239),
        subtitleColor = Color.rgb(218, 200, 190),
        captionBgColor = Color.argb(190, 18, 15, 14)
    );

    companion object {
        fun fromKey(key: String?): VideoThemeStyle =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: ROMANTIC_EDITORIAL
    }
}

enum class VideoAspectRatioPreset(
    val key: String,
    val labelTr: String,
    val width: Int,
    val height: Int
) {
    PORTRAIT_9_16("9:16", "9:16 Reels", 720, 1280),
    SQUARE_1_1("1:1", "1:1 Kare", 720, 720),
    LANDSCAPE_16_9("16:9", "16:9 Yatay", 1280, 720)
}

enum class VideoMotionStyle(
    val key: String,
    val labelTr: String
) {
    KEN_BURNS_MIX("mix", "Dinamik Karışım"),
    GENTLE_ZOOM("zoom", "Yumuşak Yakınlaşma"),
    CINEMATIC_PAN("pan", "Sinematik Kaydırma")
}

data class VideoSlideSpec(
    val memoryId: String,
    val localFileUri: String,
    val caption: String,
    val motionVariant: Int = 0
)

data class KenBurnsTransform(
    val scale: Float,
    val panFractionX: Float,
    val panFractionY: Float
)

data class VideoGenerationConfig(
    val event: DavetimEvent,
    val slides: List<VideoSlideSpec>,
    val openingTitle: String,
    val openingSubtitle: String,
    val closingText: String,
    val themeStyle: VideoThemeStyle,
    val aspectRatio: VideoAspectRatioPreset,
    val motionStyle: VideoMotionStyle,
    val slideDurationSec: Float = 3.0f,
    val fps: Int = 24
)

data class VideoExportResult(
    val outputFile: File,
    val durationSeconds: Int,
    val frameCount: Int,
    val width: Int,
    val height: Int
)

object Mp4MemoryVideoGenerator {

    fun easeInOutCubic(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return ((1f - cos(c * PI)) * 0.5).toFloat()
    }

    fun computeKenBurnsTransform(
        progress: Float,
        slideIndex: Int,
        motionStyle: VideoMotionStyle
    ): KenBurnsTransform {
        val eased = easeInOutCubic(progress)
        val effectivePattern = when (motionStyle) {
            VideoMotionStyle.GENTLE_ZOOM -> if (slideIndex % 2 == 0) 0 else 1
            VideoMotionStyle.CINEMATIC_PAN -> if (slideIndex % 2 == 0) 2 else 3
            VideoMotionStyle.KEN_BURNS_MIX -> slideIndex % 4
        }
        return when (effectivePattern) {
            0 -> {
                // Smooth zoom-in
                val scale = 1.03f + (0.12f * eased)
                val px = -0.02f + (0.04f * eased)
                val py = -0.015f + (0.03f * eased)
                KenBurnsTransform(scale, px, py)
            }
            1 -> {
                // Smooth zoom-out reveal
                val scale = 1.15f - (0.11f * eased)
                val px = 0.025f - (0.045f * eased)
                val py = 0.015f - (0.03f * eased)
                KenBurnsTransform(scale, px, py)
            }
            2 -> {
                // Cinematic left-to-right pan
                val scale = 1.13f + (0.03f * eased)
                val px = -0.055f + (0.11f * eased)
                val py = -0.01f * eased
                KenBurnsTransform(scale, px, py)
            }
            else -> {
                // Cinematic right-to-left pan
                val scale = 1.13f + (0.03f * eased)
                val px = 0.055f - (0.11f * eased)
                val py = 0.01f * eased
                KenBurnsTransform(scale, px, py)
            }
        }
    }

    fun buildDefaultCaptions(event: DavetimEvent, items: List<MemoryItem>): Map<String, String> {
        val fallbackLines = listOf(
            "Unutulmaz bir an",
            "Gülümsemelerin buluştuğu kare",
            "Sevgiyle paylaşılan hatıra",
            "${event.eventType} ışıltısı",
            "Zamanı durduran detay"
        )
        return items.mapIndexed { idx, item ->
            val caption = when {
                !item.aiSummary.isNullOrBlank() && item.aiSummary != "Etkinlik anısı" ->
                    item.aiSummary.take(70)
                !item.guestMessage.isNullOrBlank() ->
                    item.guestMessage.take(70)
                !item.guestName.isNullOrBlank() ->
                    "${item.guestName} objektifinden"
                item.aiCategory != "Genel" ->
                    "${item.aiCategory} anları"
                else -> fallbackLines[idx % fallbackLines.size]
            }
            item.id to caption
        }.toMap()
    }

    suspend fun generateDynamicMp4(
        context: Context,
        config: VideoGenerationConfig,
        outputFile: File,
        onProgress: (Float) -> Unit
    ): Result<VideoExportResult> = withContext(Dispatchers.Default) {
        if (config.slides.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Video oluşturmak için en az 1 fotoğraf seçilmelidir."))
        }

        val width = config.aspectRatio.width
        val height = config.aspectRatio.height
        val fps = config.fps.coerceIn(15, 30)
        val frameDurationUs = 1_000_000L / fps

        val decodedSlides = mutableListOf<Pair<VideoSlideSpec, Bitmap>>()
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: Surface? = null
        var muxerStarted = false

        try {
            outputFile.parentFile?.mkdirs()
            if (outputFile.exists()) outputFile.delete()

            val maxDecodeDim = maxOf(width, height)
            config.slides.forEachIndexed { index, spec ->
                currentCoroutineContext().ensureActive()
                val bmp = QrAndMediaUtils.decodeBitmapFromUriOrPreset(context, spec.localFileUri, maxDim = maxDecodeDim)
                if (bmp != null) {
                    decodedSlides.add(spec to bmp)
                }
                onProgress(((index + 1).toFloat() / config.slides.size.toFloat()) * 0.14f)
            }

            if (decodedSlides.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Seçilen fotoğraflar okunamadı."))
            }

            val introFrames = (1.5f * fps).toInt().coerceAtLeast(18)
            val slideFrames = (config.slideDurationSec.coerceIn(2.0f, 5.0f) * fps).toInt().coerceAtLeast(36)
            val transitionFrames = (0.45f * fps).toInt().coerceIn(6, slideFrames / 3)
            val outroFrames = (1.7f * fps).toInt().coerceAtLeast(20)
            val totalSlideSpan = decodedSlides.size * slideFrames - ((decodedSlides.size - 1) * transitionFrames)
            val totalFrames = introFrames + totalSlideSpan + outroFrames

            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = codec.createInputSurface()
            codec.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var emittedFrames = 0L
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                val c = codec ?: return
                val m = muxer ?: return
                if (endOfStream) {
                    c.signalEndOfInputStream()
                }
                var loopGuard = 0
                while (loopGuard < 500) {
                    loopGuard++
                    val outputIndex = c.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
                    when {
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = m.addTrack(c.outputFormat)
                                m.start()
                                muxerStarted = true
                            }
                        }
                        outputIndex >= 0 -> {
                            val encodedData = c.getOutputBuffer(outputIndex)
                            if (encodedData != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                if (bufferInfo.size > 0 && muxerStarted && videoTrackIndex >= 0) {
                                    bufferInfo.presentationTimeUs = emittedFrames * frameDurationUs
                                    emittedFrames++
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    m.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                                }
                            }
                            c.releaseOutputBuffer(outputIndex, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                break
                            }
                        }
                    }
                }
            }

            val serifTypeface = runCatching { ResourcesCompat.getFont(context, R.font.playfair_display) }.getOrNull()
                ?: Typeface.SERIF
            val bodyTypeface = runCatching { ResourcesCompat.getFont(context, R.font.manrope) }.getOrNull()
                ?: Typeface.SANS_SERIF

            val painter = VideoFramePainter(
                width = width,
                height = height,
                theme = config.themeStyle,
                serifTypeface = serifTypeface,
                bodyTypeface = bodyTypeface
            )

            val stepPerSlide = (slideFrames - transitionFrames).coerceAtLeast(1)
            val slidesEndFrame = introFrames + totalSlideSpan

            for (frameIdx in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()

                val canvas = inputSurface.lockCanvas(null)
                try {
                    when {
                        frameIdx < introFrames -> {
                            val t = frameIdx.toFloat() / introFrames.toFloat()
                            painter.drawIntroCard(
                                canvas = canvas,
                                title = config.openingTitle,
                                subtitle = config.openingSubtitle,
                                eventMeta = "${Stage2InsightsAnalyzer.formatCompactTurkishDate(config.event.eventDate)} • ${config.event.venueName}",
                                progress = t,
                                firstSlideBitmap = decodedSlides.first().second
                            )
                        }
                        frameIdx < slidesEndFrame -> {
                            val rel = frameIdx - introFrames
                            val primaryIdx = (rel / stepPerSlide).coerceIn(0, decodedSlides.lastIndex)
                            val primaryStart = primaryIdx * stepPerSlide
                            val frameInSlide = (rel - primaryStart).coerceAtLeast(0)
                            val slideProgress = (frameInSlide.toFloat() / slideFrames.toFloat()).coerceIn(0f, 1f)

                            val nextIdx = primaryIdx + 1
                            val nextStart = nextIdx * stepPerSlide
                            val inCrossfade = nextIdx <= decodedSlides.lastIndex && rel >= nextStart
                            val crossfadeAlpha = if (inCrossfade) {
                                ((rel - nextStart).toFloat() / transitionFrames.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            val primaryTransform = computeKenBurnsTransform(slideProgress, primaryIdx, config.motionStyle)
                            val primaryPair = decodedSlides[primaryIdx]

                            if (inCrossfade) {
                                val nextProgress = ((rel - nextStart).toFloat() / slideFrames.toFloat()).coerceIn(0f, 1f)
                                val nextTransform = computeKenBurnsTransform(nextProgress, nextIdx, config.motionStyle)
                                val nextPair = decodedSlides[nextIdx]
                                painter.drawCrossfadeSlides(
                                    canvas = canvas,
                                    fromBitmap = primaryPair.second,
                                    fromTransform = primaryTransform,
                                    toBitmap = nextPair.second,
                                    toTransform = nextTransform,
                                    blend = easeInOutCubic(crossfadeAlpha),
                                    caption = if (crossfadeAlpha < 0.5f) primaryPair.first.caption else nextPair.first.caption,
                                    slideNumber = if (crossfadeAlpha < 0.5f) primaryIdx + 1 else nextIdx + 1,
                                    totalSlides = decodedSlides.size,
                                    brandTitle = config.event.hostNames
                                )
                            } else {
                                painter.drawSingleSlide(
                                    canvas = canvas,
                                    bitmap = primaryPair.second,
                                    transform = primaryTransform,
                                    caption = primaryPair.first.caption,
                                    slideNumber = primaryIdx + 1,
                                    totalSlides = decodedSlides.size,
                                    brandTitle = config.event.hostNames,
                                    fadeInAlpha = if (primaryIdx == 0 && frameInSlide < transitionFrames) {
                                        easeInOutCubic(frameInSlide.toFloat() / transitionFrames.toFloat())
                                    } else 1f
                                )
                            }
                        }
                        else -> {
                            val rel = frameIdx - slidesEndFrame
                            val t = (rel.toFloat() / outroFrames.toFloat()).coerceIn(0f, 1f)
                            painter.drawOutroCard(
                                canvas = canvas,
                                hostNames = config.event.hostNames,
                                closingLine = config.closingText,
                                progress = t,
                                lastSlideBitmap = decodedSlides.last().second
                            )
                        }
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)
                onProgress(0.14f + (((frameIdx + 1).toFloat() / totalFrames.toFloat()) * 0.84f))
            }

            drainEncoder(endOfStream = true)
            onProgress(1f)

            val durationSec = (totalFrames.toFloat() / fps.toFloat()).toInt().coerceAtLeast(1)
            Result.success(
                VideoExportResult(
                    outputFile = outputFile,
                    durationSeconds = durationSec,
                    frameCount = totalFrames,
                    width = width,
                    height = height
                )
            )
        } catch (ce: CancellationException) {
            if (outputFile.exists()) outputFile.delete()
            throw ce
        } catch (t: Throwable) {
            if (outputFile.exists()) outputFile.delete()
            Result.failure(Exception("Dinamik video oluşturulurken hata oluştu: ${t.localizedMessage ?: "Bilinmeyen hata"}"))
        } finally {
            decodedSlides.forEach { (_, bmp) ->
                if (!bmp.isRecycled) bmp.recycle()
            }
            runCatching { inputSurface?.release() }
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }
    }

    /**
     * Saves the generated MP4 video to the device Movies/Davetim collection via MediaStore.
     * Play Policy compliant: zero storage permissions required on API 29+.
     */
    suspend fun saveVideoToDeviceGallery(
        context: Context,
        mp4File: File,
        displayTitle: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        if (!mp4File.exists() || mp4File.length() == 0L) {
            return@withContext Result.failure(IllegalStateException("Video dosyası bulunamadı."))
        }
        return@withContext try {
            val cleanName = displayTitle
                .replace(Regex("[^a-zA-Z0-9çğıöşüÇĞİÖŞÜ _-]"), "")
                .trim()
                .replace(' ', '_')
                .ifBlank { "Davetim_Ani_Videosu" }
            val fileName = "${cleanName}_${System.currentTimeMillis()}.mp4"

            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Davetim")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Cihaz galerisinde video kaydı açılamadı."))

            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(mp4File).use { input ->
                    input.copyTo(out, bufferSize = 16 * 1024)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Video çıktısı yazılamadı."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val doneValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }
            Result.success(uri)
        } catch (t: Throwable) {
            Result.failure(Exception(t.localizedMessage ?: "Video cihaza kaydedilemedi."))
        }
    }

    fun shareVideoFile(context: Context, mp4File: File, event: DavetimEvent): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", mp4File)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${event.hostNames} • Dinamik Anı Videosu")
                putExtra(Intent.EXTRA_TEXT, "${event.hostNames} (${event.eventType}) özel anı videosu • DAVETİM")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Anı Videosunu Paylaş")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(Exception(t.localizedMessage ?: "Video paylaşılamadı."))
        }
    }

    private class VideoFramePainter(
        private val width: Int,
        private val height: Int,
        private val theme: VideoThemeStyle,
        private val serifTypeface: Typeface,
        private val bodyTypeface: Typeface
    ) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                theme.bgTopColor, theme.bgBottomColor, Shader.TileMode.CLAMP
            )
        }
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor))
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.captionBgColor
            style = Paint.Style.FILL
        }
        private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val matrix = Matrix()

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.titleColor
            typeface = Typeface.create(serifTypeface, Typeface.BOLD)
            textSize = (minOf(width, height) * 0.068f).coerceIn(34f, 64f)
            textAlign = Paint.Align.LEFT
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.subtitleColor
            typeface = bodyTypeface
            textSize = (minOf(width, height) * 0.030f).coerceIn(19f, 30f)
            textAlign = Paint.Align.LEFT
        }
        private val eyebrowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            typeface = Typeface.create(serifTypeface, Typeface.ITALIC)
            textSize = (minOf(width, height) * 0.036f).coerceIn(22f, 36f)
            textAlign = Paint.Align.CENTER
        }
        private val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = bodyTypeface
            textSize = (minOf(width, height) * 0.028f).coerceIn(18f, 26f)
            textAlign = Paint.Align.LEFT
        }
        private val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(225, 255, 255, 255)
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
            textSize = (minOf(width, height) * 0.022f).coerceIn(14f, 20f)
            textAlign = Paint.Align.CENTER
        }

        private fun drawBackground(canvas: Canvas) {
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        }

        private fun drawImageWithTransform(
            canvas: Canvas,
            bitmap: Bitmap,
            transform: KenBurnsTransform,
            alpha: Int
        ) {
            val bw = bitmap.width.toFloat().coerceAtLeast(1f)
            val bh = bitmap.height.toFloat().coerceAtLeast(1f)
            val cw = width.toFloat()
            val ch = height.toFloat()

            // Ambient dimmed backdrop fill so any photo aspect fills full frame aesthetically
            val coverScale = maxOf(cw / bw, ch / bh) * 1.08f
            matrix.reset()
            matrix.postTranslate(-bw / 2f, -bh / 2f)
            matrix.postScale(coverScale, coverScale)
            matrix.postTranslate(cw / 2f, ch / 2f)
            bitmapPaint.alpha = (alpha * 0.34f).toInt().coerceIn(0, 255)
            canvas.drawBitmap(bitmap, matrix, bitmapPaint)

            // Soft tint over ambient backdrop
            scrimPaint.color = Color.argb((alpha * 0.42f).toInt().coerceIn(0, 255), Color.red(theme.bgTopColor), Color.green(theme.bgTopColor), Color.blue(theme.bgTopColor))
            canvas.drawRect(0f, 0f, cw, ch, scrimPaint)

            // Editorial inset photo frame
            val padX = cw * 0.055f
            val padTop = ch * 0.075f
            val padBottom = ch * 0.145f
            val frameRect = RectF(padX, padTop, cw - padX, ch - padBottom)
            val frameW = frameRect.width()
            val frameH = frameRect.height()

            val saveCount = canvas.save()
            val clipPath = android.graphics.Path().apply {
                addRoundRect(frameRect, 30f, 30f, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            val photoAspect = bw / bh
            val frameAspect = frameW / frameH
            val baseScale = if (kotlin.math.abs(photoAspect - frameAspect) < 0.48f) {
                maxOf(frameW / bw, frameH / bh)
            } else {
                // Blend between fit & cover so tall portraits in landscape or vice versa don't over-crop
                val fitScale = minOf(frameW / bw, frameH / bh)
                val fullCover = maxOf(frameW / bw, frameH / bh)
                fitScale + (fullCover - fitScale) * 0.35f
            }

            val finalScale = baseScale * transform.scale
            val dx = frameRect.centerX() + (transform.panFractionX * frameW)
            val dy = frameRect.centerY() + (transform.panFractionY * frameH)

            matrix.reset()
            matrix.postTranslate(-bw / 2f, -bh / 2f)
            matrix.postScale(finalScale, finalScale)
            matrix.postTranslate(dx, dy)

            bitmapPaint.alpha = alpha
            canvas.drawBitmap(bitmap, matrix, bitmapPaint)

            // Subtle bottom gradient inside photo for readable overlays
            vignettePaint.shader = LinearGradient(
                0f, frameRect.bottom - frameH * 0.34f,
                0f, frameRect.bottom,
                Color.TRANSPARENT, Color.argb((alpha * 0.65f).toInt().coerceIn(0, 255), 18, 14, 12),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(frameRect, vignettePaint)
            canvas.restoreToCount(saveCount)

            borderPaint.alpha = (alpha * 0.6f).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(frameRect, 30f, 30f, borderPaint)
        }

        private fun drawEditorialOverlay(
            canvas: Canvas,
            caption: String,
            slideNumber: Int,
            totalSlides: Int,
            brandTitle: String
        ) {
            val cw = width.toFloat()
            val ch = height.toFloat()

            // Top mini brand pill
            val topLabel = "DAVETİM • $brandTitle"
            val topTextW = badgePaint.measureText(topLabel).coerceAtMost(cw * 0.72f)
            val topPill = RectF(
                cw / 2f - topTextW / 2f - 24f,
                ch * 0.025f,
                cw / 2f + topTextW / 2f + 24f,
                ch * 0.025f + 38f
            )
            pillPaint.color = Color.argb(175, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor))
            canvas.drawRoundRect(topPill, 999f, 999f, pillPaint)
            canvas.drawText(topLabel, cw / 2f, topPill.centerY() + badgePaint.textSize * 0.35f, badgePaint)

            // Bottom caption card
            if (caption.isNotBlank()) {
                val maxTextWidth = (cw * 0.78f).toInt().coerceAtLeast(180)
                val layout = StaticLayout.Builder.obtain(caption, 0, caption.length, captionPaint, maxTextWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setMaxLines(2)
                    .build()
                val boxW = maxTextWidth + 44f
                val boxH = layout.height + 28f
                val boxLeft = (cw - boxW) / 2f
                val boxTop = ch * 0.875f
                val pillRect = RectF(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH)
                pillPaint.color = theme.captionBgColor
                canvas.drawRoundRect(pillRect, 22f, 22f, pillPaint)

                canvas.save()
                canvas.translate(boxLeft + 22f, boxTop + 14f)
                layout.draw(canvas)
                canvas.restore()
            }

            // Progress dots
            val dotSpacing = 18f
            val totalDotsW = (totalSlides - 1) * dotSpacing
            val startX = cw / 2f - totalDotsW / 2f
            val dotY = ch * 0.968f
            for (i in 1..totalSlides) {
                accentPaint.color = if (i == slideNumber) theme.accentColor else Color.argb(95, Color.red(theme.titleColor), Color.green(theme.titleColor), Color.blue(theme.titleColor))
                canvas.drawCircle(startX + (i - 1) * dotSpacing, dotY, if (i == slideNumber) 5.5f else 3.8f, accentPaint)
            }
        }

        fun drawIntroCard(
            canvas: Canvas,
            title: String,
            subtitle: String,
            eventMeta: String,
            progress: Float,
            firstSlideBitmap: Bitmap
        ) {
            drawBackground(canvas)
            // Soft blurred backdrop hint from first photo
            drawImageWithTransform(
                canvas,
                firstSlideBitmap,
                KenBurnsTransform(1.06f, 0f, 0f),
                alpha = (progress * 70f).toInt().coerceIn(18, 85)
            )
            val cw = width.toFloat()
            val ch = height.toFloat()
            val cardRect = RectF(cw * 0.08f, ch * 0.24f, cw * 0.92f, ch * 0.76f)
            pillPaint.color = Color.argb(232, Color.red(theme.bgTopColor), Color.green(theme.bgTopColor), Color.blue(theme.bgTopColor))
            canvas.drawRoundRect(cardRect, 34f, 34f, pillPaint)
            borderPaint.alpha = 180
            canvas.drawRoundRect(cardRect, 34f, 34f, borderPaint)

            val alpha = (easeInOutCubic((progress * 1.4f).coerceIn(0f, 1f)) * 255f).toInt().coerceIn(40, 255)
            eyebrowPaint.alpha = alpha
            titlePaint.alpha = alpha
            subtitlePaint.alpha = alpha

            canvas.drawText("özel anılar filmi", cw / 2f, cardRect.top + cardRect.height() * 0.22f, eyebrowPaint)

            val titleWidth = (cardRect.width() * 0.86f).toInt().coerceAtLeast(200)
            val boxLeft = cw / 2f - titleWidth / 2f
            val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, titleWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(boxLeft, cardRect.top + cardRect.height() * 0.31f)
            titleLayout.draw(canvas)
            canvas.restore()

            val subLayout = StaticLayout.Builder.obtain(subtitle, 0, subtitle.length, subtitlePaint, titleWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(boxLeft, cardRect.top + cardRect.height() * 0.59f)
            subLayout.draw(canvas)
            canvas.restore()

            accentPaint.color = theme.accentColor
            canvas.drawRoundRect(
                RectF(cw / 2f - 48f, cardRect.top + cardRect.height() * 0.76f, cw / 2f + 48f, cardRect.top + cardRect.height() * 0.76f + 4f),
                4f, 4f, accentPaint
            )

            val metaLayout = StaticLayout.Builder.obtain(eventMeta, 0, eventMeta.length, subtitlePaint, titleWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(1)
                .build()
            canvas.save()
            canvas.translate(boxLeft, cardRect.top + cardRect.height() * 0.82f)
            metaLayout.draw(canvas)
            canvas.restore()
        }

        fun drawSingleSlide(
            canvas: Canvas,
            bitmap: Bitmap,
            transform: KenBurnsTransform,
            caption: String,
            slideNumber: Int,
            totalSlides: Int,
            brandTitle: String,
            fadeInAlpha: Float
        ) {
            drawBackground(canvas)
            drawImageWithTransform(canvas, bitmap, transform, (fadeInAlpha * 255f).toInt().coerceIn(0, 255))
            drawEditorialOverlay(canvas, caption, slideNumber, totalSlides, brandTitle)
        }

        fun drawCrossfadeSlides(
            canvas: Canvas,
            fromBitmap: Bitmap,
            fromTransform: KenBurnsTransform,
            toBitmap: Bitmap,
            toTransform: KenBurnsTransform,
            blend: Float,
            caption: String,
            slideNumber: Int,
            totalSlides: Int,
            brandTitle: String
        ) {
            drawBackground(canvas)
            val fromAlpha = ((1f - blend) * 255f).toInt().coerceIn(0, 255)
            val toAlpha = (blend * 255f).toInt().coerceIn(0, 255)
            drawImageWithTransform(canvas, fromBitmap, fromTransform, fromAlpha)
            drawImageWithTransform(canvas, toBitmap, toTransform, toAlpha)
            drawEditorialOverlay(canvas, caption, slideNumber, totalSlides, brandTitle)
        }

        fun drawOutroCard(
            canvas: Canvas,
            hostNames: String,
            closingLine: String,
            progress: Float,
            lastSlideBitmap: Bitmap
        ) {
            drawBackground(canvas)
            drawImageWithTransform(
                canvas,
                lastSlideBitmap,
                KenBurnsTransform(1.08f, 0f, 0f),
                alpha = ((1f - progress * 0.55f) * 85f).toInt().coerceIn(20, 95)
            )
            val cw = width.toFloat()
            val ch = height.toFloat()
            val cardRect = RectF(cw * 0.10f, ch * 0.28f, cw * 0.90f, ch * 0.72f)
            pillPaint.color = Color.argb(235, Color.red(theme.bgTopColor), Color.green(theme.bgTopColor), Color.blue(theme.bgTopColor))
            canvas.drawRoundRect(cardRect, 34f, 34f, pillPaint)
            borderPaint.alpha = 180
            canvas.drawRoundRect(cardRect, 34f, 34f, borderPaint)

            val alpha = (easeInOutCubic((progress * 1.5f).coerceIn(0f, 1f)) * 255f).toInt().coerceIn(40, 255)
            eyebrowPaint.alpha = alpha
            titlePaint.alpha = alpha
            subtitlePaint.alpha = alpha

            canvas.drawText("sonsuz anılar", cw / 2f, cardRect.top + cardRect.height() * 0.25f, eyebrowPaint)
            val textW = (cardRect.width() * 0.84f).toInt().coerceAtLeast(180)
            val boxLeft = cw / 2f - textW / 2f
            val hostLayout = StaticLayout.Builder.obtain(hostNames, 0, hostNames.length, titlePaint, textW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(boxLeft, cardRect.top + cardRect.height() * 0.34f)
            hostLayout.draw(canvas)
            canvas.restore()

            val closeLayout = StaticLayout.Builder.obtain(closingLine, 0, closingLine.length, subtitlePaint, textW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(boxLeft, cardRect.top + cardRect.height() * 0.61f)
            closeLayout.draw(canvas)
            canvas.restore()

            canvas.drawText("D A V E T İ M", cw / 2f, cardRect.top + cardRect.height() * 0.88f, eyebrowPaint)
        }
    }
}
