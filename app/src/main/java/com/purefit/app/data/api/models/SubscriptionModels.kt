package com.purefit.app.data.api.models

data class SubscriptionStatusDto(
    val status: String,
    val currentPeriodEnd: Long?,
    val trialEndsAt: Long?,
    val priceId: String?,
    val stripeCustomerId: String?
)

data class CreateCheckoutSessionRequest(
    val priceId: String,
    val successUrl: String,
    val cancelUrl: String
)

data class CheckoutSessionResponse(
    val url: String
)

data class SubscriptionConfigDto(
    val monthlyPriceId: String,
    val annualPriceId: String,
    val publishableKey: String
)
