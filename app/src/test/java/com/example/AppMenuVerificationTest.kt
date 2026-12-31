package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.SavedMediaEntity
import com.example.data.media.BackgroundRemoverEngine
import com.example.data.media.CamScannerEngine
import com.example.data.media.MediaStoreHelper
import com.example.data.media.QrCodeGenerator
import com.example.data.media.StickerMakerEngine
import com.example.data.model.BgFillPreset
import com.example.data.model.MainTab
import com.example.data.model.MediaSortOption
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.QrTheme
import com.example.data.model.SavedFilter
import com.example.data.model.ScanFilter
import com.example.data.model.StatusFilter
import com.example.data.model.StatusItem
import com.example.data.model.StickerConfig
import com.example.data.model.StickerShape
import com.example.data.model.StudioTool
import com.example.data.model.ToolMode
import com.example.data.model.WhatsAppVariant
import com.example.ui.viewmodel.SavedUiState
import com.example.ui.viewmodel.StatusUiState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppMenuVerificationTest {

    @Test
    fun `all primary tabs studio tools and tool modes are registered uniquely`() {
        val tabs = MainTab.entries
        assertEquals(5, tabs.size)
        assertEquals(tabs.size, tabs.map { it.route }.toSet().size)

        val expectedStudioTools = setOf(
            StudioTool.DIRECT_CHAT,
            StudioTool.STICKER_MAKER,
            StudioTool.BG_REMOVER,
            StudioTool.CAM_SCANNER,
            StudioTool.QR_CODE,
            StudioTool.QUOTE_MAKER,
            StudioTool.WATERMARK,
            StudioTool.AUDIO_EXTRACT
        )
        assertEquals(expectedStudioTools, StudioTool.entries.toSet())

        val expectedToolModes = setOf(
            ToolMode.COMPRESS,
            ToolMode.CONVERT,
            ToolMode.EDIT_SPLIT
        )
        assertEquals(expectedToolModes, ToolMode.entries.toSet())
    }

    @Test
    fun `fileprovider resolves all configured statusku export directories`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "${context.packageName}.fileprovider"

        val externalDirs = listOf(
            File(context.getExternalFilesDir("Pictures"), "StatusKu/test.jpg"),
            File(context.getExternalFilesDir("Movies"), "StatusKu/test.mp4"),
            File(context.getExternalFilesDir("Music"), "StatusKu/test.m4a"),
            File(context.getExternalFilesDir("Documents"), "StatusKu/test.pdf"),
            File(context.filesDir, "StatusKu/fallback.bin"),
            File(context.cacheDir, "shared/share.png")
        )

        externalDirs.forEach { file ->
            file.parentFile?.mkdirs()
            if (!file.exists()) file.writeText("ok")
            val uri = FileProvider.getUriForFile(context, authority, file)
            assertEquals("content", uri.scheme)
            assertEquals(authority, uri.authority)
            assertTrue("Expected URI path to contain file name ${file.name}", uri.toString().contains(file.name))
        }
    }

    @Test
    fun `status ui state filtering sorting and search work accurately`() {
        val items = listOf(
            StatusItem(
                uri = Uri.parse("content://wa/1"),
                fileName = "alpha_photo.jpg",
                mimeType = "image/jpeg",
                mediaType = MediaType.PHOTO,
                sizeBytes = 500L,
                lastModified = 100L,
                variant = WhatsAppVariant.STANDARD,
                isSaved = false
            ),
            StatusItem(
                uri = Uri.parse("content://wa/2"),
                fileName = "beta_video.mp4",
                mimeType = "video/mp4",
                mediaType = MediaType.VIDEO,
                sizeBytes = 2_000L,
                lastModified = 300L,
                variant = WhatsAppVariant.STANDARD,
                isSaved = true
            ),
            StatusItem(
                uri = Uri.parse("content://wa/3"),
                fileName = "gamma_photo.png",
                mimeType = "image/png",
                mediaType = MediaType.PHOTO,
                sizeBytes = 1_000L,
                lastModified = 200L,
                variant = WhatsAppVariant.STANDARD,
                isSaved = true
            )
        )

        val base = StatusUiState(items = items)
        assertEquals(1, base.unsavedCount)
        assertEquals(2, base.savedCount)
        assertEquals(1, base.copy(filter = StatusFilter.UNSAVED).filteredItems.size)
        assertEquals(2, base.copy(filter = StatusFilter.SAVED).filteredItems.size)
        assertEquals(2, base.copy(filter = StatusFilter.PHOTO).filteredItems.size)
        assertEquals(1, base.copy(filter = StatusFilter.VIDEO).filteredItems.size)
        assertEquals(
            listOf("beta_video.mp4", "gamma_photo.png", "alpha_photo.jpg"),
            base.copy(sortOption = MediaSortOption.NEWEST).filteredItems.map { it.fileName }
        )
        assertEquals(
            listOf("alpha_photo.jpg", "gamma_photo.png", "beta_video.mp4"),
            base.copy(sortOption = MediaSortOption.OLDEST).filteredItems.map { it.fileName }
        )
        assertEquals(
            listOf("beta_video.mp4", "gamma_photo.png", "alpha_photo.jpg"),
            base.copy(sortOption = MediaSortOption.LARGEST).filteredItems.map { it.fileName }
        )
        assertEquals(
            listOf("alpha_photo.jpg", "gamma_photo.png", "beta_video.mp4"),
            base.copy(sortOption = MediaSortOption.SMALLEST).filteredItems.map { it.fileName }
        )
        assertEquals(
            listOf("alpha_photo.jpg", "beta_video.mp4", "gamma_photo.png"),
            base.copy(sortOption = MediaSortOption.NAME).filteredItems.map { it.fileName }
        )
        assertEquals(
            listOf("gamma_photo.png"),
            base.copy(searchQuery = "GAMMA").filteredItems.map { it.fileName }
        )
    }

    @Test
    fun `saved ui state studio filter includes all seven studio media sources`() {
        val studioSources = listOf(
            MediaSource.QUOTE_CREATED,
            MediaSource.WATERMARKED,
            MediaSource.AUDIO_EXTRACTED,
            MediaSource.QR_CREATED,
            MediaSource.STICKER_CREATED,
            MediaSource.BG_REMOVED,
            MediaSource.SCAN_CREATED
        )
        val nonStudioSources = listOf(
            MediaSource.WHATSAPP_STATUS,
            MediaSource.WHATSAPP_BUSINESS_STATUS,
            MediaSource.SOCIAL_DOWNLOAD,
            MediaSource.COMPRESSED,
            MediaSource.CONVERTED,
            MediaSource.IMPORTED
        )

        var idCounter = 1L
        val entities = (studioSources + nonStudioSources).map { source ->
            val mediaType = if (source == MediaSource.AUDIO_EXTRACTED) MediaType.AUDIO else MediaType.PHOTO
            SavedMediaEntity(
                id = idCounter++,
                savedUri = "content://saved/$source",
                originKey = "key_$source",
                fileName = "${source.name.lowercase()}.png",
                mimeType = if (mediaType == MediaType.AUDIO) "audio/mp4" else "image/png",
                mediaType = mediaType.name,
                source = source.name,
                sizeBytes = 1024L,
                savedAt = idCounter * 100L,
                isFavorite = source == MediaSource.QR_CREATED
            )
        }

        val state = SavedUiState(allItems = entities)
        assertEquals(1, state.favoriteCount)
        assertEquals(1, state.compressedCount)
        assertEquals(1, state.convertedCount)
        assertEquals(studioSources.size, state.copy(filter = SavedFilter.STUDIO).filteredItems.size)
        assertEquals(2, state.copy(filter = SavedFilter.WA_STATUS).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.SOCIAL).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.COMPRESSED).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.CONVERTED).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.IMPORTED).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.AUDIO).filteredItems.size)
        assertEquals(entities.size - 1, state.copy(filter = SavedFilter.PHOTO).filteredItems.size)
        assertEquals(0, state.copy(filter = SavedFilter.VIDEO).filteredItems.size)
        assertEquals(1, state.copy(filter = SavedFilter.FAVORITE).filteredItems.size)
        assertEquals(entities.size * 1024L, state.totalSizeBytes)
    }

    @Test
    fun `background remover clears uniform corners and preserves opaque subject`() {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(src)
        canvas.drawColor(Color.WHITE)
        val paint = android.graphics.Paint().apply { color = Color.rgb(20, 120, 80) }
        canvas.drawRect(18f, 18f, 46f, 46f, paint)

        val cutout = BackgroundRemoverEngine.removeUniformBackground(src, tolerance = 25)
        try {
            assertEquals(Color.TRANSPARENT, cutout.getPixel(0, 0))
            assertEquals(Color.TRANSPARENT, cutout.getPixel(63, 0))
            assertEquals(Color.TRANSPARENT, cutout.getPixel(0, 63))
            assertEquals(Color.TRANSPARENT, cutout.getPixel(63, 63))
            assertEquals(255, Color.alpha(cutout.getPixel(32, 32)))

            val filled = BackgroundRemoverEngine.applyBackgroundFill(cutout, BgFillPreset.EMERALD)
            try {
                assertEquals(BgFillPreset.EMERALD.colorHex!!.toInt(), filled.getPixel(0, 0))
                assertEquals(255, Color.alpha(filled.getPixel(32, 32)))
            } finally {
                filled.recycle()
            }

            val transparentCopy = BackgroundRemoverEngine.applyBackgroundFill(cutout, BgFillPreset.TRANSPARENT)
            try {
                assertEquals(Color.TRANSPARENT, transparentCopy.getPixel(0, 0))
                assertTrue(transparentCopy !== cutout)
            } finally {
                transparentCopy.recycle()
            }
        } finally {
            cutout.recycle()
            src.recycle()
        }
    }

    @Test
    fun `qr generator renders plain and framed bitmaps across all themes`() {
        assertEquals("https://example.com/statusku", QrCodeGenerator.normalizeQrPayload("example.com/statusku"))
        assertEquals("https://statusku.app", QrCodeGenerator.normalizeQrPayload("https://statusku.app"))
        assertEquals("", QrCodeGenerator.normalizeQrPayload("   "))

        QrTheme.entries.forEach { theme ->
            val plain = QrCodeGenerator.renderPlainQrBitmap("https://example.com", theme, targetSizePx = 256)
            assertTrue(plain.width >= 100 && plain.width == plain.height)
            plain.recycle()

            val card = QrCodeGenerator.renderQrCardBitmap("https://example.com", "StatusKu", theme)
            assertEquals(1080, card.width)
            assertEquals(1320, card.height)
            card.recycle()
        }
    }

    @Test
    fun `mediastore helper formatting and sanitization work cleanly`() {
        assertEquals("wa_STANDARD_foto.jpg", MediaStoreHelper.buildFileKey(WhatsAppVariant.STANDARD, "foto.jpg"))
        assertEquals("wa_BUSINESS_vid.mp4", MediaStoreHelper.buildFileKey(WhatsAppVariant.BUSINESS, "vid.mp4"))
        assertEquals("halo_dunia.jpg", MediaStoreHelper.sanitizeFileName("halo dunia!?.jpg"))
        assertEquals("image/webp", MediaStoreHelper.guessMimeType("webp", MediaType.PHOTO))
        assertEquals("audio/mp4", MediaStoreHelper.guessMimeType("m4a", MediaType.AUDIO))
        assertEquals("video/mp4", MediaStoreHelper.guessMimeType("mp4", MediaType.VIDEO))
        assertEquals("—", MediaStoreHelper.formatFileSize(0L))
        assertEquals("512 B", MediaStoreHelper.formatFileSize(512L))
        assertTrue(MediaStoreHelper.formatFileSize(2048L).contains("KB"))
    }

    @Test
    fun `sticker maker and camscanner render valid bitmaps from local file uri`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "menu_verify_src.png")
        val sample = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        Canvas(sample).drawColor(Color.rgb(40, 130, 100))
        FileOutputStream(tempFile).use { out ->
            sample.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        sample.recycle()

        val sourceUri = Uri.fromFile(tempFile)
        try {
            StickerShape.entries.forEach { shape ->
                val sticker = StickerMakerEngine.renderStickerBitmap(
                    context = context,
                    sourceUri = sourceUri,
                    config = StickerConfig(
                        shape = shape,
                        whiteBorder = true,
                        topText = "HALO",
                        bottomText = "STATUSKU"
                    )
                )
                assertEquals(StickerMakerEngine.STICKER_SIZE, sticker.width)
                assertEquals(StickerMakerEngine.STICKER_SIZE, sticker.height)
                sticker.recycle()
            }

            ScanFilter.entries.forEach { filter ->
                val scanned = CamScannerEngine.renderPreviewBitmap(
                    context = context,
                    sourceUri = sourceUri,
                    filter = filter,
                    rotationDeg = 90,
                    maxDimensionPx = 200
                )
                assertNotNull("Expected CamScanner preview bitmap for $filter", scanned)
                assertEquals(80, scanned!!.width)
                assertEquals(120, scanned.height)
                scanned.recycle()
            }
        } finally {
            tempFile.delete()
        }
    }
}
