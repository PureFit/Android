package com.purefit.app.data.repository

import android.content.Context
import android.net.Uri
import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.local.TokenDataStore
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class MediaRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun uploadImage(context: Context, uri: Uri): String? {
        return try {
            val token = bearer() ?: return null
            val bytes = context.contentResolver.openInputStream(uri)?.readBytes() ?: return null
            val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
            val part = MultipartBody.Part.createFormData(
                "image", "image.jpg",
                bytes.toRequestBody(mimeType.toMediaType())
            )
            val response = ApiClient.mediaApi.uploadImage(token, part)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }
}
