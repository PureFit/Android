package com.purefit.app.data.api.models

data class RegisterRequest(
    val username: String,
    val email: String,
    val password: String,
    val passwordConfirm: String
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class RefreshRequest(
    val refreshToken: String
)

data class AuthTokenDto(
    val accessToken: String,
    val refreshToken: String,
    val hasProfile: Boolean,
    val username: String
)

data class BaseResponse<T>(
    val success: Boolean,
    val message: String?,
    val data: T?
)

data class UpdateWeightRequest(val weightKg: Double)

data class WeightEntryDto(
    val weightKg: Double,
    val loggedAt: String
)

data class CompleteProfileRequest(
    val sex: String,
    val fitnessLevel: String,
    val weightKg: Double,
    val heightCm: Int,
    val dateOfBirth: String // ISO format: "yyyy-MM-dd"
)

data class GoogleAuthRequest(val idToken: String)

data class GoogleCalendarConnectRequest(val serverAuthCode: String)

data class CalendarStatusDto(
    val isConnected: Boolean,
    val isActive: Boolean,
    val connectedEmail: String?
)

data class GoogleCalendarEventDto(
    val id: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val durationMinutes: Int,
    val isAllDay: Boolean
)

data class ProfileDto(
    val username: String,
    val avatarUrl: String?,
    val sex: String,
    val fitnessLevel: String,
    val weightKg: Double,
    val heightCm: Int,
    val dateOfBirth: String // ISO format: "yyyy-MM-dd"
)
