package com.purefit.app.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.R
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.ui.screens.catalog.MuscleSvgMap
import com.purefit.app.ui.theme.*
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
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
    onNavigateToRecovery: () -> Unit = {},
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
    val recoveryDtos by viewModel.recoveryDtos.collectAsState()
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
    var showMuscleMap by remember { mutableStateOf(false) }

    if (showMuscleMap) {
        com.purefit.app.ui.components.MuscleMapSheet(
            data = com.purefit.app.ui.components.MuscleMapData.Recovery(muscleStats, muscleSvg),
            onDismiss = { showMuscleMap = false }
        )
    }

    val today = LocalDate.now()
    val todayEvent = events.firstOrNull { it.startTime.toLocalDate() == today && it.type == WorkoutEventType.PLANNED }
    val freeWindow = remember(events, todayEvent) { computeFreeWindow(events, today, todayEvent) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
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
            enter = fadeIn(tween(400, 100)) + expandVertically(tween(400, 100))
        ) {
            val nextPlannedEvent = remember(events, today) {
                events.firstOrNull { it.startTime.toLocalDate().isAfter(today) && it.type == WorkoutEventType.PLANNED }
            }
            TodayWorkoutCard(
                event = todayEvent,
                exerciseImages = todayExerciseImages,
                showCreatePlan = showCreatePlan,
                nextEvent = if (todayEvent?.isCompleted == true) nextPlannedEvent else null,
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
                            text = "Or train now",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground
                        )
                        Text(
                            text = "All",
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
                FreeWindowCard(
                    window = freeWindow,
                    onReschedule = { trainingId, newTime ->
                        viewModel.rescheduleTraining(trainingId, LocalDateTime.of(today, newTime))
                    }
                )
            }
        }

        // ── Recovery card ────────────────────────────────────────────────────────
        Spacer(Modifier.height(Dimens.md))
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(400, 160))
        ) {
            MuscleRecoveryCard(
                stats = muscleStats,
                recoveryDtos = recoveryDtos,
                muscleSvg = muscleSvg,
                onExpandClick = onNavigateToRecovery
            )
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
    nextEvent: WorkoutEvent? = null,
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
                        text = "Build a plan\nfor your goal",
                        style = MaterialTheme.typography.displayLarge,
                        color = Color(0xFF12160A)
                    )
                    Text(
                        text = "4 quick questions. The plan considers your sport, days, and equipment.",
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
                        Text("Start", fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

    // ── Done state ───────────────────────────────────────────────────────────────
    if (event.isCompleted) {
        val colors = LocalAppColors.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(Radius.cardLg))
                .background(colors.card)
                .clickable(onClick = onDetails)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(32.dp)
                        .clip(CircleShape)
                        .background(Lime.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = Lime,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    stringResource(R.string.home_done_today),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Lime
                )
            }
            Text(
                event.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val metaDone = buildString {
                append("${event.durationMinutes} min")
                if (event.exerciseCount > 0) append(" · ${event.exerciseCount} exercises")
            }
            Text(metaDone, fontSize = 13.sp, color = colors.textSecondary)

            if (nextEvent != null) {
                val timeFmt2 = DateTimeFormatter.ofPattern("d MMM, H:mm", java.util.Locale("ru"))
                HorizontalDivider(color = colors.surfaceVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        nextEvent.trainingSetId?.let { onStart() }
                    },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Next · ${nextEvent.startTime.format(timeFmt2)}",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        nextEvent.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(2f)
                    )
                }
            } else {
                HorizontalDivider(color = colors.surfaceVariant)
                Text(
                    "No more workouts",
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            }
        }
        return
    }

    // Track URLs confirmed loaded via Coil (success only — errors are silently skipped)
    var readyImages by remember(exerciseImages) { mutableStateOf(emptyList<String>()) }
    var cycleIdx by remember { mutableIntStateOf(0) }

    LaunchedEffect(exerciseImages) { cycleIdx = 0 }

    // Cycling every 3 seconds — restarts whenever readyImages changes size
    LaunchedEffect(readyImages) {
        if (readyImages.size > 1) {
            while (true) {
                delay(3000)
                cycleIdx = (cycleIdx + 1) % readyImages.size
            }
        }
    }

    val textColor = Color(0xFF12160A)
    val subColor = Color(0xFF12160A).copy(alpha = 0.6f)
    val timeFmt = DateTimeFormatter.ofPattern("H:mm")
    val metaText = buildString {
        append("${event.durationMinutes} min")
        if (event.exerciseCount > 0) append(" · ${event.exerciseCount} exercises")
    }

    val themeMode by ThemeManager.mode.collectAsState()
    val isGradient = themeMode == ThemeMode.GRADIENT

    // Gradient card animation: shift 0→1 over 8 s, Reverse
    val cardTransition = rememberInfiniteTransition(label = "card_grad")
    val cardShift = cardTransition.animateFloat(
        initialValue = 0f,
        targetValue  = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Reverse),
        label = "card_shift"
    )

    val cardModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(Radius.cardLg))
        .let { m ->
            if (isGradient) m.gradientCardBackground(cardShift)
            else m.background(Lime)
        }

    Box(modifier = cardModifier) {
        // Invisible 1dp preloaders — warms Coil cache before images appear in carousel
        Box(modifier = Modifier.size(1.dp)) {
            exerciseImages.forEach { url ->
                key(url) {
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        modifier = Modifier.size(1.dp),
                        onSuccess = { if (url !in readyImages) readyImages = readyImages + url }
                    )
                }
            }
        }

        // Exercise image — top right, no background circle.
        // ColorMatrix makes white→transparent, keeps dark lines and red muscles.
        if (readyImages.isNotEmpty()) {
            val safeIdx = cycleIdx.coerceIn(0, readyImages.size - 1)
            val whiteToTransparentMatrix = ColorFilter.colorMatrix(
                androidx.compose.ui.graphics.ColorMatrix(
                    floatArrayOf(
                         1f,    -0.5f,  -0.5f,  0f, 0f,
                        -0.5f,   1f,    -0.5f,  0f, 0f,
                        -0.5f,  -0.5f,   1f,    0f, 0f,
                        -0.333f,-0.333f,-0.333f, 1f, 0f
                    )
                )
            )
            androidx.compose.animation.Crossfade(
                targetState = safeIdx,
                animationSpec = tween(300),
                label = "exercise_image",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(width = 204.dp, height = 196.dp)
            ) { idx ->
                AsyncImage(
                    model = readyImages.getOrNull(idx),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    colorFilter = whiteToTransparentMatrix,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Content — left column does not overlap the image area
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Today at ${event.startTime.format(timeFmt)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            // Auto-sizing title: starts at 50sp, steps down to 28sp, max 3 lines, no word-break
            WorkoutCardTitle(
                text = event.title,
                color = textColor
            )
            Text(
                text = metaText,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF12160A),
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_start_workout), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                Button(
                    onClick = onDetails,
                    modifier = Modifier.height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF12160A).copy(alpha = 0.12f),
                        contentColor = textColor
                    )
                ) {
                    Text(stringResource(R.string.home_view_composition), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
        }
    }
}

// ── Workout card title with auto font-size ────────────────────────────────────

/**
 * Title for the main workout card.
 * Uses Sofia Sans Extra Condensed, starts at 50sp and steps down to 28sp
 * until the text fits in 3 lines with no word-break (whole words only).
 */
@Composable
private fun WorkoutCardTitle(text: String, color: Color) {
    val fontSizeSteps = listOf(50.sp, 46.sp, 42.sp, 38.sp)
    var fontSize by remember(text) { mutableStateOf(fontSizeSteps.first()) }
    var readyToRender by remember(text) { mutableStateOf(false) }

    Text(
        text = text,
        fontFamily = SofiaSansFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = fontSize,
        lineHeight = (fontSize.value * 0.88f).sp,
        letterSpacing = (-0.01).sp,
        color = if (readyToRender) color else Color.Transparent,
        maxLines = 3,
        softWrap = true,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 150.dp),
        onTextLayout = { result ->
            if (result.hasVisualOverflow) {
                val idx = fontSizeSteps.indexOf(fontSize)
                if (idx < fontSizeSteps.lastIndex) {
                    fontSize = fontSizeSteps[idx + 1]
                } else {
                    readyToRender = true
                }
            } else {
                readyToRender = true
            }
        }
    )
}

// ── Free time window card ─────────────────────────────────────────────────────

private enum class FreeWindowType { SUGGEST, MISSED, CONFLICT }

private data class FreeWindow(
    val start: LocalTime,
    val end: LocalTime,
    val type: FreeWindowType = FreeWindowType.SUGGEST,
    val planTrainingId: String? = null,
    val conflictTitle: String? = null
)

@Composable
private fun FreeWindowCard(window: FreeWindow, onReschedule: (planTrainingId: String, newTime: LocalTime) -> Unit) {
    val colors = LocalAppColors.current
    val fmt = DateTimeFormatter.ofPattern("H:mm")

    val (emoji, title, subtitle, showButton) = when (window.type) {
        FreeWindowType.SUGGEST -> Quadruple(
            "",
            "Free at ${window.start.format(fmt)}",
            "Good time for a workout",
            false
        )
        FreeWindowType.MISSED -> Quadruple(
            "",
            "Workout not completed",
            "Reschedule to ${window.start.format(fmt)}?",
            window.planTrainingId != null
        )
        FreeWindowType.CONFLICT -> Quadruple(
            "",
            "Conflict with ${window.conflictTitle ?: "event"}",
            "Free at ${window.start.format(fmt)} - reschedule?",
            window.planTrainingId != null
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .padding(horizontal = Dimens.base, vertical = Dimens.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.md)
    ) {
        Text(emoji, fontSize = 20.sp)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
        }
        if (showButton && window.planTrainingId != null) {
            TextButton(
                onClick = { onReschedule(window.planTrainingId, window.start) },
                contentPadding = PaddingValues(horizontal = Dimens.md, vertical = 4.dp)
            ) {
                Text("Reschedule", style = MaterialTheme.typography.labelLarge, color = Lime)
            }
        } else {
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
        }
    }
}

/** Helper to destructure 4 values */
private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
private operator fun <A, B, C, D> Quadruple<A, B, C, D>.component1() = a
private operator fun <A, B, C, D> Quadruple<A, B, C, D>.component2() = b
private operator fun <A, B, C, D> Quadruple<A, B, C, D>.component3() = c
private operator fun <A, B, C, D> Quadruple<A, B, C, D>.component4() = d

// ── Muscle recovery card ──────────────────────────────────────────────────────

private fun hoursElapsed(lastUpdatedAt: String): Long = try {
    val updated = java.time.Instant.parse(lastUpdatedAt)
    java.time.Duration.between(updated, java.time.Instant.now()).toHours()
} catch (_: Exception) { 0L }

@android.annotation.SuppressLint("SetJavaScriptEnabled")
@Composable
private fun MuscleRecoveryCard(
    stats: List<WorkloadStatDto>,
    recoveryDtos: List<com.purefit.app.data.api.models.MuscleRecoveryDto> = emptyList(),
    muscleSvg: String?,
    onExpandClick: () -> Unit
) {
    val colors = LocalAppColors.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.card))
            .background(colors.surface)
            .clickable { onExpandClick() }
            .padding(Dimens.base)
    ) {
        if (stats.isEmpty() && recoveryDtos.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    Icon(Icons.Outlined.Person, null, tint = colors.textHint.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                    Icon(Icons.Outlined.Person, null, tint = colors.textHint.copy(alpha = 0.3f), modifier = Modifier.size(48.dp))
                }
                Text("After your first workout, the map will show which muscles are ready.", fontSize = 13.sp, color = colors.textSecondary, lineHeight = 18.sp)
            }
        } else {
            // Use new RecoveryDecay if recovery DTOs available, otherwise fall back to old calculator
            val useNewRecovery = recoveryDtos.isNotEmpty()

            data class GroupReadiness(val group: String, val readiness: Float, val hoursRemaining: Float)

            val groupReadiness: List<GroupReadiness> = if (useNewRecovery) {
                recoveryDtos
                    .groupBy { MuscleSvgMap.getGroup(it.muscleId) }
                    .filter { it.key != "Other" }
                    .map { (group, dtos) ->
                        val worstDto = dtos.minByOrNull { com.purefit.app.ui.components.RecoveryDecay.readinessNow(it) }!!
                        GroupReadiness(
                            group = group,
                            readiness = com.purefit.app.ui.components.RecoveryDecay.readinessNow(worstDto),
                            hoursRemaining = com.purefit.app.ui.components.RecoveryDecay.hoursRemaining(worstDto)
                        )
                    }
            } else {
                stats
                    .groupBy { MuscleSvgMap.getGroup(it.name) }
                    .filter { it.key != "Other" }
                    .map { (group, groupStats) ->
                        val worst = groupStats.minByOrNull { com.purefit.app.ui.components.RecoveryCalculator.readiness(it) }!!
                        val readiness = com.purefit.app.ui.components.RecoveryCalculator.readiness(worst)
                        val hoursLeft = com.purefit.app.ui.components.RecoveryCalculator.hoursUntilReady(worst) ?: 0L
                        GroupReadiness(group, readiness, hoursLeft.toFloat())
                    }
            }

            val readyThreshold = if (useNewRecovery) com.purefit.app.ui.components.RecoveryDecay.READY_THRESHOLD
                else com.purefit.app.ui.components.RecoveryCalculator.Config.READY_THRESHOLD

            val restingGroups = groupReadiness
                .filter { it.readiness < readyThreshold }
                .sortedBy { it.readiness }

            val readinessText = when {
                restingGroups.isEmpty() -> "All muscles recovered"
                else -> {
                    val worst = restingGroups.first()
                    val h = worst.hoursRemaining.toInt()
                    if (h > 0) "${worst.group} is resting, $h h left"
                    else "${worst.group} is resting"
                }
            }
            val restingDisplay = restingGroups.take(3).joinToString(", ") { it.group }

            // Build recovery-colored SVG HTML (lime = ready, orange = resting)
            val recoveryHtml = remember(muscleSvg, stats, recoveryDtos, colors.isDark) {
                if (muscleSvg == null) null
                else {
                    val baseSvg = if (colors.isDark)
                        muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"") else muscleSvg
                    val muscleColors = com.purefit.app.ui.components.buildRecoverySvgColors(stats)
                    val colorsJson = muscleColors.entries.joinToString(",", "{", "}") { (k, v) -> "\"$k\":\"$v\"" }
                    """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<style>*{-webkit-user-select:none;}html,body{margin:0;padding:0;background:transparent;}svg{width:100%;height:auto;display:block;}</style>
<script>var C=$colorsJson;document.addEventListener('DOMContentLoaded',function(){Object.entries(C).forEach(function(e){var el=document.getElementById(e[0]);if(el)el.setAttribute('fill',e[1]);});});</script>
</head><body>$baseSvg</body></html>"""
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.width(130.dp).height(150.dp)) {
                    if (recoveryHtml != null) {
                        AndroidView(
                            factory = { ctx ->
                                android.webkit.WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.loadWithOverviewMode = true
                                    settings.useWideViewPort = true
                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                    isHorizontalScrollBarEnabled = false
                                    isVerticalScrollBarEnabled = false
                                }
                            },
                            update = { wv ->
                                wv.loadDataWithBaseURL(null, recoveryHtml, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Recovery", style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
                    Text(
                        text = readinessText,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (restingGroups.isEmpty()) (if (colors.isDark) Lime else LimeDark)
                                else Color(0xFFFF7A3D)
                    )
                    if (restingDisplay.isNotEmpty()) {
                        Text(
                            text = "Resting: $restingDisplay",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary,
                            lineHeight = 16.sp
                        )
                    }
                    Text("Based on load from last 72\u00A0h", style = MaterialTheme.typography.labelSmall, color = colors.textHint)
                }
            }

            // Expand icon (bottom-right of card)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.cardButton),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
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
            append("$exerciseCount exercises")
        }
    }.ifBlank { "Mixed" }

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
    val now = LocalTime.now()
    val endOfDay = LocalTime.of(22, 0)
    val workoutDuration = (todayWorkout?.durationMinutes ?: 60).toLong()

    val calEvents = events
        .filter { it.startTime.toLocalDate() == today && it.type == WorkoutEventType.GOOGLE_CALENDAR }
        .sortedBy { it.startTime }

    // Case 1: workout scheduled in the future and not completed → no extra card
    if (todayWorkout != null && !todayWorkout.isCompleted) {
        val wStart = todayWorkout.startTime.toLocalTime()
        if (wStart > now) {
            // Check if it conflicts with a calendar event
            val conflict = calEvents.firstOrNull { cal ->
                val cStart = cal.startTime.toLocalTime()
                val cEnd = cStart.plusMinutes(cal.durationMinutes.toLong())
                wStart < cEnd && wStart.plusMinutes(workoutDuration) > cStart
            }
            return if (conflict != null) {
                // Find next free slot after the conflict
                val freeSlot = findFreeSlot(calEvents, now, workoutDuration, endOfDay)
                FreeWindow(
                    start = freeSlot ?: return null,
                    end = (freeSlot).plusMinutes(workoutDuration),
                    type = FreeWindowType.CONFLICT,
                    planTrainingId = todayWorkout.planTrainingId,
                    conflictTitle = conflict.title
                )
            } else null  // workout scheduled, no conflict → show nothing
        }
    }

    // Case 2: workout existed today but time passed and not completed → suggest reschedule
    if (todayWorkout != null && !todayWorkout.isCompleted) {
        val freeSlot = findFreeSlot(calEvents, now, workoutDuration, endOfDay) ?: return null
        return FreeWindow(
            start = freeSlot,
            end = freeSlot.plusMinutes(workoutDuration),
            type = FreeWindowType.MISSED,
            planTrainingId = todayWorkout.planTrainingId
        )
    }

    // Case 3: workout completed or no workout → suggest free slot only if calendar connected
    if (calEvents.isEmpty()) return null
    val freeSlot = findFreeSlot(calEvents, now, workoutDuration, endOfDay) ?: return null
    return FreeWindow(
        start = freeSlot,
        end = freeSlot.plusMinutes(workoutDuration),
        type = FreeWindowType.SUGGEST
    )
}

/** Finds first gap in calEvents (from searchFrom) where workoutDuration fits before endOfDay. */
private fun findFreeSlot(
    calEvents: List<WorkoutEvent>,
    searchFrom: LocalTime,
    workoutDuration: Long,
    endOfDay: LocalTime
): LocalTime? {
    var cursor = searchFrom.plusMinutes(5) // small buffer from now
    for (cal in calEvents) {
        val cStart = cal.startTime.toLocalTime()
        val cEnd = cStart.plusMinutes(cal.durationMinutes.toLong())
        if (cursor.plusMinutes(workoutDuration) <= cStart) return cursor  // gap before this event
        if (cEnd.isAfter(cursor)) cursor = cEnd
    }
    // After last event
    return if (cursor.plusMinutes(workoutDuration) <= endOfDay) cursor else null
}
