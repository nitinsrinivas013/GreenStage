package com.greenstage.data.source.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.greenstage.data.repository.IdCardImageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Stores University ID card images in app-private internal storage keyed by authenticated user UID.
 * Avoids Firebase Storage / Base64 Firestore payloads on the Spark plan.
 */
class LocalIdCardImageRepository(
    private val context: Context
) : IdCardImageRepository {

    private val idCardDir: File
        get() = File(context.filesDir, "id_cards").apply {
            if (!exists()) mkdirs()
        }

    override fun resolveLocalFile(uid: String, reference: String?): File? {
        val safeUid = sanitizeUid(uid)
        if (safeUid.isEmpty()) return null
        val fileName = if (!reference.isNullOrBlank() && reference.startsWith("id_card_${safeUid}_")) {
            File(reference).name
        } else {
            "id_card_${safeUid}.jpg"
        }
        val target = File(idCardDir, fileName)
        return if (target.canonicalPath.startsWith(idCardDir.canonicalPath)) target else null
    }

    override suspend fun saveIdCardFromUri(uid: String, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeUid = sanitizeUid(uid)
            require(safeUid.isNotEmpty()) { "Invalid user identifier." }

            val mimeType = context.contentResolver.getType(sourceUri)?.lowercase()
            if (mimeType != null && !mimeType.startsWith("image/")) {
                error("Please select a valid image file (PNG, JPG, or WEBP).")
            }

            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("Selected file could not be read as an image.")

            val resized = scaleBitmapIfNeeded(decoded, maxDimension = 1600)
            val fileName = "id_card_${safeUid}_${System.currentTimeMillis()}.jpg"
            val destFile = File(idCardDir, fileName)

            // Clean up older ID card files belonging to this user only
            idCardDir.listFiles()
                ?.filter { it.name.startsWith("id_card_${safeUid}_") || it.name == "id_card_${safeUid}.jpg" }
                ?.forEach { it.delete() }

            FileOutputStream(destFile).use { out ->
                val ok = resized.compress(Bitmap.CompressFormat.JPEG, 88, out)
                if (!ok) error("Failed to save University ID card image.")
            }
            if (resized !== decoded) decoded.recycle()
            decoded.recycle()

            fileName
        }
    }

    override suspend fun loadIdCardBitmap(uid: String, reference: String?): Bitmap? = withContext(Dispatchers.IO) {
        val file = resolveReadableFile(uid, reference) ?: return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)
        }.getOrNull()
    }

    override suspend fun hasReadableIdCard(uid: String, reference: String?): Boolean = withContext(Dispatchers.IO) {
        resolveReadableFile(uid, reference) != null
    }

    override suspend fun removeIdCard(uid: String, reference: String?): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeUid = sanitizeUid(uid)
            if (safeUid.isNotEmpty()) {
                idCardDir.listFiles()
                    ?.filter { it.name.startsWith("id_card_${safeUid}_") || it.name == "id_card_${safeUid}.jpg" }
                    ?.forEach { it.delete() }
            }
            if (!reference.isNullOrBlank()) {
                resolveLocalFile(uid, reference)?.delete()
            }
            Unit
        }
    }

    private fun resolveReadableFile(uid: String, reference: String?): File? {
        val safeUid = sanitizeUid(uid)
        if (safeUid.isEmpty()) return null
        val specific = resolveLocalFile(uid, reference)
        if (specific != null && specific.exists() && specific.length() > 0L) {
            return specific
        }
        return idCardDir.listFiles()
            ?.firstOrNull {
                (it.name.startsWith("id_card_${safeUid}_") || it.name == "id_card_${safeUid}.jpg") &&
                    it.exists() && it.length() > 0L
            }
    }

    private fun sanitizeUid(uid: String): String =
        uid.replace(Regex("[^A-Za-z0-9_-]"), "")

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
