package com.purefit.app.data.signalr

import com.microsoft.signalr.HubConnection
import com.microsoft.signalr.HubConnectionBuilder
import com.microsoft.signalr.HubConnectionState
import com.purefit.app.data.api.models.AchievementDto
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

object SignalRManager {

    private const val HUB_URL = "https://backend-production-fd77.up.railway.app/hubs/achievements"

    private var connection: HubConnection? = null

    // Подписчики в UI слушают этот flow и показывают попап
    private val _newAchievement = MutableSharedFlow<AchievementDto>(extraBufferCapacity = 8)
    val newAchievement: SharedFlow<AchievementDto> = _newAchievement

    fun connect(token: String) {
        if (connection?.connectionState == HubConnectionState.CONNECTED) return

        connection = HubConnectionBuilder
            .create(HUB_URL)
            .withAccessTokenProvider(Single.just(token))
            .build()

        connection!!.on("AchievementUnlocked", { dto: AchievementDto ->
            _newAchievement.tryEmit(dto)
        }, AchievementDto::class.java)

        connection!!.start().subscribe(
            { /* подключились */ },
            { /* ошибка соединения — молча игнорируем, переподключения не нужны сейчас */ }
        )
    }

    fun disconnect() {
        connection?.stop()
        connection = null
    }
}
