package com.greenstage.data.repository

import android.graphics.Bitmap
import android.net.Uri
import java.io.File

interface IdCardImageRepository {
    suspend fun saveIdCardFromUri(uid: String, sourceUri: Uri): Result<String>
    suspend fun loadIdCardBitmap(uid: String, reference: String? = null): Bitmap?
    suspend fun hasReadableIdCard(uid: String, reference: String? = null): Boolean
    suspend fun removeIdCard(uid: String, reference: String? = null): Result<Unit>
    fun resolveLocalFile(uid: String, reference: String? = null): File?
}
