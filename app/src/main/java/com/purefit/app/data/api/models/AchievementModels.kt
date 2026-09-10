package com.purefit.app.data.api.models

data class AchievementDto(
    val id: String,
    val name: String,
    val description: String,
    val iconEmoji: String?,
    val isUnlocked: Boolean,
    val achievedAt: String?   // ISO date, null если не разблокировано
)
