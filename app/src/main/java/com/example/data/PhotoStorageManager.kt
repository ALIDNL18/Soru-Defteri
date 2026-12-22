package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

class PhotoStorageManager(private val context: Context) {

    private val questionsDir: File
        get() = ensureDir(File(context.filesDir, "questions"))

    private val cameraCacheDir: File
        get() = ensureDir(File(context.cacheDir, "camera_captures"))

    private val authority: String
        get() = "${context.packageName}.fileprovider"

    private fun ensureDir(dir: File): File {
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Depolama klasörü oluşturulamadı: ${dir.absolutePath}")
        }
        return dir
    }

    /**
     * Creates a temporary file and returns its FileProvider URI for ActivityResultContracts.TakePicture.
     */
    fun createTempCameraUri(): Pair<Uri, File> {
        val tempFile = File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, authority, tempFile)
        return uri to tempFile
    }

    /**
     * Returns a shareable content URI for an already saved internal photo file.
     */
    fun getShareUri(photoPath: String): Uri? {
        val file = File(photoPath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(context, authority, file)
        }.getOrNull()
    }

    /**
     * Copies the URI stream once to a local temp file, decodes safely (supporting JPEG/PNG/WebP/HEIC/AVIF
     * via ImageDecoder on API 28+ with software allocation, or BitmapFactory on API 24-27), applies
     * rotation, downscales (max 1920px longest side), and saves JPEG in internal app storage.
     */
    suspend fun saveFromUri(sourceUri: Uri, extraRotationDegrees: Int = 0): String =
        withContext(Dispatchers.IO) {
            val tempImport = File(cameraCacheDir, "import_${UUID.randomUUID()}.tmp")
            try {
                val inputStream = context.contentResolver.openInputStream(sourceUri)
                    ?: throw IOException("Seçilen fotoğraf açılamadı ($sourceUri)")
                inputStream.use { input ->
                    FileOutputStream(tempImport).use { output ->
                        val copied = input.copyTo(output)
                        if (copied <= 0L) {
                            throw IOException("Seçilen fotoğraf dosyası boş")
                        }
                    }
                }

                val maxDimension = 1920
                val (decoded, rotationToApply) = decodeFromLocalFile(
                    file = tempImport,
                    maxDimension = maxDimension,
                    extraRotationDegrees = extraRotationDegrees
                )

                val transformed = transformBitmap(decoded, rotationToApply, maxDimension)
                val destFile = File(questionsDir, "q_${UUID.randomUUID()}.jpg")
                try {
                    FileOutputStream(destFile).use { out ->
                        val ok = transformed.compress(Bitmap.CompressFormat.JPEG, 86, out)
                        out.flush()
                        if (!ok) {
                            throw IOException("Fotoğraf JPEG olarak sıkıştırılamadı")
                        }
                    }
                } finally {
                    if (transformed !== decoded) {
                        decoded.recycle()
                    }
                    transformed.recycle()
                }
                destFile.absolutePath
            } finally {
                runCatching { tempImport.delete() }
            }
        }

    private fun decodeFromLocalFile(
        file: File,
        maxDimension: Int,
        extraRotationDegrees: Int
    ): Pair<Bitmap, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(file)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                // Software allocator is required for Bitmap.createBitmap / JPEG compress.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val longest = maxOf(width, height)
                if (longest > maxDimension) {
                    val scale = maxDimension.toFloat() / longest.toFloat()
                    val targetW = (width * scale).toInt().coerceAtLeast(1)
                    val targetH = (height * scale).toInt().coerceAtLeast(1)
                    decoder.setTargetSize(targetW, targetH)
                }
            }
            // ImageDecoder automatically applies EXIF orientation on API 28+.
            return bitmap to extraRotationDegrees
        }

        val exifRotation = readExifRotation(file)
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            throw IOException("Fotoğraf biçimi okunamadı (${file.length()} byte)")
        }

        var sampleSize = 1
        while (
            boundsOptions.outWidth / sampleSize > maxDimension * 1.5 ||
            boundsOptions.outHeight / sampleSize > maxDimension * 1.5
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: throw IOException("Fotoğraf çözümlenemedi")
        return decoded to (exifRotation + extraRotationDegrees)
    }

    /**
     * Rotates an existing saved internal photo 90 degrees clockwise and returns the new file path.
     * Writing to a new file ensures Compose/Coil immediately displays the updated orientation.
     */
    suspend fun rotateSavedPhoto(existingPath: String, degrees: Int = 90): String =
        withContext(Dispatchers.IO) {
            val sourceFile = File(existingPath)
            if (!sourceFile.exists()) return@withContext existingPath

            val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath)
                ?: return@withContext existingPath
            val rotated = transformBitmap(decoded, degrees, 1920)
            val destFile = File(questionsDir, "q_${UUID.randomUUID()}.jpg")
            try {
                FileOutputStream(destFile).use { out ->
                    rotated.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    out.flush()
                }
            } finally {
                if (rotated !== decoded) decoded.recycle()
                rotated.recycle()
            }

            runCatching { sourceFile.delete() }
            destFile.absolutePath
        }

    suspend fun deletePhoto(photoPath: String) = withContext(Dispatchers.IO) {
        if (photoPath.isBlank()) return@withContext
        runCatching {
            val file = File(photoPath)
            if (file.exists() && file.absolutePath.startsWith(questionsDir.absolutePath)) {
                file.delete()
            }
        }
    }

    suspend fun saveDownloadedPhoto(bytes: ByteArray, syncUuid: String): String =
        withContext(Dispatchers.IO) {
            val safeName = syncUuid.replace(Regex("[^a-zA-Z0-9_-]"), "")
            val destFile = File(questionsDir, "q_sync_${safeName}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                out.write(bytes)
                out.flush()
            }
            destFile.absolutePath
        }

    private fun readExifRotation(file: File): Int {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            ) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    private fun transformBitmap(src: Bitmap, rotationDegrees: Int, maxDimension: Int): Bitmap {
        val matrix = Matrix()
        val longest = maxOf(src.width, src.height)
        if (longest > maxDimension) {
            val scale = maxDimension.toFloat() / longest.toFloat()
            matrix.postScale(scale, scale)
        }
        val normalizedRotation = ((rotationDegrees % 360) + 360) % 360
        if (normalizedRotation != 0) {
            matrix.postRotate(normalizedRotation.toFloat())
        }
        return if (matrix.isIdentity) {
            src
        } else {
            Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        }
    }
}
