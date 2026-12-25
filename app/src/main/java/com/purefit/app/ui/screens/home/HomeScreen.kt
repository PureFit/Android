package com.purefit.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.R
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.ui.theme.*
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    showCreatePlan: Boolean = false,
    isGenerating: Boolean = false,
    generationFailed: Boolean = false,
    onDismissError: () -> Unit = {},
    onCreatePlan: () -> Unit = {},
    onNavigateToProgress: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToWorkouts: () -> Unit = {},
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    reloadTrigger: Int = 0
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(context))

    val username by viewModel.username.collectAsState()
    val avatarUrl by viewModel.avatarUrl.collectAsState()
    val events by viewModel.events.collectAsState()
    val weight by viewModel.weight.collectAsState()
    val sessionCount by viewModel.sessionCount.collectAsState()
    val streak by viewModel.streak.collectAsState()
    val quickWorkouts by viewModel.quickWorkouts.collectAsState()
    val muscleStats by viewModel.muscleStats.collectAsState()
    val muscleSvg by viewModel.muscleSvg.collectAsState()
    val todayExerciseImages by viewModel.todayExerciseImages.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadGoogleCalendarEvents()
        viewModel.loadWeight()
        viewModel.loadStats()
    }
    LaunchedEffect(reloadTrigger) { viewModel.loadPlanTrainings() }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(80); visible = true }

    var showCalendar by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val todayEvent = events.firstOrNull { it.startTime.toLocalDate() == today && it.type == WorkoutEventType.PLANNED }
    val freeWindow = remember(events, todayEvent) { computeFreeWindow(events, today, todayEvent) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = Dimens.screenH)
            .padding(top = Dimens.base, bottom = Dimens.xxl)
    ) {
        // ── Header ──────────────────────────────────────────────────────────────
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { -24 }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatTodayDate(today),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${stringResource(R.string.home_greeting_start)} $username",
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.onBackground
                    )
                }
                Spacer(Modifier.width(Dimens.md))
                AvatarCircle(username = username, avatarUrl = avatarUrl, onClick = onNavigateToProfile)
            }
        }

        // ── Week strip ──────────────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.xl))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, 60)) + slideInVertically(tween(400, 60)) { 20 }
        ) {
            WeekStrip(today = today, events = events)
        }

        // ── Status banners ──────────────────────────────────────────────────────
        if (generationFailed) {
            Spacer(Modifier.height(Dimens.base))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surface)
                    .clickable { onDismissError() }
                    .padding(horizontal = Dimens.base, vertical = Dimens.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Text("⚠️", fontSize = 20.sp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_plan_failed), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                    Text(stringResource(R.string.home_plan_failed_hint), fontSize = 12.sp, color = colors.textSecondary)
                }
            }
        }

        if (isGenerating) {
            Spacer(Modifier.height(Dimens.base))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surface)
                    .padding(horizontal = Dimens.base, vertical = Dimens.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Lime, strokeWidth = 2.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_plan_generating), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                    Text(stringResource(R.string.home_plan_generating_hint), fontSize = 12.sp, color = colors.textSecondary)
                }
            }
        }

        // ── Today's workout card ─────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.base))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, 100)) + slideInVertically(tween(400, 100)) { 32 }
        ) {
            TodayWorkoutCard(
                event = todayEvent,
                exerciseImages = todayExerciseImages,
                showCreatePlan = showCreatePlan,
                onStart = { todayEvent?.let { onTrainingClick(it.trainingSetId ?: return@let, it.planTrainingId) } },
                onDetails = { todayEvent?.let { onTrainingClick(it.trainingSetId ?: return@let, it.planTrainingId) } },
                onCreatePlan = onCreatePlan
            )
        }

        // ── "Или потренируйся сейчас" row (empty state only) ────────────────────
        if (todayEvent == null && showCreatePlan && quickWorkouts.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.xl))
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(400, 120))
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Или потренируйся сейчас",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground
                        )
                        Text(
                            text = "Все",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Lime,
                            modifier = Modifier.clickable { onNavigateToWorkouts() }
                        )
                    }
                    Spacer(Modifier.height(Dimens.md))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(Dimens.md),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        items(quickWorkouts) { set ->
                            QuickWorkoutCard(
                                set = set,
                                onClick = { onTrainingClick(set.id, null) }
                            )
                        }
                    }
                }
            }
        }

        // ── Free time window card ────────────────────────────────────────────────
        if (freeWindow != null) {
            Spacer(Modifier.height(Dimens.md))
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(400, 140))
            ) {
                FreeWindowCard(freeWindow)
            }
        }

        // ── Recovery card ────────────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.md))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, 160))
        ) {
            MuscleRecoveryCard(stats = muscleStats, muscleSvg = muscleSvg)
        }

        // ── Stats row ────────────────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.xl))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, 180)) + slideInVertically(tween(400, 180)) { 32 }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                StatCard(modifier = Modifier.weight(1f), label = stringResource(R.string.home_workouts_label), value = sessionCount?.toString() ?: "—", unit = stringResource(R.string.home_workouts_unit), colors = colors)
                StatCard(modifier = Modifier.weight(1f), label = stringResource(R.string.home_streak_label), value = streak?.toString() ?: "—", unit = stringResource(R.string.home_streak_unit), colors = colors)
                StatCard(modifier = Modifier.weight(1f), label = stringResource(R.string.home_weight_label), value = weight?.let { "%.1f".format(it).removeSuffix(".0") } ?: "—", unit = stringResource(R.string.home_weight_unit), colors = colors, onClick = onNavigateToProgress)
            }
        }

        // ── Calendar button ──────────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.xl))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.button))
                .background(colors.surfaceVariant)
                .clickable { showCalendar = !showCalendar }
                .padding(horizontal = Dimens.base, vertical = Dimens.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = Lime, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.home_show_calendar), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
        }

        // ── Calendar (expanded) ──────────────────────────────────────────────────
        if (showCalendar) {
            Spacer(Modifier.height(Dimens.md))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surface)
                    .padding(Dimens.base)
            ) {
                WorkoutCalendar(
                    events = events,
                    onTrainingClick = onTrainingClick,
                    onTrainingReschedule = { id, newTime -> viewModel.rescheduleTraining(id, newTime) }
                )
            }
        }
    }
}

// ── Week strip ────────────────────────────────────────────────────────────────

@Composable
private fun WeekStrip(today: LocalDate, events: List<WorkoutEvent>) {
    val colors = LocalAppColors.current
    val weekStart = today.with(DayOfWeek.MONDAY)
    val eventDates = events.map { it.startTime.toLocalDate() }.toSet()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        (0..6).forEach { offset ->
            val date = weekStart.plusDays(offset.toLong())
            val isToday = date == today
            val hasEvent = eventDates.contains(date)
            val accentColor = if (colors.isDark) Lime else LimeText

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("ru")).take(2).replaceFirstChar { it.uppercase() },
                    fontSize = 11.sp,
                    color = if (isToday) colors.onBackground else colors.textSecondary,
                    fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(Radius.md))
                        .background(if (isToday) colors.onBackground else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = date.dayOfMonth.toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isToday) colors.background else colors.onBackground.copy(alpha = 0.6f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isToday && hasEvent -> accentColor
                                hasEvent -> accentColor.copy(alpha = 0.4f)
                                else -> Color.Transparent
                            }
                        )
                )
            }
        }
    }
}

// ── Today's workout card ──────────────────────────────────────────────────────

@Composable
private fun TodayWorkoutCard(
    event: WorkoutEvent?,
    exerciseImages: List<String> = emptyList(),
    showCreatePlan: Boolean,
    onStart: () -> Unit,
    onDetails: () -> Unit,
    onCreatePlan: () -> Unit
) {
    val colors = LocalAppColors.current

    if (event == null) {
        if (showCreatePlan) {
            // Empty state — big lime CTA card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.cardLg))
                    .background(Lime)
                    .padding(Dimens.xl)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
                    Text(
                        text = "Собери план\nпод свою цель",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color(0xFF12160A)
                    )
                    Text(
                        text = "4 коротких вопроса. План учтёт твой спорт, дни и оборудование.",
                        fontSize = 15.sp,
                        color = Color(0xFF12160A).copy(alpha = 0.75f)
                    )
                    Spacer(Modifier.height(Dimens.sm))
                    Button(
                        onClick = onCreatePlan,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(Radius.button),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF12160A),
                            contentColor = Color.White
                        )
                    ) {
                        Text("Начать", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.cardLg))
                    .background(colors.surface)
                    .padding(Dimens.xl),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
                    Text(stringResource(R.string.home_no_workout_today), style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
                    OutlinedButton(
                        onClick = onCreatePlan,
                        shape = RoundedCornerShape(Radius.button)
                    ) {
                        Text(stringResource(R.string.home_schedule_workout))
                    }
                }
            }
        }
        return
    }

    // Has workout — cycling exercise images as background
    val hasImages = exerciseImages.isNotEmpty()
    val imageIndex by produceState(initialValue = 0, exerciseImages) {
        while (exerciseImages.size > 1) {
            delay(2500)
            value = (value + 1) % exerciseImages.size
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.cardLg))
    ) {
        // Background: cycling images or solid Lime
        if (hasImages) {
            androidx.compose.animation.Crossfade(
                targetState = imageIndex,
                animationSpec = tween(800),
                label = "exercise_image"
            ) { idx ->
                AsyncImage(
                    model = exerciseImages.getOrNull(idx),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentScale = ContentScale.Crop
                )
            }
            // Dark gradient overlay
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(Lime)
            )
        }

        // Content on top
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(Dimens.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            val textColor = if (hasImages) Color.White else Color(0xFF12160A)
            val subColor = if (hasImages) Color.White.copy(alpha = 0.65f) else Color(0xFF12160A).copy(alpha = 0.6f)

            Text(
                text = stringResource(R.string.home_today_workout),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = subColor
            )
            Text(
                text = event.title,
                style = MaterialTheme.typography.headlineLarge,
                color = textColor
            )
            Text(
                text = "${event.durationMinutes} мин",
                fontSize = 14.sp,
                color = subColor,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(Radius.button),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasImages) Lime else Color(0xFF12160A),
                        contentColor = if (hasImages) Color(0xFF12160A) else Color.White
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_start_workout), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Button(
                    onClick = onDetails,
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(Radius.button),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = if (hasImages) Color.White else Color(0xFF12160A)
                    )
                ) {
                    Text(stringResource(R.string.home_view_composition), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
            }
        }
    }
}

// ── Free time window card ─────────────────────────────────────────────────────

private data class FreeWindow(val start: LocalTime, val end: LocalTime)

@Composable
private fun FreeWindowCard(window: FreeWindow) {
    val colors = LocalAppColors.current
    val fmt = DateTimeFormatter.ofPattern("H:mm")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .padding(horizontal = Dimens.base, vertical = Dimens.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.md)
    ) {
        Text("🕐", fontSize = 20.sp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_free_window, window.start.format(fmt), window.end.format(fmt)),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Text(
                text = stringResource(R.string.home_free_window_fits),
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
    }
}

// ── Muscle recovery card ──────────────────────────────────────────────────────

private fun hoursElapsed(lastUpdatedAt: String): Long = try {
    val updated = java.time.Instant.parse(lastUpdatedAt)
    java.time.Duration.between(updated, java.time.Instant.now()).toHours()
} catch (_: Exception) { 0L }

@Composable
private fun MuscleRecoveryCard(stats: List<WorkloadStatDto>, muscleSvg: String?) {
    val colors = LocalAppColors.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .padding(Dimens.base)
    ) {
        if (stats.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    Icon(Icons.Outlined.Person, null, tint = colors.textHint.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                    Icon(Icons.Outlined.Person, null, tint = colors.textHint.copy(alpha = 0.3f), modifier = Modifier.size(48.dp))
                }
                Text("После первой тренировки карта покажет, какие мышцы готовы.", fontSize = 13.sp, color = colors.textSecondary, lineHeight = 18.sp)
            }
        } else {
            val ready   = stats.filter { hoursElapsed(it.lastUpdatedAt) >= it.recoveryHoursMin }
            val resting = stats.filter { hoursElapsed(it.lastUpdatedAt) < it.recoveryHoursMin }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // SVG muscle body
                Box(
                    modifier = Modifier
                        .width(130.dp)
                        .height(150.dp)
                ) {
                    if (muscleSvg != null) {
                        AndroidView(
                            factory = { ctx ->
                                android.webkit.WebView(ctx).apply {
                                    settings.javaScriptEnabled = false
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    isHorizontalScrollBarEnabled = false
                                    isVerticalScrollBarEnabled = false
                                }
                            },
                            update = { webView ->
                                val svgContent = if (colors.isDark)
                                    muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                                else muscleSvg
                                val html = """<!DOCTYPE html><html><head>
                                    <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                    <style>html,body{margin:0;padding:0;background:transparent;}svg{width:100%;height:auto;display:block;}</style>
                                    </head><body>$svgContent</body></html>""".trimIndent()
                                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Text groups
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Восстановление", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)

                    if (ready.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Готовы", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (colors.isDark) Lime else LimeDark)
                            Text(ready.joinToString(", ") { muscleName(it.name) }, fontSize = 12.sp, color = colors.textSecondary, lineHeight = 16.sp)
                        }
                    }

                    if (resting.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Отдыхают", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFF7A3D))
                            Text(resting.joinToString(", ") { muscleName(it.name) }, fontSize = 12.sp, color = colors.textSecondary, lineHeight = 16.sp)
                        }
                    }

                    Text("Оценка по нагрузке", fontSize = 11.sp, color = colors.textHint)
                }
            }
        }
    }
}

private fun muscleName(en: String): String = when (en.lowercase()) {
    "pectorals", "pectoral" -> "Грудь"
    "biceps", "biceps brachii" -> "Бицепс"
    "triceps", "triceps brachii" -> "Трицепс"
    "quadriceps", "quads" -> "Квадрицепс"
    "hamstrings" -> "Бицепс бедра"
    "glutes", "gluteus maximus" -> "Ягодицы"
    "lats", "latissimus dorsi" -> "Широчайшие"
    "traps", "trapezius" -> "Трапеция"
    "deltoids", "delts", "front deltoids", "rear deltoids", "lateral deltoids" -> "Дельты"
    "abs", "abdominals" -> "Пресс"
    "calves", "gastrocnemius" -> "Икры"
    "forearms" -> "Предплечья"
    "rhomboids" -> "Ромбовидные"
    "serratus anterior" -> "Зубчатая"
    "spine", "erector spinae" -> "Разгибатели"
    "obliques" -> "Косые"
    "hip flexors" -> "Сгибатели бедра"
    "adductors" -> "Приводящие"
    "abductors" -> "Отводящие"
    else -> en.replaceFirstChar { it.uppercase() }
}

// ── Quick workout card ────────────────────────────────────────────────────────

@Composable
private fun QuickWorkoutCard(set: TrainingSetDto, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    val exerciseCount = set.setBlocks.sumOf { it.exerciseEntries.size }
    val subtitle = buildString {
        if (!set.bodyPartFocus.isNullOrBlank()) append(set.bodyPartFocus)
        if (exerciseCount > 0) {
            if (isNotEmpty()) append(", ")
            append("$exerciseCount упражнений")
        }
    }.ifBlank { "Смешанная" }

    Column(
        modifier = Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .background(colors.surfaceVariant)
        ) {
            if (!set.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = set.imageUrl,
                    contentDescription = set.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(modifier = Modifier.padding(Dimens.md), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = set.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

// ── Avatar circle ─────────────────────────────────────────────────────────────

@Composable
private fun AvatarCircle(username: String, avatarUrl: String?, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = username,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize().background(Lime),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF12160A)
                )
            }
        }
    }
}

// ── Stat card ─────────────────────────────────────────────────────────────────

@Composable
private fun StatCard(
    modifier: Modifier,
    label: String,
    value: String,
    unit: String,
    colors: AppColors,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.card)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(Dimens.base),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Lime)
        Spacer(Modifier.height(2.dp))
        Text(text = unit, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textHint)
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatTodayDate(date: LocalDate): String {
    val dayName = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale("ru")).replaceFirstChar { it.uppercase() }
    val monthName = date.month.getDisplayName(TextStyle.FULL, Locale("ru"))
    return "$dayName, ${date.dayOfMonth} $monthName"
}

private fun computeFreeWindow(
    events: List<WorkoutEvent>,
    today: LocalDate,
    todayWorkout: WorkoutEvent?
): FreeWindow? {
    todayWorkout ?: return null
    val workoutStart = todayWorkout.startTime.toLocalTime()
    val workoutEnd = workoutStart.plusMinutes(todayWorkout.durationMinutes.toLong())

    // Find Google Calendar events that might conflict
    val calEvents = events.filter {
        it.startTime.toLocalDate() == today && it.type == WorkoutEventType.GOOGLE_CALENDAR
    }

    // Look for a free slot that fits the workout (simple: return workout time if no conflict)
    val hasConflict = calEvents.any { cal ->
        val calStart = cal.startTime.toLocalTime()
        val calEnd = calStart.plusMinutes(cal.durationMinutes.toLong())
        workoutStart < calEnd && workoutEnd > calStart
    }
    if (hasConflict) return null
    return FreeWindow(workoutStart, workoutEnd)
}
