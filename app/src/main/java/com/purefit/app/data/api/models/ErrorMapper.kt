package com.purefit.app.data.api.models

fun mapServerError(message: String?): String = when (message) {
    "EmailExists" -> "This email is already registered"
    "UsernameExists" -> "This username is already taken"
    "PasswordsMismatch" -> "Passwords do not match"
    "InvalidCredentials" -> "Invalid email or password"
    "InvalidRefreshToken" -> "Session expired, please sign in again"
    "UserNotFound" -> "User not found"
    "ImageSaveError" -> "Failed to upload avatar"
    "UnknownError" -> "Something went wrong, please try again"
    "GoogleAuthFailed" -> "Google sign-in failed, please try again"
    "WrongAuthProvider" -> "This account uses Google Sign-In"
    "CalendarNotConnected" -> "Google Calendar is not connected"
    null -> "Something went wrong"
    else -> message
}
