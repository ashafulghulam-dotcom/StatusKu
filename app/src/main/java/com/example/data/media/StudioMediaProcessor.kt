package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.MediaType
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.SelectedToolMedia
import com.example.data.model.WatermarkConfig
import com.example.data.model.WatermarkPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin/Android engine for Tahap 4 Studio features:
 * - Quote 9:16 HD status card renderer (1080x1920 PNG)
 * - Photo / Batch Watermark applier (supports corner, center, and tiled patterns)
 * - Lossless Video -> Audio (.m4a / AAC) extractor via native MediaExtractor + MediaMuxer
 */
object StudioMediaProcessor {

    private const val QUOTE_WIDTH = 1080
    private const val QUOTE_HEIGHT = 1920

    suspend fun renderQuoteToGallery(
        mediaStoreHelper: MediaStoreHelper,
        quoteText: String,
        author: String,
        theme: QuoteTheme,
        align: QuoteAlign,
        fontSize: QuoteFontSize
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanText = quoteText.trim()
            require(cleanText.isNotEmpty()) { "Tulis teks status atau quote terlebih dahulu." }

            val bitmap = Bitmap.createBitmap(QUOTE_WIDTH, QUOTE_HEIGHT, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)

                // Diagonal gradient background
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f,
                        0f,
                        QUOTE_WIDTH.toFloat(),
                        QUOTE_HEIGHT.toFloat(),
                        theme.startColorHex.toInt(),
                        theme.endColorHex.toInt(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, QUOTE_WIDTH.toFloat(), QUOTE_HEIGHT.toFloat(), bgPaint)

                // Subtle soft radial glow accents for editorial polish
                val accentRgb = theme.accentColorHex.toInt()
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(
                        if (theme == QuoteTheme.CREAM) 28 else 26,
                        Color.red(accentRgb),
                        Color.green(accentRgb),
                        Color.blue(accentRgb)
                    )
                }
                canvas.drawCircle(QUOTE_WIDTH * 0.88f, QUOTE_HEIGHT * 0.14f, 310f, glowPaint)
                canvas.drawCircle(QUOTE_WIDTH * 0.12f, QUOTE_HEIGHT * 0.86f, 260f, glowPaint)

                // Subtle inner border frame
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    color = Color.argb(
                        if (theme == QuoteTheme.CREAM) 48 else 40,
                        Color.red(accentRgb),
                        Color.green(accentRgb),
                        Color.blue(accentRgb)
                    )
                }
                val inset = 72f
                canvas.drawRoundRect(
                    RectF(inset, inset, QUOTE_WIDTH - inset, QUOTE_HEIGHT - inset),
                    48f,
                    48f,
                    framePaint
                )

                val horizontalPadding = 128
                val textAreaWidth = QUOTE_WIDTH - (horizontalPadding * 2)
                val layoutAlignment = if (align == QuoteAlign.CENTER) {
                    Layout.Alignment.ALIGN_CENTER
                } else {
                    Layout.Alignment.ALIGN_NORMAL
                }

                val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.textColorHex.toInt()
                    textSize = fontSize.sizeSp * 1.45f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    letterSpacing = -0.01f
                }

                val quoteLayout = buildStaticLayout(cleanText, quotePaint, textAreaWidth, layoutAlignment, 1.28f)

                val cleanAuthor = author.trim()
                val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(
                        220,
                        Color.red(theme.accentColorHex.toInt()),
                        Color.green(theme.accentColorHex.toInt()),
                        Color.blue(theme.accentColorHex.toInt())
                    )
                    textSize = 38f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    letterSpacing = 0.04f
                }
                val authorLayout = if (cleanAuthor.isNotEmpty()) {
                    buildStaticLayout("— $cleanAuthor", authorPaint, textAreaWidth, layoutAlignment, 1.15f)
                } else null

                val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(
                        90,
                        Color.red(accentRgb),
                        Color.green(accentRgb),
                        Color.blue(accentRgb)
                    )
                    textSize = 180f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = if (align == QuoteAlign.CENTER) Paint.Align.CENTER else Paint.Align.LEFT
                }

                val totalContentHeight = quoteLayout.height +
                    (if (authorLayout != null) 72 + authorLayout.height else 0) +
                    110
                val startY = ((QUOTE_HEIGHT - totalContentHeight) / 2f).coerceAtLeast(220f)

                val markX = if (align == QuoteAlign.CENTER) QUOTE_WIDTH / 2f else horizontalPadding.toFloat()
                canvas.drawText("“", markX, startY + 75f, markPaint)

                canvas.save()
                canvas.translate(horizontalPadding.toFloat(), startY + 110f)
                quoteLayout.draw(canvas)
                canvas.restore()

                if (authorLayout != null) {
                    val authorY = startY + 110f + quoteLayout.height + 56f
                    // Short accent divider above author
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = accentRgb
                        alpha = 150
                        strokeWidth = 4f
                        strokeCap = Paint.Cap.ROUND
                    }
                    val lineWidth = 100f
                    val lineStartX = if (align == QuoteAlign.CENTER) {
                        (QUOTE_WIDTH - lineWidth) / 2f
                    } else {
                        horizontalPadding.toFloat()
                    }
                    canvas.drawLine(lineStartX, authorY - 26f, lineStartX + lineWidth, authorY - 26f, linePaint)

                    canvas.save()
                    canvas.translate(horizontalPadding.toFloat(), authorY)
                    authorLayout.draw(canvas)
                    canvas.restore()
                }

                val baos = ByteArrayOutputStream()
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                if (!ok) error("Gagal membuat gambar status.")

                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(baos.toByteArray()),
                    rawFileName = "QTE_StatusKu_$ts.png",
                    mimeType = "image/png",
                    mediaType = MediaType.PHOTO
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun applyWatermarkToGallery(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        sourceUri: Uri,
        config: WatermarkConfig
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val watermarkText = config.text.trim()
            require(watermarkText.isNotEmpty()) { "Masukkan teks watermark terlebih dahulu." }

            val decoded = MediaProProcessor.decodeTransformBitmap(
                context = context,
                uri = sourceUri,
                maxDimensionPx = 2048
            ) ?: error("Gagal membuka foto.")

            val mutable = if (decoded.isMutable && decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                val copy = decoded.copy(Bitmap.Config.ARGB_8888, true)
                decoded.recycle()
                copy
            }

            try {
                drawWatermark(Canvas(mutable), mutable.width, mutable.height, watermarkText, config)

                val baos = ByteArrayOutputStream()
                val ok = mutable.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                if (!ok) error("Gagal menyimpan foto dengan watermark.")

                val ts = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(baos.toByteArray()),
                    rawFileName = "WM_StatusKu_$ts.jpg",
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO
                )
            } finally {
                mutable.recycle()
            }
        }
    }

    private fun drawWatermark(
        canvas: Canvas,
        width: Int,
        height: Int,
        text: String,
        config: WatermarkConfig
    ) {
        val alpha = (config.opacity.coerceIn(0.15f, 1f) * 255f).toInt()
        val textSizePx = (min(width, height) * config.size.fractionOfWidth).coerceAtLeast(18f)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.isLightText) Color.WHITE else Color.BLACK
            this.alpha = alpha
            textSize = textSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(
                textSizePx * 0.14f,
                0f,
                textSizePx * 0.05f,
                Color.argb((alpha * 0.5f).toInt(), if (config.isLightText) 0 else 255, if (config.isLightText) 0 else 255, if (config.isLightText) 0 else 255)
            )
        }

        if (config.position == WatermarkPosition.TILE) {
            canvas.save()
            val tilePaint = Paint(textPaint).apply {
                this.alpha = (alpha * 0.55f).toInt().coerceAtLeast(24)
                clearShadowLayer()
            }
            val textW = tilePaint.measureText(text).coerceAtLeast(40f)
            val stepX = (textW + max(width * 0.14f, 120f)).coerceAtLeast(160f)
            val stepY = max(height * 0.16f, textSizePx * 4f)
            canvas.rotate(-24f, width / 2f, height / 2f)
            val startX = -width.toFloat() * 0.6f
            val endX = width.toFloat() * 1.6f
            val startY = -height.toFloat() * 0.6f
            val endY = height.toFloat() * 1.6f
            var y = startY
            var row = 0
            while (y < endY) {
                var x = startX + if (row % 2 == 0) 0f else stepX / 2f
                while (x < endX) {
                    canvas.drawText(text, x, y, tilePaint)
                    x += stepX
                }
                y += stepY
                row++
            }
            canvas.restore()
            return
        }

        val padX = textSizePx * 0.55f
        val padY = textSizePx * 0.30f
        val margin = max(min(width, height) * 0.04f, 20f)
        val textWidth = textPaint.measureText(text)
        val fm = textPaint.fontMetrics
        val textHeight = fm.descent - fm.ascent

        val boxW = textWidth + (if (config.showBackdrop) padX * 2 else 0f)
        val boxH = textHeight + (if (config.showBackdrop) padY * 2 else 0f)

        val left = when (config.position) {
            WatermarkPosition.TOP_START, WatermarkPosition.BOTTOM_START -> margin
            WatermarkPosition.TOP_END, WatermarkPosition.BOTTOM_END -> width - margin - boxW
            WatermarkPosition.CENTER -> (width - boxW) / 2f
            WatermarkPosition.TILE -> margin
        }
        val top = when (config.position) {
            WatermarkPosition.TOP_START, WatermarkPosition.TOP_END -> margin
            WatermarkPosition.BOTTOM_START, WatermarkPosition.BOTTOM_END -> height - margin - boxH
            WatermarkPosition.CENTER -> (height - boxH) / 2f
            WatermarkPosition.TILE -> margin
        }

        if (config.showBackdrop) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (config.isLightText) {
                    Color.argb((alpha * 0.48f).toInt(), 0, 0, 0)
                } else {
                    Color.argb((alpha * 0.60f).toInt(), 255, 255, 255)
                }
            }
            val rect = RectF(left, top, left + boxW, top + boxH)
            canvas.drawRoundRect(rect, boxH / 2.2f, boxH / 2.2f, badgePaint)
        }

        val baselineX = left + if (config.showBackdrop) padX else 0f
        val baselineY = top + (if (config.showBackdrop) padY else 0f) - fm.ascent
        canvas.drawText(text, baselineX, baselineY, textPaint)
    }

    /**
     * Extracts the audio track losslessly from a video into an .m4a (MP4/AAC) file
     * using native Android MediaExtractor + MediaMuxer.
     */
    suspend fun extractAudioFromVideo(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        source: SelectedToolMedia,
        onProgress: (Float) -> Unit
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "audio_ext_${System.currentTimeMillis()}.m4a")
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            extractor.setDataSource(context, source.uri, null)
            var audioTrackIndex = -1
            var audioMime = ""
            var audioFormat: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME)?.lowercase(Locale.ROOT).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioMime = mime
                    audioFormat = fmt
                    break
                }
            }

            if (audioTrackIndex < 0 || audioFormat == null) {
                return@withContext Result.failure(
                    IllegalStateException("Video ini tidak memiliki trek audio.")
                )
            }

            if (audioMime != "audio/mp4a-latm") {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Format audio ($audioMime) belum didukung untuk ekstraksi langsung ke M4A. Gunakan video MP4 (AAC)."
                    )
                )
            }

            extractor.selectTrack(audioTrackIndex)
            val bufferSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
            } else {
                512 * 1024
            }
            val buffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxerTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val totalDurationUs = (source.durationMs * 1000L).coerceAtLeast(1L)
            var samplesWritten = 0

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.offset = 0
                bufferInfo.size = sampleSize
                bufferInfo.presentationTimeUs = extractor.sampleTime
                bufferInfo.flags = extractor.sampleFlags
                muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                samplesWritten++
                if (samplesWritten % 16 == 0) {
                    onProgress((bufferInfo.presentationTimeUs.toFloat() / totalDurationUs.toFloat()).coerceIn(0f, 0.99f))
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null
            extractor.release()

            if (!tempFile.exists() || tempFile.length() == 0L || samplesWritten == 0) {
                error("Gagal mengekstrak audio dari video.")
            }

            onProgress(1f)
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val saved = tempFile.inputStream().use { input ->
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = input,
                    rawFileName = "AUD_StatusKu_$ts.m4a",
                    mimeType = "audio/mp4",
                    mediaType = MediaType.AUDIO
                )
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Gagal mengekstrak audio dari video.",
                    e
                )
            )
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempFile.delete() }
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        lineSpacingMult: Float
    ): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, alignment, lineSpacingMult, 0f, false)
        }
    }
}
