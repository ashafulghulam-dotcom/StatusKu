package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.model.MediaType
import com.example.data.model.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * On-device CamScanner engine supporting:
 * - Document enhancement filters (Magic/Sharp, B&W, Grayscale, Original) + 90° rotate
 * - Multi-page PDF generation via native android.graphics.pdf.PdfDocument
 * - Persisting temporary outputs from Google ML Kit Document Scanner
 */
object CamScannerEngine {

    private const val PDF_PAGE_WIDTH = 1240  // ~150 DPI A4 width
    private const val PDF_PAGE_HEIGHT = 1754 // ~150 DPI A4 height

    suspend fun renderPreviewBitmap(
        context: Context,
        sourceUri: Uri,
        filter: ScanFilter,
        rotationDeg: Int,
        maxDimensionPx: Int = 960
    ): Bitmap? = withContext(Dispatchers.IO) {
        val base = MediaProProcessor.decodeTransformBitmap(context, sourceUri, maxDimensionPx) ?: return@withContext null
        val rotated = rotateIfNeeded(base, rotationDeg)
        try {
            applyScanFilter(rotated, filter)
        } finally {
            if (rotated !== base) base.recycle()
            rotated.recycle()
        }
    }

    suspend fun processAndSavePages(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        sourceUris: List<Uri>,
        filter: ScanFilter,
        rotationDeg: Int,
        exportPdf: Boolean,
        onProgress: (done: Int, total: Int) -> Unit
    ): Pair<List<MediaStoreHelper.SaveResult>, MediaStoreHelper.SaveResult?> = withContext(Dispatchers.IO) {
        val savedPages = mutableListOf<MediaStoreHelper.SaveResult>()
        val pdfDocument = if (exportPdf) PdfDocument() else null
        val tsBase = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

        try {
            sourceUris.forEachIndexed { index, uri ->
                val base = MediaProProcessor.decodeTransformBitmap(context, uri, 2000)
                    ?: error("Gagal membuka halaman ${index + 1}.")
                val rotated = rotateIfNeeded(base, rotationDeg)
                val filtered = applyScanFilter(rotated, filter)
                try {
                    // Save crisp JPEG page to Pictures/StatusKu
                    val baos = ByteArrayOutputStream()
                    val ok = filtered.compress(Bitmap.CompressFormat.JPEG, 92, baos)
                    if (!ok) error("Gagal menyimpan halaman scan ${index + 1}.")
                    val savedImg = mediaStoreHelper.writeStreamToGallery(
                        inputStream = ByteArrayInputStream(baos.toByteArray()),
                        rawFileName = "SCN_StatusKu_${tsBase}_P${index + 1}.jpg",
                        mimeType = "image/jpeg",
                        mediaType = MediaType.PHOTO
                    )
                    savedPages.add(savedImg)

                    // Append page to A4 PDF if requested
                    if (pdfDocument != null) {
                        val pageInfo = PdfDocument.PageInfo.Builder(PDF_PAGE_WIDTH, PDF_PAGE_HEIGHT, index + 1).create()
                        val page = pdfDocument.startPage(pageInfo)
                        drawFittedPage(page.canvas, filtered)
                        pdfDocument.finishPage(page)
                    }
                } finally {
                    if (rotated !== base) base.recycle()
                    rotated.recycle()
                    filtered.recycle()
                }
                onProgress(index + 1, sourceUris.size)
            }

            var savedPdf: MediaStoreHelper.SaveResult? = null
            if (pdfDocument != null && sourceUris.isNotEmpty()) {
                val tempPdf = File(context.cacheDir, "scan_$tsBase.pdf")
                try {
                    tempPdf.outputStream().use { out ->
                        pdfDocument.writeTo(out)
                    }
                    savedPdf = tempPdf.inputStream().use { input ->
                        mediaStoreHelper.writePdfToDownloads(
                            inputStream = input,
                            rawFileName = "SCAN_StatusKu_$tsBase.pdf"
                        )
                    }
                } finally {
                    runCatching { tempPdf.delete() }
                }
            }
            savedPages to savedPdf
        } finally {
            runCatching { pdfDocument?.close() }
        }
    }

    suspend fun persistMlKitScan(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        pageUris: List<Uri>,
        pdfUri: Uri?
    ): Pair<List<MediaStoreHelper.SaveResult>, MediaStoreHelper.SaveResult?> = withContext(Dispatchers.IO) {
        val tsBase = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val savedPages = mutableListOf<MediaStoreHelper.SaveResult>()

        pageUris.forEachIndexed { index, uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    mediaStoreHelper.writeStreamToGallery(
                        inputStream = input,
                        rawFileName = "SCN_StatusKu_${tsBase}_P${index + 1}.jpg",
                        mimeType = "image/jpeg",
                        mediaType = MediaType.PHOTO
                    )
                }
            }.getOrNull()?.let { savedPages.add(it) }
        }

        val savedPdf = pdfUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    mediaStoreHelper.writePdfToDownloads(
                        inputStream = input,
                        rawFileName = "SCAN_StatusKu_$tsBase.pdf"
                    )
                }
            }.getOrNull()
        }

        savedPages to savedPdf
    }

    private fun drawFittedPage(canvas: Canvas, bitmap: Bitmap) {
        canvas.drawColor(Color.WHITE)
        val margin = 40f
        val availW = PDF_PAGE_WIDTH - margin * 2
        val availH = PDF_PAGE_HEIGHT - margin * 2
        val scale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = (PDF_PAGE_WIDTH - drawW) / 2f
        val top = (PDF_PAGE_HEIGHT - drawH) / 2f
        val dest = RectF(left, top, left + drawW, top + drawH)
        canvas.drawBitmap(bitmap, null, dest, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    private fun rotateIfNeeded(bitmap: Bitmap, rotationDeg: Int): Bitmap {
        val norm = ((rotationDeg % 360) + 360) % 360
        if (norm == 0) return bitmap
        val matrix = Matrix().apply { postRotate(norm.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun applyScanFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        when (filter) {
            ScanFilter.ORIGINAL -> {
                canvas.drawBitmap(source, 0f, 0f, paint)
            }
            ScanFilter.GRAYSCALE -> {
                val cm = ColorMatrix().apply { setSaturation(0f) }
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(source, 0f, 0f, paint)
            }
            ScanFilter.MAGIC -> {
                // Boost contrast & brighten paper background for crisp document legibility
                val contrast = 1.38f
                val translate = -28f
                val cm = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate + 38f,
                        0f, contrast, 0f, 0f, translate + 38f,
                        0f, 0f, contrast, 0f, translate + 38f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                paint.colorFilter = ColorMatrixColorFilter(cm)
                canvas.drawBitmap(source, 0f, 0f, paint)
            }
            ScanFilter.BW -> {
                // High-contrast crisp black-and-white photocopy style
                val width = source.width
                val height = source.height
                val pixels = IntArray(width * height)
                source.getPixels(pixels, 0, width, 0, 0, width, height)
                var lumSum = 0L
                val lums = IntArray(pixels.size)
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val lum = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
                    lums[i] = lum
                    lumSum += lum
                }
                val mean = (lumSum / pixels.size.coerceAtLeast(1)).toInt()
                val threshold = (mean - 18).coerceIn(85, 195)
                for (i in pixels.indices) {
                    pixels[i] = if (lums[i] >= threshold) Color.WHITE else Color.BLACK
                }
                out.setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }
        return out
    }
}
