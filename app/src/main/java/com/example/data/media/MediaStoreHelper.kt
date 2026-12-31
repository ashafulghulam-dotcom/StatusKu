package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.data.model.MediaType
import com.example.data.model.StatusItem
import com.example.data.model.WhatsAppVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

class MediaStoreHelper(private val context: Context) {

    fun buildWhatsAppInitialUri(variant: WhatsAppVariant): Uri {
        val docId = when (variant) {
            WhatsAppVariant.STANDARD -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
                } else {
                    "primary:WhatsApp/Media/.Statuses"
                }
            }
            WhatsAppVariant.BUSINESS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"
                } else {
                    "primary:WhatsApp Business/Media/.Statuses"
                }
            }
        }
        return DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            docId
        )
    }

    fun hasPersistedReadPermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val target = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any {
            it.uri == target && it.isReadPermission
        }
    }

    fun persistTreePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
        context.contentResolver.takePersistableUriPermission(uri, flags)
    }

    fun releaseTreePermission(treeUriString: String?) {
        if (treeUriString.isNullOrBlank()) return
        runCatching {
            val uri = Uri.parse(treeUriString)
            context.contentResolver.releasePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    suspend fun loadStatuses(
        treeUriString: String,
        variant: WhatsAppVariant,
        savedOriginKeys: Set<String>
    ): List<StatusItem> = withContext(Dispatchers.IO) {
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext emptyList()
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        if (!root.canRead()) return@withContext emptyList()

        // If the user picked the parent Media folder instead of .Statuses directly, look inside .Statuses
        val statusDir = if (root.name.equals(".Statuses", ignoreCase = true)) {
            root
        } else {
            root.findFile(".Statuses")?.takeIf { it.isDirectory } ?: root
        }

        statusDir.listFiles()
            .asSequence()
            .filter { it.isFile && it.canRead() }
            .mapNotNull { doc ->
                val name = doc.name ?: return@mapNotNull null
                if (name.equals(".nomedia", ignoreCase = true) || name.startsWith(".")) {
                    return@mapNotNull null
                }
                val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                val mediaType = when {
                    ext in IMAGE_EXTENSIONS -> MediaType.PHOTO
                    ext in VIDEO_EXTENSIONS -> MediaType.VIDEO
                    else -> return@mapNotNull null
                }
                val mimeType = doc.type ?: guessMimeType(ext, mediaType)
                val uri = doc.uri
                StatusItem(
                    uri = uri,
                    fileName = name,
                    mimeType = mimeType,
                    mediaType = mediaType,
                    sizeBytes = doc.length(),
                    lastModified = doc.lastModified(),
                    variant = variant,
                    isSaved = savedOriginKeys.contains(uri.toString()) ||
                        savedOriginKeys.contains(buildFileKey(variant, name))
                )
            }
            .sortedByDescending { it.lastModified }
            .toList()
    }

    data class SaveResult(
        val savedUri: Uri,
        val fileName: String,
        val sizeBytes: Long
    )

    suspend fun saveFromContentUri(
        sourceUri: Uri,
        displayName: String?,
        mimeType: String?,
        mediaType: MediaType
    ): Result<SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = sanitizeFileName(
                displayName ?: queryDisplayName(sourceUri) ?: generateFileName(mediaType, null)
            )
            val resolvedMime = mimeType
                ?: context.contentResolver.getType(sourceUri)
                ?: guessMimeType(safeName.substringAfterLast('.', ""), mediaType)

            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                writeStreamToGallery(input, safeName, resolvedMime, mediaType)
            } ?: error("Tidak dapat membaca file sumber.")
        }
    }

    suspend fun writeStreamToGallery(
        inputStream: InputStream,
        rawFileName: String,
        mimeType: String,
        mediaType: MediaType,
        onBytesCopied: ((Long) -> Unit)? = null
    ): SaveResult = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(rawFileName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = when (mediaType) {
                MediaType.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                MediaType.AUDIO -> MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                MediaType.PHOTO -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relativePath = when (mediaType) {
                MediaType.VIDEO -> "${Environment.DIRECTORY_MOVIES}/StatusKu"
                MediaType.AUDIO -> "${Environment.DIRECTORY_MUSIC}/StatusKu"
                MediaType.PHOTO -> "${Environment.DIRECTORY_PICTURES}/StatusKu"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values)
                ?: error("Gagal membuat file di penyimpanan perangkat.")

            try {
                var totalCopied = 0L
                resolver.openOutputStream(itemUri)?.use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 2)
                    var read = inputStream.read(buffer)
                    while (read >= 0) {
                        output.write(buffer, 0, read)
                        totalCopied += read
                        onBytesCopied?.invoke(totalCopied)
                        read = inputStream.read(buffer)
                    }
                    output.flush()
                } ?: error("Gagal membuka penyimpanan untuk menulis media.")

                val completeValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, completeValues, null, null)

                SaveResult(savedUri = itemUri, fileName = safeName, sizeBytes = totalCopied)
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        } else {
            val baseDir = context.getExternalFilesDir(
                when (mediaType) {
                    MediaType.VIDEO -> Environment.DIRECTORY_MOVIES
                    MediaType.AUDIO -> Environment.DIRECTORY_MUSIC
                    MediaType.PHOTO -> Environment.DIRECTORY_PICTURES
                }
            ) ?: context.filesDir
            val targetDir = File(baseDir, "StatusKu").apply { mkdirs() }
            val targetFile = uniqueFile(targetDir, safeName)
            var totalCopied = 0L
            FileOutputStream(targetFile).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 2)
                var read = inputStream.read(buffer)
                while (read >= 0) {
                    output.write(buffer, 0, read)
                    totalCopied += read
                    onBytesCopied?.invoke(totalCopied)
                    read = inputStream.read(buffer)
                }
                output.flush()
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            SaveResult(savedUri = contentUri, fileName = targetFile.name, sizeBytes = totalCopied)
        }
    }

    suspend fun writePdfToDownloads(
        inputStream: InputStream,
        rawFileName: String
    ): SaveResult = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(rawFileName).let {
            if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/StatusKu")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values)
                ?: error("Gagal membuat file PDF di folder Unduhan.")
            try {
                var totalCopied = 0L
                resolver.openOutputStream(itemUri)?.use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 2)
                    var read = inputStream.read(buffer)
                    while (read >= 0) {
                        output.write(buffer, 0, read)
                        totalCopied += read
                        read = inputStream.read(buffer)
                    }
                    output.flush()
                } ?: error("Gagal membuka penyimpanan PDF.")
                resolver.update(itemUri, ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }, null, null)
                SaveResult(savedUri = itemUri, fileName = safeName, sizeBytes = totalCopied)
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }
        } else {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
            val targetDir = File(baseDir, "StatusKu").apply { mkdirs() }
            val targetFile = uniqueFile(targetDir, safeName)
            var totalCopied = 0L
            FileOutputStream(targetFile).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 2)
                var read = inputStream.read(buffer)
                while (read >= 0) {
                    output.write(buffer, 0, read)
                    totalCopied += read
                    read = inputStream.read(buffer)
                }
                output.flush()
            }
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            SaveResult(savedUri = contentUri, fileName = targetFile.name, sizeBytes = totalCopied)
        }
    }

    suspend fun deleteSavedFile(uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content" && uri.authority == "media") {
                context.contentResolver.delete(uri, null, null) > 0
            } else if (uri.authority == "${context.packageName}.fileprovider") {
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                true
            }
        }.getOrDefault(false)
    }

    fun isMediaAccessible(uriString: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriString)
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
        }.getOrDefault(false)
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        directorySize(context.cacheDir)
    }

    suspend fun clearCacheDir(): Long = withContext(Dispatchers.IO) {
        val before = directorySize(context.cacheDir)
        runCatching {
            context.cacheDir.listFiles()?.forEach { child ->
                // Preserve Coil's image_cache subfolder if active or clear safely
                child.deleteRecursively()
            }
        }
        val after = directorySize(context.cacheDir)
        (before - after).coerceAtLeast(0L)
    }

    private fun directorySize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun queryMimeAndType(uri: Uri): Pair<String, MediaType> {
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        val type = when {
            mime.startsWith("video/", ignoreCase = true) -> MediaType.VIDEO
            mime.startsWith("audio/", ignoreCase = true) -> MediaType.AUDIO
            else -> MediaType.PHOTO
        }
        return mime to type
    }

    fun shareMedia(uri: Uri, mimeType: String, chooserTitle: String = "Bagikan media") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun repostToWhatsApp(
        uri: Uri,
        mimeType: String,
        variant: WhatsAppVariant = WhatsAppVariant.STANDARD
    ): Boolean {
        val pm = context.packageManager
        val directIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            setPackage(variant.packageName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (directIntent.resolveActivity(pm) != null) {
            context.startActivity(directIntent)
            return true
        }
        val fallbackPackage = if (variant == WhatsAppVariant.STANDARD) {
            WhatsAppVariant.BUSINESS.packageName
        } else {
            WhatsAppVariant.STANDARD.packageName
        }
        val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            setPackage(fallbackPackage)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (fallbackIntent.resolveActivity(pm) != null) {
            context.startActivity(fallbackIntent)
            return true
        }
        shareMedia(uri, mimeType, "Kirim ke WhatsApp")
        return false
    }

    fun openExternalUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun openMediaExternally(uri: Uri, mimeType: String, chooserTitle: String = "Putar dengan…"): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openDirectWhatsAppChat(
        phoneDigits: String,
        message: String,
        variant: WhatsAppVariant = WhatsAppVariant.STANDARD
    ): Boolean {
        val cleanDigits = phoneDigits.filter { it.isDigit() }
        if (cleanDigits.length < 7) return false
        val encodedText = Uri.encode(message.trim())
        val uri = if (encodedText.isNotEmpty()) {
            Uri.parse("https://api.whatsapp.com/send?phone=$cleanDigits&text=$encodedText")
        } else {
            Uri.parse("https://api.whatsapp.com/send?phone=$cleanDigits")
        }
        val pm = context.packageManager
        val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(variant.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (directIntent.resolveActivity(pm) != null) {
            context.startActivity(directIntent)
            return true
        }
        val fallbackPkg = if (variant == WhatsAppVariant.STANDARD) {
            WhatsAppVariant.BUSINESS.packageName
        } else {
            WhatsAppVariant.STANDARD.packageName
        }
        val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(fallbackPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (fallbackIntent.resolveActivity(pm) != null) {
            context.startActivity(fallbackIntent)
            return true
        }
        // Fallback to browser wa.me link
        return runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        }.getOrDefault(false)
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty()) "${base}_$index.$ext" else "${base}_$index"
            candidate = File(dir, nextName)
            index++
        }
        return candidate
    }

    companion object {
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")
        private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "3gp", "webm", "mov")

        fun buildFileKey(variant: WhatsAppVariant, fileName: String): String {
            return "wa_${variant.name}_$fileName"
        }

        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .replace(Regex("_+"), "_")
                .replace(Regex("_+\\."), ".")
                .trim('_', '.')
            if (cleaned.isEmpty()) return generateFileName(MediaType.PHOTO, null)
            return if (cleaned.length > 80) {
                val ext = cleaned.substringAfterLast('.', "")
                val base = cleaned.substringBeforeLast('.', cleaned).take(70)
                if (ext.isNotEmpty() && ext.length <= 6) "$base.$ext" else base
            } else {
                cleaned
            }
        }

        fun generateFileName(mediaType: MediaType, extension: String?): String {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val ext = extension?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
                ?: when (mediaType) {
                    MediaType.VIDEO -> "mp4"
                    MediaType.AUDIO -> "m4a"
                    MediaType.PHOTO -> "jpg"
                }
            val prefix = when (mediaType) {
                MediaType.VIDEO -> "VID_StatusKu"
                MediaType.AUDIO -> "AUD_StatusKu"
                MediaType.PHOTO -> "IMG_StatusKu"
            }
            return "${prefix}_$timestamp.$ext"
        }

        fun guessMimeType(ext: String, mediaType: MediaType): String {
            return when (ext.lowercase(Locale.ROOT)) {
                "mp4", "m4v" -> "video/mp4"
                "webm" -> "video/webm"
                "mov" -> "video/quicktime"
                "3gp" -> "video/3gpp"
                "mkv" -> "video/x-matroska"
                "m4a", "aac" -> "audio/mp4"
                "mp3" -> "audio/mpeg"
                "ogg", "opus" -> "audio/ogg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "jpg", "jpeg" -> "image/jpeg"
                else -> when (mediaType) {
                    MediaType.VIDEO -> "video/mp4"
                    MediaType.AUDIO -> "audio/mp4"
                    MediaType.PHOTO -> "image/jpeg"
                }
            }
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "—"
            val units = arrayOf("B", "KB", "MB", "GB")
            val digitGroup = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
            val value = bytes / 1024.0.pow(digitGroup.toDouble())
            return if (digitGroup == 0) {
                "${bytes} B"
            } else {
                String.format(Locale.getDefault(), "%.1f %s", value, units[digitGroup])
            }
        }

        fun formatRelativeTime(timestampMillis: Long): String {
            if (timestampMillis <= 0L) return ""
            val diff = (System.currentTimeMillis() - timestampMillis).coerceAtLeast(0L)
            val minutes = diff / 60_000L
            val hours = minutes / 60L
            val days = hours / 24L
            return when {
                minutes < 1 -> "Baru saja"
                minutes < 60 -> "$minutes mnt lalu"
                hours < 24 -> "$hours jam lalu"
                days == 1L -> "Kemarin"
                days < 7 -> "$days hari lalu"
                else -> SimpleDateFormat("dd MMM", Locale("id", "ID")).format(Date(timestampMillis))
            }
        }
    }
}
