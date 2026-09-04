package com.purefit.app.data.api

import com.purefit.app.data.api.models.RefreshRequest
import com.purefit.app.data.local.TokenDataStore
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class TokenAuthenticator(private val tokenDataStore: TokenDataStore) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // Avoid infinite loop — if we already retried once, give up
        if (response.priorResponse != null) return null

        val newAccessToken = runBlocking {
            val refreshToken = tokenDataStore.getRefreshToken() ?: return@runBlocking null

            return@runBlocking try {
                val refreshResponse = ApiClient.authApi.refresh(RefreshRequest(refreshToken))
                val body = refreshResponse.body()
                if (refreshResponse.isSuccessful && body?.success == true && body.data != null) {
                    tokenDataStore.saveTokens(
                        body.data.accessToken,
                        body.data.refreshToken,
                        body.data.username
                    )
                    body.data.accessToken
                } else {
                    tokenDataStore.clearTokens()
                    AuthEventBus.notifySessionExpired()
                    null
                }
            } catch (e: Exception) {
                tokenDataStore.clearTokens()
                AuthEventBus.notifySessionExpired()
                null
            }
        } ?: return null

        return response.request.newBuilder()
            .header("Authorization", "Bearer $newAccessToken")
            .build()
    }
}
