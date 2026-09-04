package com.purefit.app.data.repository

import android.content.Context
import android.net.Uri
import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.signalr.SignalRManager
import com.purefit.app.data.api.models.AuthTokenDto
import com.purefit.app.data.api.models.GoogleAuthRequest
import com.purefit.app.data.api.models.LoginRequest
import com.purefit.app.data.api.models.mapServerError
import com.purefit.app.data.local.TokenDataStore
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

sealed class AuthResult {
    data class Success(val hasProfile: Boolean) : AuthResult()
    data class Error(val message: String) : AuthResult()
}

class AuthRepository(private val tokenDataStore: TokenDataStore) {

    suspend fun register(
        username: String,
        email: String,
        password: String,
        passwordConfirm: String,
        avatarUri: Uri? = null,
        context: Context? = null
    ): AuthResult {
        return try {
            val textType = "text/plain".toMediaType()

            val avatarPart = if (avatarUri != null && context != null) {
                val bytes = context.contentResolver.openInputStream(avatarUri)?.readBytes()
                val mimeType = context.contentResolver.getType(avatarUri) ?: "image/jpeg"
                bytes?.let {
                    MultipartBody.Part.createFormData(
                        "avatarImg", "avatar.jpg",
                        it.toRequestBody(mimeType.toMediaType())
                    )
                }
            } else null

            val response = ApiClient.authApi.register(
                username = username.toRequestBody(textType),
                email = email.toRequestBody(textType),
                password = password.toRequestBody(textType),
                passwordConfirm = passwordConfirm.toRequestBody(textType),
                avatarImg = avatarPart
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true && body.data != null) {
                tokenDataStore.saveTokens(body.data.accessToken, body.data.refreshToken, body.data.username)
                SignalRManager.connect(body.data.accessToken)
                tokenDataStore.saveHasProfile(false)
                AuthResult.Success(hasProfile = false)
            } else {
                AuthResult.Error(mapServerError(body?.message))
            }
        } catch (e: Exception) {
            AuthResult.Error("No connection to server")
        }
    }

    suspend fun googleLogin(idToken: String): AuthResult {
        return try {
            val response = ApiClient.authApi.googleLogin(GoogleAuthRequest(idToken))
            val body = response.body()
            if (response.isSuccessful && body?.success == true && body.data != null) {
                tokenDataStore.saveTokens(body.data.accessToken, body.data.refreshToken, body.data.username)
                SignalRManager.connect(body.data.accessToken)
                tokenDataStore.saveHasProfile(body.data.hasProfile)
                AuthResult.Success(hasProfile = body.data.hasProfile)
            } else {
                AuthResult.Error(mapServerError(body?.message))
            }
        } catch (e: Exception) {
            AuthResult.Error("No connection to server")
        }
    }

    suspend fun login(email: String, password: String): AuthResult {
        return try {
            val response = ApiClient.authApi.login(LoginRequest(email, password))
            val body = response.body()
            if (response.isSuccessful && body?.success == true && body.data != null) {
                tokenDataStore.saveTokens(body.data.accessToken, body.data.refreshToken, body.data.username)
                SignalRManager.connect(body.data.accessToken)
                tokenDataStore.saveHasProfile(body.data.hasProfile)
                AuthResult.Success(hasProfile = body.data.hasProfile)
            } else {
                AuthResult.Error(mapServerError(body?.message))
            }
        } catch (e: Exception) {
            AuthResult.Error("No connection to server")
        }
    }
}
