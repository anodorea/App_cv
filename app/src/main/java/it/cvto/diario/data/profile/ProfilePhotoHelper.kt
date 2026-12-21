package it.cvto.diario.data.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

object ProfilePhotoHelper {

    private const val DIR_NAME = "profile"
    private const val PRE_CROP_MAX_DIM = 768
    private const val AVATAR_SIZE_PX = 384
    private const val JPEG_QUALITY = 85

    private fun profileDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    fun createCameraTempFile(context: Context): File =
        File(profileDir(context), "cam_tmp_${UUID.randomUUID()}.jpg")

    suspend fun saveCroppedAvatarFromUri(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            val tempFile = createCameraTempFile(context)
            try {
                val copied = context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        input.copyTo(output)
                    }
                    true
                } ?: false
                if (!copied || !tempFile.exists() || tempFile.length() == 0L) {
                    return@withContext null
                }
                processAndSaveAvatar(context, tempFile.absolutePath)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { tempFile.delete() }
            }
        }

    suspend fun saveCroppedAvatarFromFile(context: Context, sourcePath: String): String? =
        withContext(Dispatchers.IO) {
            try {
                val src = File(sourcePath)
                if (!src.exists() || src.length() == 0L) return@withContext null
                processAndSaveAvatar(context, sourcePath)
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { File(sourcePath).delete() }
            }
        }

    fun decodeAvatarBitmap(path: String, maxSize: Int = AVATAR_SIZE_PX): Bitmap? {
        val clean = path.trim()
        if (clean.isEmpty()) return null
        val file = File(clean)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(clean, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return@runCatching null

            var sampleSize = 1
            val safeMax = maxSize.coerceAtLeast(64)
            while (longest / sampleSize > safeMax * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(clean, opts)
        }.getOrNull()
    }

    fun deleteAvatarFile(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }

    fun clearProfilePhotosDir(context: Context) {
        val dir = File(context.filesDir, DIR_NAME)
        if (dir.exists()) {
            dir.listFiles()?.forEach { file ->
                if (file.isFile) runCatching { file.delete() }
            }
        }
    }

    private fun processAndSaveAvatar(context: Context, sourcePath: String): String? {
        val decoded = decodeRotatedSampled(sourcePath, PRE_CROP_MAX_DIM) ?: return null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            val side = min(decoded.width, decoded.height)
            if (side <= 0) return null
            val offsetX = (decoded.width - side) / 2
            val offsetY = (decoded.height - side) / 2
            cropped = Bitmap.createBitmap(decoded, offsetX, offsetY, side, side)
            scaled = if (side != AVATAR_SIZE_PX) {
                Bitmap.createScaledBitmap(cropped, AVATAR_SIZE_PX, AVATAR_SIZE_PX, true)
            } else {
                cropped
            }
            val dest = File(profileDir(context), "avatar_${UUID.randomUUID()}.jpg")
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            dest.absolutePath
        } catch (_: Throwable) {
            null
        } finally {
            if (scaled !== null && scaled !== cropped && scaled !== decoded) {
                runCatching { scaled.recycle() }
            }
            if (cropped !== null && cropped !== decoded) {
                runCatching { cropped.recycle() }
            }
            runCatching { decoded.recycle() }
        }
    }

    private fun decodeRotatedSampled(photoPath: String, maxDimension: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photoPath, bounds)
        val longestSide = max(bounds.outWidth, bounds.outHeight)
        if (longestSide <= 0) return@runCatching null

        var sampleSize = 1
        while (longestSide / sampleSize > maxDimension) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(photoPath, opts) ?: return@runCatching null
        val deg = readExifRotationDegrees(photoPath)
        if (deg == 0) return@runCatching raw

        val matrix = Matrix().apply { postRotate(deg.toFloat()) }
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotated !== raw) raw.recycle()
        rotated
    }.getOrNull()

    private fun readExifRotationDegrees(photoPath: String): Int = runCatching {
        when (
            ExifInterface(photoPath).getAttributeInt(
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
