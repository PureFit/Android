package com.purefit.app.ui.screens.auth

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions

// Replace with your actual Web Client ID from Google Cloud Console
// (OAuth 2.0 Client ID of type "Web application")
const val GOOGLE_WEB_CLIENT_ID = "885575155619-bhaidhogq5d91nss1vlos1luhnv3thme.apps.googleusercontent.com"

fun buildGoogleSignInClient(context: Context): GoogleSignInClient {
    val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestIdToken(GOOGLE_WEB_CLIENT_ID)
        .requestEmail()
        .build()
    return GoogleSignIn.getClient(context, options)
}

fun buildGoogleCalendarSignInClient(context: Context): GoogleSignInClient {
    val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestServerAuthCode(GOOGLE_WEB_CLIENT_ID, true)
        .requestScopes(com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/calendar.readonly"))
        .requestEmail()
        .build()
    return GoogleSignIn.getClient(context, options)
}

fun getSignInIntent(context: Context): Intent =
    buildGoogleSignInClient(context).signInIntent

fun getCalendarConnectIntent(context: Context): Intent =
    buildGoogleCalendarSignInClient(context).signInIntent
