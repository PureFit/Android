package com.purefit.app.ui.screens.paywall

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import androidx.compose.ui.res.stringResource
import com.purefit.app.R

private data class ProFeature(val icon: ImageVector, val title: String, val subtitle: String)

@Composable
fun PaywallScreen(
    monthlyPriceId: String,
    annualPriceId: String,
    onGetCheckoutUrl: suspend (priceId: String) -> String?,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val proFeatures = listOf(
        ProFeature(Icons.Default.CalendarMonth, stringResource(R.string.paywall_feature_plans_title), stringResource(R.string.paywall_feature_plans_desc)),
        ProFeature(Icons.Default.Psychology,    stringResource(R.string.paywall_feature_coach_title), stringResource(R.string.paywall_feature_coach_desc)),
        ProFeature(Icons.Default.AutoAwesome,   stringResource(R.string.paywall_feature_adapt_title), stringResource(R.string.paywall_feature_adapt_desc))
    )

    var selectedPlan by remember { mutableStateOf("annual") }
    var isLoading by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // Close button
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = colors.textSecondary)
                }
            }

            Spacer(Modifier.height(8.dp))

            // Hero
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(Lime.copy(alpha = 0.3f), Color.Transparent))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Lime,
                    modifier = Modifier.size(44.dp)
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                stringResource(R.string.paywall_title),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )

            Spacer(Modifier.height(8.dp))

            Text(
                stringResource(R.string.paywall_subtitle),
                fontSize = 15.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )

            Spacer(Modifier.height(32.dp))

            // Features
            proFeatures.forEach { feature ->
                FeatureRow(feature, colors.card, colors.onBackground, colors.textSecondary)
                Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(28.dp))

            // Plan selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlanCard(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.paywall_plan_monthly),
                    price = "€5",
                    period = stringResource(R.string.paywall_period_month),
                    badge = null,
                    selected = selectedPlan == "monthly",
                    onClick = { selectedPlan = "monthly" },
                    colors = colors
                )
                PlanCard(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.paywall_plan_annual),
                    price = "€40",
                    period = stringResource(R.string.paywall_period_year),
                    badge = stringResource(R.string.paywall_badge_save),
                    selected = selectedPlan == "annual",
                    onClick = { selectedPlan = "annual" },
                    colors = colors
                )
            }

            Spacer(Modifier.height(28.dp))

            // CTA button
            Button(
                onClick = {
                    isLoading = true
                    val priceId = if (selectedPlan == "annual") annualPriceId else monthlyPriceId
                    scope.launch {
                        val url = onGetCheckoutUrl(priceId)
                        isLoading = false
                        if (url != null) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Lime,
                    disabledContainerColor = Lime.copy(alpha = 0.5f)
                )
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "Start Pro — ${if (selectedPlan == "annual") "€40/yr" else "€5/mo"}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                stringResource(R.string.paywall_disclaimer),
                fontSize = 12.sp,
                color = colors.textHint,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FeatureRow(
    feature: ProFeature,
    cardColor: Color,
    textColor: Color,
    subtitleColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardColor)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Lime.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(feature.icon, contentDescription = null, tint = Lime, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(feature.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = textColor)
            Text(feature.subtitle, fontSize = 13.sp, color = subtitleColor, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun PlanCard(
    modifier: Modifier,
    label: String,
    price: String,
    period: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    colors: com.purefit.app.ui.theme.AppColors
) {
    val borderColor by animateColorAsState(
        targetValue = if (selected) Lime else Color.Transparent,
        label = "border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (selected) Lime.copy(alpha = 0.08f) else colors.card,
        label = "bg"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(2.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Lime)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(badge, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                }
                Spacer(Modifier.height(6.dp))
            }
            Text(label, fontSize = 13.sp, color = colors.textSecondary)
            Spacer(Modifier.height(4.dp))
            Text(price, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text(period, fontSize = 12.sp, color = colors.textHint)
        }
    }
}
