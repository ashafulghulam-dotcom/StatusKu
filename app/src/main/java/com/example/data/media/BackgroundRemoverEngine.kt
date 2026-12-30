package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.MediaType
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * Dual-engine Background Remover:
 * 1) Google ML Kit Subject Segmentation (on-device Play Services model, handles people & objects).
 * 2) Pure offline BFS corner color flood-fill chroma remover (works everywhere with adjustable tolerance).
 */
object BackgroundRemoverEngine {

    suspend fun removeBackground(
        context: Context,
        sourceUri: Uri,
        engine: BgRemoveEngine,
        tolerance: Int = 42
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = MediaProProcessor.decodeTransformBitmap(
                context = context,
                uri = sourceUri,
                maxDimensionPx = 1280
            ) ?: error("Gagal membuka foto.")

            val input = if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                val copy = decoded.copy(Bitmap.Config.ARGB_8888, false)
                decoded.recycle()
                copy
            }

            try {
                when (engine) {
                    BgRemoveEngine.AUTO_MLKIT -> runMlKitSegmentation(input)
                    BgRemoveEngine.COLOR_CHROMA -> removeUniformBackground(input, tolerance.coerceIn(10, 95))
                }
            } finally {
                input.recycle()
            }
        }
    }

    private suspend fun runMlKitSegmentation(source: Bitmap): Bitmap {
        val options = SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
        val segmenter = SubjectSegmentation.getClient(options)
        return try {
            val inputImage = InputImage.fromBitmap(source, 0)
            suspendCancellableCoroutine { cont ->
                segmenter.process(inputImage)
                    .addOnSuccessListener { result ->
                        val fg = result.foregroundBitmap
                        if (fg != null) {
                            val safeCopy = fg.copy(Bitmap.Config.ARGB_8888, false)
                            cont.resume(safeCopy)
                        } else {
                            cont.resumeWithException(
                                IllegalStateException("Subjek tidak terdeteksi. Coba mode Warna Latar atau foto lain.")
                            )
                        }
                    }
                    .addOnFailureListener { e ->
                        val msg = e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Model AI perangkat belum tersedia. Coba mode Warna Latar (Offline)."
                        cont.resumeWithException(IllegalStateException(msg, e))
                    }
            }
        } finally {
            runCatching { segmenter.close() }
        }
    }

    /**
     * Flood-fills from the four corners removing pixels within color tolerance.
     * Ideal for product photos, logos, solid studio backdrops, or offline fallback.
     */
    fun removeUniformBackground(source: Bitmap, tolerance: Int): Bitmap {
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val visited = BooleanArray(width * height)
        val queue = ArrayDeque<Int>()

        val maxChannelDiff = tolerance * 2
        val maxTotalDiff = tolerance * 4

        val seeds = intArrayOf(
            0,
            width - 1,
            (height - 1) * width,
            width * height - 1
        )
        for (seed in seeds) {
            if (!visited[seed]) {
                val baseColor = pixels[seed]
                if (Color.alpha(baseColor) == 0) continue
                val baseR = Color.red(baseColor)
                val baseG = Color.green(baseColor)
                val baseB = Color.blue(baseColor)

                visited[seed] = true
                queue.add(seed)

                while (queue.isNotEmpty()) {
                    val idx = queue.removeFirst()
                    pixels[idx] = Color.TRANSPARENT

                    val x = idx % width
                    val y = idx / width

                    val neighbors = intArrayOf(
                        if (x > 0) idx - 1 else -1,
                        if (x < width - 1) idx + 1 else -1,
                        if (y > 0) idx - width else -1,
                        if (y < height - 1) idx + width else -1
                    )
                    for (n in neighbors) {
                        if (n >= 0 && !visited[n]) {
                            val c = pixels[n]
                            val dr = abs(Color.red(c) - baseR)
                            val dg = abs(Color.green(c) - baseG)
                            val db = abs(Color.blue(c) - baseB)
                            if (dr <= maxChannelDiff && dg <= maxChannelDiff && db <= maxChannelDiff &&
                                (dr + dg + db) <= maxTotalDiff
                            ) {
                                visited[n] = true
                                queue.add(n)
                            }
                        }
                    }
                }
            }
        }

        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, width, 0, 0, width, height)
        return out
    }

    fun applyBackgroundFill(cutout: Bitmap, fillPreset: BgFillPreset): Bitmap {
        val colorHex = fillPreset.colorHex ?: return cutout.copy(Bitmap.Config.ARGB_8888, false)
        val composed = Bitmap.createBitmap(cutout.width, cutout.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(composed)
        canvas.drawColor(colorHex.toInt())
        canvas.drawBitmap(cutout, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return composed
    }

    suspend fun saveCutoutToGallery(
        mediaStoreHelper: MediaStoreHelper,
        cutout: Bitmap,
        fillPreset: BgFillPreset
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val finalBitmap = applyBackgroundFill(cutout, fillPreset)
            try {
                val baos = ByteArrayOutputStream()
                val ok = finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
                if (!ok) error("Gagal menyimpan gambar PNG.")
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(baos.toByteArray()),
                    rawFileName = "BG_StatusKu_$ts.png",
                    mimeType = "image/png",
                    mediaType = MediaType.PHOTO
                )
            } finally {
                if (finalBitmap !== cutout) finalBitmap.recycle()
            }
        }
    }
}
