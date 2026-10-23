package com.purefit.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.R
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    showCreatePlan: Boolean = false,
    isGenerating: Boolean = false,
    generationFailed: Boolean = false,
    onDismissError: () -> Unit = {},
    onCreatePlan: () -> Unit = {},
    onNavigateToProgress: () -> Unit = {},
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    reloadTrigger: Int = 0
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(context))
    val username by viewModel.username.collectAsState()
    val events by viewModel.events.collectAsState()
    val weight by viewModel.weight.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadGoogleCalendarEvents()
        viewModel.loadWeight()
    }
    LaunchedEffect(reloadTrigger) {
        viewModel.loadPlanTrainings()
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 32.dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { -40 }
        ) {
            Column {
                Text(
                    text = buildAnnotatedString {
                        append("Hey, ")
                        withStyle(SpanStyle(color = Lime)) { append(username) }
                        append(" 👋")
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_ready_to_train),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }

        if (generationFailed) {
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surface)
                    .clickable { onDismissError() }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("⚠️", fontSize = 20.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.home_plan_failed),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                    Text(
                        stringResource(R.string.home_plan_failed_hint),
                        fontSize = 12.sp,
                        color = colors.textSecondary
                    )
                }
            }
        }

        if (isGenerating) {
            Spacer(Modifier.height(20.dp))
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, 80)) + slideInVertically(tween(600, 80)) { -20 }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Lime,
                        strokeWidth = 2.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.home_plan_generating),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground
                        )
                        Text(
                            stringResource(R.string.home_plan_generating_hint),
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        if (showCreatePlan) {
            Spacer(Modifier.height(20.dp))
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600, 80)) + slideInVertically(tween(600, 80)) { -20 }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Lime)
                        .clickable { onCreatePlan() }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Color(0xFF1A1A1A))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.home_create_plan),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1A1A1A)
                        )
                        Text(
                            stringResource(R.string.home_create_plan_hint),
                            fontSize = 12.sp,
                            color = Color(0xFF3A3A3A)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(600, 100)) + slideInVertically(tween(600, 100)) { 40 }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surface)
                    .padding(16.dp)
            ) {
                WorkoutCalendar(
                    events = events,
                    onTrainingClick = onTrainingClick,
                    onTrainingReschedule = { id, newTime -> viewModel.rescheduleTraining(id, newTime) }
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(600, 200)) + slideInVertically(tween(600, 200)) { 40 }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(Modifier.weight(1f), stringResource(R.string.home_workouts_label), "0", stringResource(R.string.home_workouts_unit), colors)
                StatCard(Modifier.weight(1f), stringResource(R.string.home_streak_label), "0", stringResource(R.string.home_streak_unit), colors)
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.home_weight_label),
                    value = weight?.let { "%.1f".format(it).removeSuffix(".0") } ?: "—",
                    unit = stringResource(R.string.home_weight_unit),
                    colors = colors,
                    onClick = onNavigateToProgress
                )
            }
        }
    }
}

@Composable
private fun StatCard(modifier: Modifier, label: String, value: String, unit: String, colors: AppColors, onClick: (() -> Unit)? = null) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Lime)
        Spacer(Modifier.height(2.dp))
        Text(text = unit, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textHint)
    }
}
