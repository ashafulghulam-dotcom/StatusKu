package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.MediaType
import com.example.data.model.StickerConfig
import com.example.data.model.StickerShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure local WhatsApp Sticker creator.
 * Renders a 512x512 WebP sticker with transparent background outside the cutout shape,
 * optional crisp white border, and bold meme-style outlined text.
 */
object StickerMakerEngine {

    const val STICKER_SIZE = 512
    private const val WHATSAPP_MAX_BYTES = 100_000

    suspend fun renderStickerBitmap(
        context: Context,
        sourceUri: Uri,
        config: StickerConfig
    ): Bitmap = withContext(Dispatchers.IO) {
        val decoded = MediaProProcessor.decodeTransformBitmap(
            context = context,
            uri = sourceUri,
            maxDimensionPx = 1024
        ) ?: error("Gagal membuka foto untuk stiker.")

        try {
            composeSticker(decoded, config)
        } finally {
            decoded.recycle()
        }
    }

    suspend fun createStickerToGallery(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        sourceUri: Uri,
        config: StickerConfig
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val sticker = renderStickerBitmap(context, sourceUri, config)
            try {
                val webpBytes = encodeWebpUnderLimit(sticker)
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(webpBytes),
                    rawFileName = "STK_StatusKu_$ts.webp",
                    mimeType = "image/webp",
                    mediaType = MediaType.PHOTO
                )
            } finally {
                sticker.recycle()
            }
        }
    }

    private fun encodeWebpUnderLimit(bitmap: Bitmap): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val qualities = listOf(92, 82, 72, 62, 52, 42, 32)
        var best = ByteArray(0)
        for (q in qualities) {
            val baos = ByteArrayOutputStream()
            val ok = bitmap.compress(format, q, baos)
            if (!ok) error("Gagal mengonversi stiker ke WebP.")
            best = baos.toByteArray()
            if (best.size <= WHATSAPP_MAX_BYTES) break
        }
        return best
    }

    private fun composeSticker(source: Bitmap, config: StickerConfig): Bitmap {
        val output = Bitmap.createBitmap(STICKER_SIZE, STICKER_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT)

        val borderPx = if (config.whiteBorder) config.borderWidthPx.coerceIn(0, 26).toFloat() else 0f
        val outerPad = 14f

        when (config.shape) {
            StickerShape.POLAROID -> drawPolaroid(canvas, source, config, outerPad)
            StickerShape.CIRCLE -> drawClippedShape(canvas, source, config.shape, outerPad, borderPx)
            StickerShape.ROUNDED -> drawClippedShape(canvas, source, config.shape, outerPad, borderPx)
            StickerShape.SQUARE -> drawClippedShape(canvas, source, config.shape, outerPad, borderPx)
        }

        // Meme-style text overlays (top and/or bottom)
        val topClean = config.topText.trim().uppercase(Locale.ROOT)
        val bottomClean = config.bottomText.trim().uppercase(Locale.ROOT)

        if (topClean.isNotEmpty()) {
            drawMemeText(
                canvas = canvas,
                text = topClean,
                topY = 26f,
                alignBottom = false
            )
        }
        if (bottomClean.isNotEmpty()) {
            val bottomAnchor = if (config.shape == StickerShape.POLAROID) {
                STICKER_SIZE - 30f
            } else {
                STICKER_SIZE - 26f
            }
            drawMemeText(
                canvas = canvas,
                text = bottomClean,
                topY = bottomAnchor,
                alignBottom = true,
                isPolaroidCaption = config.shape == StickerShape.POLAROID
            )
        }

        return output
    }

    private fun drawClippedShape(
        canvas: Canvas,
        source: Bitmap,
        shape: StickerShape,
        outerPad: Float,
        borderPx: Float
    ) {
        val outerRect = RectF(outerPad, outerPad, STICKER_SIZE - outerPad, STICKER_SIZE - outerPad)
        val innerRect = RectF(
            outerRect.left + borderPx,
            outerRect.top + borderPx,
            outerRect.right - borderPx,
            outerRect.bottom - borderPx
        )

        val outerPath = buildShapePath(shape, outerRect)
        val innerPath = buildShapePath(shape, innerRect)

        // Subtle drop shadow under white border for crisp legibility on light chat themes
        if (borderPx > 0f) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
                setShadowLayer(8f, 0f, 3f, Color.argb(65, 0, 0, 0))
            }
            canvas.drawPath(outerPath, borderPaint)
        }

        // Draw center-cropped source clipped inside inner shape
        canvas.save()
        canvas.clipPath(innerPath)
        val srcRect = centerCropRect(source.width, source.height, innerRect.width(), innerRect.height())
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, srcRect, innerRect, imgPaint)
        canvas.restore()
    }

    private fun drawPolaroid(
        canvas: Canvas,
        source: Bitmap,
        config: StickerConfig,
        outerPad: Float
    ) {
        val frameRect = RectF(
            outerPad + 20f,
            outerPad,
            STICKER_SIZE - outerPad - 20f,
            STICKER_SIZE - outerPad
        )
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.whiteBorder) Color.WHITE else Color.rgb(245, 245, 245)
            style = Paint.Style.FILL
            setShadowLayer(12f, 0f, 5f, Color.argb(75, 0, 0, 0))
        }
        canvas.drawRoundRect(frameRect, 20f, 20f, framePaint)

        val sideInset = 22f
        val topInset = 22f
        val bottomChin = 104f
        val photoRect = RectF(
            frameRect.left + sideInset,
            frameRect.top + topInset,
            frameRect.right - sideInset,
            frameRect.bottom - bottomChin
        )
        val innerPath = Path().apply {
            addRoundRect(photoRect, 10f, 10f, Path.Direction.CW)
        }

        // Subtle tinted backdrop for transparent cutouts
        val bgTint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(236, 242, 240)
        }
        canvas.drawPath(innerPath, bgTint)

        canvas.save()
        canvas.clipPath(innerPath)
        val srcRect = centerCropRect(source.width, source.height, photoRect.width(), photoRect.height())
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, srcRect, photoRect, imgPaint)
        canvas.restore()
    }

    private fun buildShapePath(shape: StickerShape, rect: RectF): Path {
        return Path().apply {
            when (shape) {
                StickerShape.CIRCLE -> addOval(rect, Path.Direction.CW)
                StickerShape.ROUNDED -> {
                    val radius = (min(rect.width(), rect.height()) * 0.16f).coerceAtLeast(18f)
                    addRoundRect(rect, radius, radius, Path.Direction.CW)
                }
                StickerShape.SQUARE, StickerShape.POLAROID -> addRoundRect(rect, 10f, 10f, Path.Direction.CW)
            }
        }
    }

    private fun centerCropRect(srcW: Int, srcH: Int, dstW: Float, dstH: Float): Rect {
        val targetAspect = dstW / dstH.coerceAtLeast(1f)
        val srcAspect = srcW.toFloat() / srcH.toFloat().coerceAtLeast(1f)
        return if (srcAspect > targetAspect) {
            val cropW = (srcH * targetAspect).toInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / targetAspect).toInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }

    private fun drawMemeText(
        canvas: Canvas,
        text: String,
        topY: Float,
        alignBottom: Boolean,
        isPolaroidCaption: Boolean = false
    ) {
        val maxWidth = STICKER_SIZE - 64
        val textSize = when {
            isPolaroidCaption -> 42f
            text.length > 26 -> 40f
            text.length > 16 -> 48f
            else -> 56f
        }

        if (isPolaroidCaption) {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(24, 24, 27)
                this.textSize = textSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val layout = buildLayout(text, paint, maxWidth)
            val drawY = max(STICKER_SIZE - 110f, topY - layout.height)
            canvas.save()
            canvas.translate(32f, drawY)
            layout.draw(canvas)
            canvas.restore()
            return
        }

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.textSize = textSize
            style = Paint.Style.STROKE
            strokeWidth = textSize * 0.19f
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            style = Paint.Style.FILL
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val strokeLayout = buildLayout(text, strokePaint, maxWidth)
        val fillLayout = buildLayout(text, fillPaint, maxWidth)
        val drawY = if (alignBottom) (topY - fillLayout.height).coerceAtLeast(16f) else topY

        canvas.save()
        canvas.translate(32f, drawY)
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.05f)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, 1.05f, 0f, false)
        }
    }
}
