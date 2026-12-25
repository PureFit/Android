package com.purefit.app.data.api

object AppConfig {

    // ─── Switch here ──────────────────────────────────────────────────────────
    private const val USE_LOCAL = false
    // ─────────────────────────────────────────────────────────────────────────

    private const val LOCAL_URL    = "http://192.168.2.94:5205/"
    private const val PROD_URL     = "https://backend-production-fd77.up.railway.app/"

    private const val LOCAL_HUB   = "http://192.168.2.94:5205/hubs/achievements"
    private const val PROD_HUB    = "https://backend-production-fd77.up.railway.app/hubs/achievements"

    val baseUrl: String get() = if (USE_LOCAL) LOCAL_URL else PROD_URL
    val hubUrl:  String get() = if (USE_LOCAL) LOCAL_HUB  else PROD_HUB
}
