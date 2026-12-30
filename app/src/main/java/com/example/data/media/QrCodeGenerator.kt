package com.example.data.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.model.MediaType
import com.example.data.model.QrTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pure local QR code generator backed by ZXing Core.
 * Renders crisp, pixel-aligned QR codes suitable for scanning on screens or print.
 */
object QrCodeGenerator {

    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")
    private val BARE_DOMAIN_REGEX = Regex("^([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(/.*|\\?.*|#.*)?$")

    fun normalizeQrPayload(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return when {
            SCHEME_REGEX.matches(trimmed) -> trimmed
            BARE_DOMAIN_REGEX.matches(trimmed) -> "https://$trimmed"
            else -> trimmed
        }
    }

    fun encodeMatrix(payload: String, margin: Int = 2): BitMatrix {
        require(payload.isNotBlank()) { "Masukkan link atau teks terlebih dahulu." }
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to margin
        )
        return QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
    }

    /**
     * Renders a crisp square QR bitmap (no scaling blur) directly from ZXing BitMatrix.
     */
    fun renderPlainQrBitmap(
        payload: String,
        theme: QrTheme,
        targetSizePx: Int = 1024
    ): Bitmap {
        val matrix = encodeMatrix(payload, margin = 2)
        val matrixWidth = matrix.width
        val matrixHeight = matrix.height
        val cellSize = (targetSizePx / matrixWidth.coerceAtLeast(1)).coerceAtLeast(4)
        val width = matrixWidth * cellSize
        val height = matrixHeight * cellSize

        val fg = theme.fgColorHex.toInt()
        val bg = theme.bgColorHex.toInt()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(bg)

        val paint = Paint().apply {
            color = fg
            isAntiAlias = false
            style = Paint.Style.FILL
        }

        for (y in 0 until matrixHeight) {
            val top = (y * cellSize).toFloat()
            val bottom = top + cellSize
            for (x in 0 until matrixWidth) {
                if (matrix.get(x, y)) {
                    val left = (x * cellSize).toFloat()
                    canvas.drawRect(left, top, left + cellSize, bottom, paint)
                }
            }
        }
        return bitmap
    }

    /**
     * Renders a polished shareable PNG card (1080x1320) containing the QR code,
     * optional title label, and readable link caption.
     */
    fun renderQrCardBitmap(
        payload: String,
        label: String,
        theme: QrTheme
    ): Bitmap {
        val width = 1080
        val height = 1320
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cardBg = theme.cardBgHex.toInt()
        val qrBg = theme.bgColorHex.toInt()
        val accent = theme.accentHex.toInt()
        val subtitle = theme.subtitleHex.toInt()

        canvas.drawColor(cardBg)

        // Outer hairline border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(45, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        canvas.drawRoundRect(RectF(42f, 42f, width - 42f, height - 42f), 52f, 52f, borderPaint)

        // Clean white/theme container holding the crisp QR bitmap
        val qrContainerSize = 840f
        val qrContainerLeft = (width - qrContainerSize) / 2f
        val qrContainerTop = if (label.isNotBlank()) 190f else 150f

        val qrBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = qrBg
            style = Paint.Style.FILL
        }
        val qrRect = RectF(
            qrContainerLeft,
            qrContainerTop,
            qrContainerLeft + qrContainerSize,
            qrContainerTop + qrContainerSize
        )
        canvas.drawRoundRect(qrRect, 40f, 40f, qrBoxPaint)
        canvas.drawRoundRect(qrRect, 40f, 40f, borderPaint)

        val qrBitmap = renderPlainQrBitmap(payload, theme, targetSizePx = 760)
        try {
            val qrDrawSize = 740f
            val qrDrawLeft = (width - qrDrawSize) / 2f
            val qrDrawTop = qrContainerTop + (qrContainerSize - qrDrawSize) / 2f
            val destRect = RectF(qrDrawLeft, qrDrawTop, qrDrawLeft + qrDrawSize, qrDrawTop + qrDrawSize)
            val bitmapPaint = Paint().apply { isFilterBitmap = false }
            canvas.drawBitmap(qrBitmap, null, destRect, bitmapPaint)
        } finally {
            qrBitmap.recycle()
        }

        // Top optional title label
        val cleanLabel = label.trim()
        if (cleanLabel.isNotEmpty()) {
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accent
                textSize = 56f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val titleLayout = buildStaticLayout(cleanLabel.take(40), titlePaint, width - 160, 1.15f)
            canvas.save()
            canvas.translate(80f, 94f)
            titleLayout.draw(canvas)
            canvas.restore()
        }

        // Bottom caption with readable URL snippet
        val displayUrl = payload.removePrefix("https://").removePrefix("http://").take(68)
        val captionY = qrContainerTop + qrContainerSize + 48f
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subtitle
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val captionLayout = buildStaticLayout(displayUrl, captionPaint, width - 180, 1.25f)
        canvas.save()
        canvas.translate(90f, captionY)
        captionLayout.draw(canvas)
        canvas.restore()

        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, Color.red(subtitle), Color.green(subtitle), Color.blue(subtitle))
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("PINDAI DENGAN KAMERA", width / 2f, height - 86f, hintPaint)

        return bitmap
    }

    suspend fun renderQrToGallery(
        mediaStoreHelper: MediaStoreHelper,
        rawLink: String,
        label: String,
        theme: QrTheme,
        includeCardFrame: Boolean
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = normalizeQrPayload(rawLink)
            require(payload.isNotEmpty()) { "Masukkan link atau teks terlebih dahulu." }
            require(payload.length <= 2000) { "Tautan terlalu panjang untuk dibuat QR code." }

            val bitmap = if (includeCardFrame) {
                renderQrCardBitmap(payload, label, theme)
            } else {
                renderPlainQrBitmap(payload, theme, targetSizePx = 1024)
            }
            try {
                val baos = ByteArrayOutputStream()
                val ok = bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                if (!ok) error("Gagal membuat file gambar QR code.")
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(baos.toByteArray()),
                    rawFileName = "QR_StatusKu_$ts.png",
                    mimeType = "image/png",
                    mediaType = MediaType.PHOTO
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        lineSpacingMult: Float
    ): StaticLayout {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, lineSpacingMult)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, width, Layout.Alignment.ALIGN_CENTER, lineSpacingMult, 0f, false)
        }
    }
}
