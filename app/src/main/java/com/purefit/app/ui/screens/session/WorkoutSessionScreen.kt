package com.purefit.app.ui.screens.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.MonoDisplayLarge
import com.purefit.app.ui.theme.MonoHeadlineMedium
import kotlinx.coroutines.delay

// ── Workout palette ───────────────────────────────────────────────────────────

private val WLime    = Color(0xFFCCF71A)
private val WRest    = Color(0xFF7DB8FF)

private val motivationalMessages = listOf(
    "Keep pushing!", "You're on fire!", "Beast mode activated!",
    "Don't stop now!", "Crushing it!", "Stay strong!", "One more set!", "You've got this!"
)

// ── Entry point ───────────────────────────────────────────────────────────────

@Composable
fun WorkoutSessionScreen(
    setId: String,
    planTrainingId: String? = null,
    onFinish: () -> Unit,
    onAbandon: () -> Unit
) {
    val context = LocalContext.current
    val vm: WorkoutSessionViewModel = viewModel(
        key = setId,
        factory = WorkoutSessionViewModel.Factory(setId, planTrainingId, context)
    )
    val phase by vm.phase.collectAsState()
    val exerciseNames by vm.exerciseNames.collectAsState()
    val exerciseImages by vm.exerciseImages.collectAsState()
    val haptic = LocalHapticFeedback.current

    val colors = LocalAppColors.current
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = phase is SessionPhase.Active || phase is SessionPhase.Countdown) {
        showExitDialog = true
    }

    val currentPhase = phase

    val animKey = when (currentPhase) {
        is SessionPhase.Loading      -> "loading"
        is SessionPhase.ResumePrompt -> "resume"
        is SessionPhase.Countdown    -> "countdown_${currentPhase.seconds}"
        is SessionPhase.Active       -> "active_${currentPhase.stepIndex}"
        is SessionPhase.Summary      -> "summary"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        AnimatedContent(
            targetState = animKey,
            transitionSpec = {
                when {
                    targetState.startsWith("countdown") ->
                        fadeIn(tween(400)) togetherWith fadeOut(tween(200))
                    targetState == "summary" ->
                        slideInVertically(tween(500)) { it } + fadeIn(tween(400)) togetherWith
                                slideOutVertically(tween(300)) { -it } + fadeOut(tween(200))
                    else ->
                        slideInHorizontally(tween(350, easing = EaseOutCubic)) { it / 3 } + fadeIn(tween(300)) togetherWith
                                slideOutHorizontally(tween(250)) { -it / 3 } + fadeOut(tween(200))
                }
            },
            label = "phase"
        ) { key ->
            val p = phase
            when {
                key == "loading" -> LoadingPhase()

                key == "resume" -> {
                    if (p is SessionPhase.ResumePrompt) ResumePromptPhase(
                        lastStepIndex = p.lastStepIndex,
                        totalSteps = vm.getAllSteps().size,
                        onResume = { vm.resumeFromStep(p.lastStepIndex) },
                        onStartFresh = { vm.startFresh() }
                    )
                }

                key.startsWith("countdown") -> {
                    if (p is SessionPhase.Countdown) CountdownPhase(seconds = p.seconds)
                }

                key.startsWith("active") -> {
                    if (p is SessionPhase.Active) ActivePhase(
                        phase = p,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        onDone = { weightKg, reps ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.nextStep(weightKg = weightKg, reps = reps)
                        },
                        onSkipRest = { vm.skipRest() },
                        onPause = { vm.pause() },
                        onResume = { vm.resume() },
                        onStartNow = { vm.startIntervalNow() },
                        onPauseInterval = { vm.pauseInterval() },
                        onResumeInterval = { vm.resumeInterval() },
                        onAdjustRest = { delta -> vm.adjustRest(delta) },
                        onExitRequest = { showExitDialog = true },
                        onCompleteEarly = { vm.completeEarly() },
                        onToggleOverview = { vm.toggleOverview() },
                        allSteps = vm.getAllSteps()
                    )
                }

                key == "summary" -> {
                    if (p is SessionPhase.Summary) SummaryPhase(
                        phase = p,
                        setName = vm.getTrainingSet()?.name ?: "",
                        onFinish = onFinish
                    )
                }
            }
        }

        if (showExitDialog) {
            ExitDialog(
                onSaveAndExit = {
                    showExitDialog = false
                    vm.saveAndExit(onAbandon)
                },
                onAbandon = {
                    showExitDialog = false
                    vm.abandon()
                    onAbandon()
                },
                onDismiss = { showExitDialog = false }
            )
        }
    }
}

// ── Loading ───────────────────────────────────────────────────────────────────

@Composable
private fun LoadingPhase() {
    val colors = LocalAppColors.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(color = WLime, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
            Text(stringResource(R.string.session_preparing), color = colors.textSecondary, fontSize = 14.sp)
        }
    }
}

// ── Countdown ─────────────────────────────────────────────────────────────────

@Composable
private fun CountdownPhase(seconds: Int) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val ring1 by infiniteTransition.animateFloat(
        initialValue = 0.6f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(900, easing = EaseOutCubic), RepeatMode.Restart),
        label = "ring1"
    )
    val ring2 by infiniteTransition.animateFloat(
        initialValue = 0.5f, targetValue = 1.3f,
        animationSpec = infiniteRepeatable(tween(900, 200, easing = EaseOutCubic), RepeatMode.Restart),
        label = "ring2"
    )

    val colors = LocalAppColors.current
    val label = if (seconds == 0) "GO!" else seconds.toString()
    val labelColor = if (seconds == 0) WLime else colors.onBackground

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(240.dp)
                .scale(ring2)
                .clip(CircleShape)
                .background(WLime.copy(alpha = 0.04f))
        )
        Box(
            modifier = Modifier
                .size(200.dp)
                .scale(ring1)
                .clip(CircleShape)
                .background(WLime.copy(alpha = 0.08f))
        )
        Box(
            modifier = Modifier
                .size(140.dp)
                .clip(CircleShape)
                .background(colors.card),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    (scaleIn(tween(300)) + fadeIn(tween(200))) togetherWith
                            (scaleOut(tween(200)) + fadeOut(tween(150)))
                },
                label = "countNum"
            ) {
                Text(
                    text = it,
                    fontSize = if (seconds == 0) 44.sp else 64.sp,
                    fontWeight = FontWeight.Black,
                    color = labelColor
                )
            }
        }
        Text(
            stringResource(R.string.session_get_ready),
            color = colors.textSecondary,
            fontSize = 14.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )
    }
}

// ── Active workout ────────────────────────────────────────────────────────────

@Composable
private fun ActivePhase(
    phase: SessionPhase.Active,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onDone: (weightKg: Float?, reps: Int?) -> Unit,
    onSkipRest: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStartNow: () -> Unit,
    onPauseInterval: () -> Unit,
    onResumeInterval: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onExitRequest: () -> Unit,
    onCompleteEarly: () -> Unit,
    onToggleOverview: () -> Unit,
    allSteps: List<WorkoutStep>
) {
    val colors = LocalAppColors.current
    var showPauseDialog by remember { mutableStateOf(false) }

    // Determine background color
    val bgColor = when {
        phase.step is WorkoutStep.Rest -> WRest
        phase.intervalSubPhase is IntervalSubPhase.Work &&
                !(phase.intervalSubPhase as IntervalSubPhase.Work).isPaused -> WLime
        phase.intervalSubPhase is IntervalSubPhase.WorkDone -> WLime
        else -> colors.background
    }

    // On-color adapts to bg
    val onColor = if (bgColor == WLime) Color.Black else colors.onBackground
    val onColorSub = if (bgColor == WLime) Color.Black.copy(alpha = 0.6f) else colors.textSecondary
    val onSurface = if (bgColor == WLime) Color.Black.copy(alpha = 0.15f) else colors.surfaceVariant

    // Center text for top bar
    val centerText = when {
        phase.step is WorkoutStep.Rest -> {
            // determine context from the PREVIOUS exercise step
            val prevExStep = allSteps
                .take(phase.stepIndex)
                .filterIsInstance<WorkoutStep.Exercise>()
                .lastOrNull()
            val isCircuit = (prevExStep?.block?.exerciseEntries?.size ?: 1) > 1
            if (isCircuit && prevExStep != null) {
                stringResource(R.string.player_round_done, prevExStep.setNumber, prevExStep.totalSets)
            } else if (prevExStep != null) {
                stringResource(R.string.player_set_recorded, prevExStep.setNumber, prevExStep.totalSets)
            } else {
                stringResource(R.string.player_rest_label)
            }
        }
        phase.intervalSubPhase is IntervalSubPhase.Prep ||
                phase.intervalSubPhase is IntervalSubPhase.Work ||
                phase.intervalSubPhase is IntervalSubPhase.WorkDone -> {
            val exStep = phase.step as? WorkoutStep.Exercise
            val blockName = exStep?.block?.name?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.session_block_label)
            "$blockName, ${stringResource(R.string.player_round_label)} ${exStep?.setNumber ?: 1} ${stringResource(R.string.player_next_label)} ${exStep?.totalSets ?: 1}"
        }
        else -> formatTime(phase.elapsedSeconds)
    }

    // Right button icon
    val rightIcon: ImageVector = when {
        phase.intervalSubPhase != null -> Icons.Default.VolumeUp
        else -> Icons.Default.Pause
    }

    val rightAction: () -> Unit = when {
        phase.intervalSubPhase != null -> { {} }
        else -> { { showPauseDialog = true } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            PlayerTopBar(
                centerText = centerText,
                onOverview = onToggleOverview,
                onRightAction = rightAction,
                rightIcon = rightIcon,
                onColor = onColor,
                surfaceColor = onSurface
            )

            PlayerProgressBar(
                totalExerciseCount = phase.totalExerciseCount,
                completedExerciseCount = phase.completedExerciseCount,
                onColor = onColor,
                onSurface = onSurface
            )

            // Content area
            val sub = phase.intervalSubPhase
            when {
                phase.step is WorkoutStep.Rest -> {
                    RestContent(
                        step = phase.step as WorkoutStep.Rest,
                        secondsLeft = phase.restSecondsLeft,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        allSteps = allSteps,
                        currentStepIndex = phase.stepIndex,
                        onSkip = onSkipRest,
                        onAdjustRest = onAdjustRest,
                        onColor = onColor,
                        onColorSub = onColorSub,
                        onSurface = onSurface
                    )
                }
                sub is IntervalSubPhase.Prep -> {
                    PrepContent(
                        step = phase.step as WorkoutStep.Exercise,
                        sub = sub,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        onStartNow = onStartNow
                    )
                }
                sub is IntervalSubPhase.Work && !sub.isPaused -> {
                    WorkContent(
                        step = phase.step as WorkoutStep.Exercise,
                        sub = sub,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        allSteps = allSteps,
                        currentStepIndex = phase.stepIndex,
                        onCompleteEarly = onCompleteEarly,
                        onPauseInterval = onPauseInterval
                    )
                }
                sub is IntervalSubPhase.WorkDone -> {
                    WorkDoneContent(
                        step = phase.step as WorkoutStep.Exercise,
                        sub = sub,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        onDone = onDone
                    )
                }
                sub is IntervalSubPhase.Work && sub.isPaused -> {
                    WorkPausedContent(
                        step = phase.step as WorkoutStep.Exercise,
                        sub = sub,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        onCompleteEarly = onCompleteEarly,
                        onResumeInterval = onResumeInterval
                    )
                }
                phase.step is WorkoutStep.Exercise -> {
                    RepsContent(
                        step = phase.step as WorkoutStep.Exercise,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        allSteps = allSteps,
                        currentStepIndex = phase.stepIndex,
                        onDone = onDone
                    )
                }
            }
        }

        // Overview bottom sheet
        AnimatedVisibility(
            visible = phase.showOverview,
            enter = slideInVertically(tween(350, easing = EaseOutCubic)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(10f)
        ) {
            OverviewSheet(
                allSteps = allSteps,
                currentStepIndex = phase.stepIndex,
                exerciseNames = exerciseNames,
                onDismiss = onToggleOverview
            )
        }

        // Pause dialog for Exercise/Prep states
        if (showPauseDialog) {
            PauseDialog(
                onContinue = { showPauseDialog = false },
                onFinishWorkout = {
                    showPauseDialog = false
                    onExitRequest()
                }
            )
        }
    }
}

// ── Player top bar ────────────────────────────────────────────────────────────

@Composable
private fun PlayerTopBar(
    centerText: String,
    onOverview: () -> Unit,
    onRightAction: () -> Unit,
    rightIcon: ImageVector,
    onColor: Color,
    surfaceColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: overview button
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(surfaceColor)
                .clickable(onClick = onOverview),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.List, contentDescription = null, tint = onColor, modifier = Modifier.size(20.dp))
        }

        // Center: timer or context text
        Text(
            text = centerText,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = onColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
        )

        // Right: pause or volume button
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(surfaceColor)
                .clickable(onClick = onRightAction),
            contentAlignment = Alignment.Center
        ) {
            Icon(rightIcon, contentDescription = null, tint = onColor, modifier = Modifier.size(20.dp))
        }
    }
}

// ── Progress bar ──────────────────────────────────────────────────────────────

@Composable
private fun PlayerProgressBar(
    totalExerciseCount: Int,
    completedExerciseCount: Int,
    onColor: Color,
    onSurface: Color
) {
    if (totalExerciseCount <= 0) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(totalExerciseCount) { i ->
            val color = when {
                i < completedExerciseCount -> WLime
                i == completedExerciseCount -> onColor
                else -> onSurface
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

// ── STATE 1: REPS ─────────────────────────────────────────────────────────────

@Composable
private fun RepsContent(
    step: WorkoutStep.Exercise,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    allSteps: List<WorkoutStep>,
    currentStepIndex: Int,
    onDone: (weightKg: Float?, reps: Int?) -> Unit
) {
    val colors = LocalAppColors.current
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]
    val isCircuit = step.block.exerciseEntries.size > 1

    // Local mutable state for weight/reps steppers
    var weightVal by remember(step.stepIndex()) { mutableFloatStateOf(entry.weightKg ?: 0f) }
    var repsVal by remember(step.stepIndex()) { mutableIntStateOf(entry.reps ?: 10) }

    // Next exercise hint
    val nextExStep = allSteps
        .drop(currentStepIndex + 1)
        .filterIsInstance<WorkoutStep.Exercise>()
        .firstOrNull()
    val nextHint = nextExStep?.let { next ->
        val nextName = exerciseNames[next.entry.exerciseId] ?: "Exercise"
        val params = buildNextParams(next)
        "${stringResource(R.string.player_next_label)}: $nextName$params"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // GIF card (~40% screen height)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.4f)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.card)
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl).crossfade(true).build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FitnessCenter, null, tint = colors.textSecondary, modifier = Modifier.size(64.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Name + set counter row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = name,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            if (isCircuit) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.player_round_label),
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${step.setNumber} / ${step.totalSets}",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                }
            } else {
                Text(
                    text = "${step.setNumber} / ${step.totalSets}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Steppers
        val hasWeight = entry.weightKg != null
        if (hasWeight) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlayerStepper(
                    label = stringResource(R.string.player_weight_kg),
                    value = if (weightVal % 1f == 0f) weightVal.toInt().toString() else weightVal.toString(),
                    onDecrement = { weightVal = (weightVal - 2.5f).coerceAtLeast(0f) },
                    onIncrement = { weightVal += 2.5f },
                    modifier = Modifier.weight(1f)
                )
                PlayerStepper(
                    label = stringResource(R.string.player_reps_label),
                    value = repsVal.toString(),
                    onDecrement = { if (repsVal > 1) repsVal-- },
                    onIncrement = { repsVal++ },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            PlayerStepper(
                label = stringResource(R.string.player_reps_label),
                value = repsVal.toString(),
                onDecrement = { if (repsVal > 1) repsVal-- },
                onIncrement = { repsVal++ },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(12.dp))

        // Next hint
        if (nextHint != null) {
            Text(
                text = nextHint,
                fontSize = 13.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.weight(1f))

        // Done button
        Button(
            onClick = { onDone(weightVal.takeIf { it > 0f }, repsVal.takeIf { it > 0 }) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
        ) {
            Icon(Icons.Default.Check, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.player_set_done),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun PlayerStepper(
    label: String,
    value: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 12.sp, color = colors.textSecondary, textAlign = TextAlign.Center)
        Text(
            value,
            fontSize = 48.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceVariant)
                    .clickable(onClick = onDecrement),
                contentAlignment = Alignment.Center
            ) {
                Text("−", color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceVariant)
                    .clickable(onClick = onIncrement),
                contentAlignment = Alignment.Center
            ) {
                Text("+", color = colors.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── STATE 2: PREP ─────────────────────────────────────────────────────────────

@Composable
private fun PrepContent(
    step: WorkoutStep.Exercise,
    sub: IntervalSubPhase.Prep,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onStartNow: () -> Unit
) {
    val colors = LocalAppColors.current
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]
    val progress = if (sub.totalSeconds > 0) 1f - sub.secondsLeft.toFloat() / sub.totalSeconds else 1f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // GIF card (~35% height)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.35f)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.card)
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl).crossfade(true).build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FitnessCenter, null, tint = colors.textSecondary, modifier = Modifier.size(64.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Text(
            name,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.player_rest_and_prep),
            fontSize = 14.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))

        // Countdown number
        Text(
            text = sub.secondsLeft.toString(),
            fontSize = 80.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        // Progress bar
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = Color(0xFF4C9BF0),
            trackColor = colors.surfaceVariant
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.player_then_work, sub.workSeconds),
            fontSize = 13.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f))

        // Start now button
        Button(
            onClick = onStartNow,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
        ) {
            Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.player_start_now),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ── STATE 3: WORK ─────────────────────────────────────────────────────────────

@Composable
private fun WorkContent(
    step: WorkoutStep.Exercise,
    sub: IntervalSubPhase.Work,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    allSteps: List<WorkoutStep>,
    currentStepIndex: Int,
    onCompleteEarly: () -> Unit,
    onPauseInterval: () -> Unit
) {
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]
    val progress = if (sub.totalSeconds > 0) 1f - sub.secondsLeft.toFloat() / sub.totalSeconds else 1f

    // Next hint
    val nextRestStep = allSteps.getOrNull(currentStepIndex + 1)
    val nextHint = when {
        nextRestStep is WorkoutStep.Rest ->
            "${stringResource(R.string.player_next_label)}: ${stringResource(R.string.player_rest_label)} ${nextRestStep.totalSeconds}с"
        nextRestStep is WorkoutStep.Exercise ->
            "${stringResource(R.string.player_next_label)}: ${exerciseNames[nextRestStep.entry.exerciseId] ?: "Exercise"}"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // GIF card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.35f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.15f))
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl).crossfade(true).build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FitnessCenter, null, tint = Color.Black.copy(0.4f), modifier = Modifier.size(64.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            name,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.player_work_label),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = sub.secondsLeft.toString(),
            fontSize = 80.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = Color.Black,
            trackColor = Color.Black.copy(alpha = 0.2f)
        )

        Spacer(Modifier.height(8.dp))

        if (nextHint != null) {
            Text(
                text = nextHint,
                fontSize = 13.sp,
                color = Color.Black.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.weight(1f))

        // Two bottom buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCompleteEarly,
                modifier = Modifier
                    .weight(0.4f)
                    .height(56.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.2f),
                    contentColor = Color.Black
                )
            ) {
                Text(stringResource(R.string.player_finish_early), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onPauseInterval,
                modifier = Modifier
                    .weight(0.6f)
                    .height(56.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Black.copy(alpha = 0.2f),
                    contentColor = Color.Black
                )
            ) {
                Icon(Icons.Default.Pause, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.session_pause_title), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ── STATE 4: WORK DONE ────────────────────────────────────────────────────────

@Composable
private fun WorkDoneContent(
    step: WorkoutStep.Exercise,
    sub: IntervalSubPhase.WorkDone,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onDone: (weightKg: Float?, reps: Int?) -> Unit
) {
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.35f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White.copy(alpha = 0.15f))
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl).crossfade(true).build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FitnessCenter, null, tint = Color.Black.copy(0.4f), modifier = Modifier.size(64.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            name,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.player_done_label),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = sub.elapsedSeconds.toString(),
            fontSize = 80.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.player_recorded, sub.elapsedSeconds, sub.totalSeconds),
            fontSize = 13.sp,
            color = Color.Black.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f))

        Button(
            onClick = { onDone(null, null) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Black.copy(alpha = 0.2f),
                contentColor = Color.Black
            )
        ) {
            Text(
                "${stringResource(R.string.player_to_rest)} >",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ── STATE 5: WORK PAUSED ──────────────────────────────────────────────────────

@Composable
private fun WorkPausedContent(
    step: WorkoutStep.Exercise,
    sub: IntervalSubPhase.Work,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onCompleteEarly: () -> Unit,
    onResumeInterval: () -> Unit
) {
    val colors = LocalAppColors.current
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.35f)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.card)
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl).crossfade(true).build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FitnessCenter, null, tint = colors.textSecondary, modifier = Modifier.size(64.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            name,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.player_pause_label),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = sub.secondsLeft.toString(),
            fontSize = 80.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onCompleteEarly,
                modifier = Modifier
                    .weight(0.4f)
                    .height(56.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant, contentColor = colors.onBackground)
            ) {
                Text(stringResource(R.string.player_finish_early), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onResumeInterval,
                modifier = Modifier
                    .weight(0.6f)
                    .height(56.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
            ) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.player_continue_btn), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ── STATE 6/7: REST ───────────────────────────────────────────────────────────

@Composable
private fun RestContent(
    step: WorkoutStep.Rest,
    secondsLeft: Int,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    allSteps: List<WorkoutStep>,
    currentStepIndex: Int,
    onSkip: () -> Unit,
    onAdjustRest: (Int) -> Unit,
    onColor: Color,
    onColorSub: Color,
    onSurface: Color
) {
    val colors = LocalAppColors.current
    // Next step info
    val nextExStep = allSteps
        .drop(currentStepIndex + 1)
        .filterIsInstance<WorkoutStep.Exercise>()
        .firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        // "Отдых" label
        Text(
            stringResource(R.string.player_rest_label),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = onColor,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(8.dp))

        // Large timer
        Text(
            text = formatTime(secondsLeft),
            style = MonoDisplayLarge,
            color = onColor,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))

        // Adjust buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(onSurface)
                    .clickable { onAdjustRest(-15) }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("−15 с", color = onColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(onSurface)
                    .clickable { onAdjustRest(15) }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("+15 с", color = onColor, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(24.dp))

        // Preview card for next exercise
        if (nextExStep != null) {
            val nextName = exerciseNames[nextExStep.entry.exerciseId] ?: "Exercise"
            val params = buildNextParams(nextExStep)
            val setLabel = if (nextExStep.block.exerciseEntries.size > 1) {
                "${stringResource(R.string.player_round_label)} ${nextExStep.setNumber}"
            } else {
                "${stringResource(R.string.player_next_label)}, ${stringResource(R.string.session_set_of)} ${nextExStep.setNumber}"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceVariant)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card),
                    contentAlignment = Alignment.Center
                ) {
                    val imgUrl = exerciseImages[nextExStep.entry.exerciseId]
                    if (!imgUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(imgUrl).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(Icons.Default.FitnessCenter, null, tint = colors.textSecondary, modifier = Modifier.size(32.dp))
                    }
                }
                Column {
                    Text(setLabel, fontSize = 11.sp, color = colors.textSecondary)
                    Text(nextName, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (params.isNotBlank()) {
                        Text(params.trim(), fontSize = 12.sp, color = colors.textSecondary, maxLines = 1)
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Skip button
        Button(
            onClick = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant, contentColor = colors.onBackground)
        ) {
            Text(
                "${stringResource(R.string.player_skip_rest)} >",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ── Pause dialog ──────────────────────────────────────────────────────────────

@Composable
private fun PauseDialog(
    onContinue: () -> Unit,
    onFinishWorkout: () -> Unit
) {
    val colors = LocalAppColors.current
    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = colors.card,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                stringResource(R.string.session_pause_title),
                color = colors.onBackground,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
                ) {
                    Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.player_continue_btn), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onFinishWorkout,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant, contentColor = colors.textSecondary)
                ) {
                    Text(stringResource(R.string.player_finish_workout), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}

// ── Overview sheet ────────────────────────────────────────────────────────────

@Composable
private fun OverviewSheet(
    allSteps: List<WorkoutStep>,
    currentStepIndex: Int,
    exerciseNames: Map<String, String>,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    val exerciseSteps = allSteps.filterIsInstance<WorkoutStep.Exercise>()
    val blocks = exerciseSteps.map { it.block }.distinctBy { it.id }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.75f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(colors.card)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.surfaceVariant)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.session_overview_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                blocks.forEachIndexed { blockIdx, block ->
                    val blockSteps = exerciseSteps.filter { it.block.id == block.id }
                    val firstStepIdx = allSteps.indexOfFirst {
                        it is WorkoutStep.Exercise && it.block.id == block.id
                    }
                    val lastStepIdx = allSteps.indexOfLast {
                        it is WorkoutStep.Exercise && it.block.id == block.id
                    }
                    val isBlockDone = lastStepIdx < currentStepIndex
                    val isBlockActive = firstStepIdx <= currentStepIndex && currentStepIndex <= lastStepIdx

                    item(key = "block_$blockIdx") {
                        OverviewBlockRow(
                            block = block,
                            blockIndex = blockIdx,
                            isDone = isBlockDone,
                            isActive = isBlockActive,
                            currentStepIndex = currentStepIndex,
                            steps = blockSteps,
                            allStepsRef = allSteps,
                            exerciseNames = exerciseNames
                        )
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun OverviewBlockRow(
    block: SetBlockDto,
    blockIndex: Int,
    isDone: Boolean,
    isActive: Boolean,
    currentStepIndex: Int,
    steps: List<WorkoutStep.Exercise>,
    allStepsRef: List<WorkoutStep>,
    exerciseNames: Map<String, String>
) {
    val colors = LocalAppColors.current
    val headerColor = when {
        isDone   -> WLime.copy(alpha = 0.7f)
        isActive -> WLime
        else     -> colors.textSecondary
    }
    val uniqueEntries = steps.map { it.entry }.distinctBy { it.exerciseId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(headerColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(Icons.Default.Check, null, tint = headerColor, modifier = Modifier.size(14.dp))
                    } else {
                        Text("${blockIndex + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = headerColor)
                    }
                }
                Text(
                    block.name?.takeIf { it.isNotBlank() }
                        ?: "${stringResource(R.string.session_block_label)} ${blockIndex + 1}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDone) colors.textSecondary else colors.onBackground
                )
            }
            Text("${block.setsCount}×", fontSize = 12.sp, color = colors.textSecondary)
        }

        HorizontalDivider(color = colors.card, thickness = 1.dp)

        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            uniqueEntries.forEach { entry ->
                val entryStepIdx = allStepsRef.indexOfFirst {
                    it is WorkoutStep.Exercise && it.entry.id == entry.id
                }
                val isEntryDone = entryStepIdx < currentStepIndex && entryStepIdx >= 0
                val isEntryCurrent = entryStepIdx == currentStepIndex

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isEntryCurrent -> WLime
                                    isEntryDone    -> WLime.copy(alpha = 0.35f)
                                    else           -> colors.textSecondary.copy(alpha = 0.3f)
                                }
                            )
                    )
                    Text(
                        exerciseNames[entry.exerciseId] ?: "Exercise",
                        fontSize = 12.sp,
                        color = when {
                            isEntryCurrent -> colors.onBackground
                            isEntryDone    -> colors.textSecondary.copy(alpha = 0.5f)
                            else           -> colors.textSecondary
                        },
                        fontWeight = if (isEntryCurrent) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ── Summary / Finish ──────────────────────────────────────────────────────────

private enum class WorkoutFeedback { Easy, JustRight, Hard }

@Composable
private fun SummaryPhase(
    phase: SessionPhase.Summary,
    setName: String,
    onFinish: () -> Unit
) {
    val colors = LocalAppColors.current
    var visible by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<WorkoutFeedback?>(null) }
    LaunchedEffect(Unit) { delay(80); visible = true }

    // Best record per exercise (pick the one with highest estimated 1RM or weight)
    val bestPerExercise = remember(phase) {
        phase.exerciseResults
            .groupBy { it.exerciseId }
            .mapValues { (_, results) ->
                results.maxByOrNull { r ->
                    val e1rm = r.weightKg?.let { w -> r.reps?.let { rp -> w * (1f + rp / 30f) } }
                    e1rm ?: r.weightKg ?: 0f
                }!!
            }
    }

    val newRecordIds = remember(phase) {
        phase.recordSummaries.filter { it.isNewRecord }.map { it.exerciseId }.toSet()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .navigationBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // ── Hero header ──
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(500)) + slideInVertically(tween(450)) { -60 }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(WLime)
                            .padding(top = 56.dp, bottom = 28.dp, start = 24.dp, end = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Тренировка\nзавершена!",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            color = colors.background,
                            textAlign = TextAlign.Center,
                            lineHeight = 40.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = setName,
                            fontSize = 14.sp,
                            color = colors.background.copy(alpha = 0.6f),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // ── Total weight ──
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(550, 100)) + slideInVertically(tween(500, 100)) { 40 }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatTotalWeight(phase.totalWeightKg),
                            style = MonoDisplayLarge,
                            color = colors.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "кг поднято",
                            fontSize = 15.sp,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // ── Stats row ──
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(600, 150)) + slideInVertically(tween(550, 150)) { 40 }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.card)
                            .padding(vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        FinishStat(formatSummaryDuration(phase.durationSeconds), "время")
                        Box(Modifier.width(1.dp).height(36.dp).background(colors.surfaceVariant))
                        FinishStat("${phase.blocksCompleted}", "блоков")
                        Box(Modifier.width(1.dp).height(36.dp).background(colors.surfaceVariant))
                        FinishStat("${phase.setsCompleted}", "кругов")
                    }
                }
            }

            // ── Exercise records ──
            if (bestPerExercise.isNotEmpty()) {
                item {
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(650, 200)) + slideInVertically(tween(600, 200)) { 40 }
                    ) {
                        Text(
                            text = "Лучшие подходы",
                            fontSize = 13.sp,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 24.dp, top = 20.dp, bottom = 8.dp)
                        )
                    }
                }

                bestPerExercise.entries.forEachIndexed { idx, (exerciseId, result) ->
                    item(key = exerciseId) {
                        val delay = 220 + idx * 60
                        AnimatedVisibility(
                            visible = visible,
                            enter = fadeIn(tween(600, delay)) + slideInVertically(tween(550, delay)) { 40 }
                        ) {
                            val isNewRecord = exerciseId in newRecordIds
                            val estimated1rm = result.weightKg?.let { w ->
                                result.reps?.let { r -> w * (1f + r / 30f) }
                            }
                            ExerciseRecordCard(
                                name = result.exerciseName,
                                weightKg = result.weightKg,
                                reps = result.reps,
                                durationSeconds = result.durationSeconds,
                                estimated1rm = estimated1rm,
                                isNewRecord = isNewRecord,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // ── "Как прошло?" ──
            item {
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(700, 350)) + slideInVertically(tween(650, 350)) { 40 }
                ) {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.card)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Как прошло?",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FeedbackButton(
                                label = "Легко",
                                emoji = "😊",
                                selected = feedback == WorkoutFeedback.Easy,
                                onClick = { feedback = WorkoutFeedback.Easy },
                                modifier = Modifier.weight(1f)
                            )
                            FeedbackButton(
                                label = "В самый раз",
                                emoji = "🎯",
                                selected = feedback == WorkoutFeedback.JustRight,
                                onClick = { feedback = WorkoutFeedback.JustRight },
                                modifier = Modifier.weight(1f)
                            )
                            FeedbackButton(
                                label = "Тяжело",
                                emoji = "💀",
                                selected = feedback == WorkoutFeedback.Hard,
                                onClick = { feedback = WorkoutFeedback.Hard },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // ── Bottom button ──
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(700, 400)) + slideInVertically(tween(650, 400)) { 60 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.Transparent, colors.background.copy(alpha = 0.95f), colors.background)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Button(
                    onClick = onFinish,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
                ) {
                    Text("Сохранить", fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun FinishStat(value: String, label: String) {
    val colors = LocalAppColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(value, style = MonoHeadlineMedium, color = colors.onBackground)
        Text(label, fontSize = 12.sp, color = colors.textSecondary)
    }
}

@Composable
private fun ExerciseRecordCard(
    name: String,
    weightKg: Float?,
    reps: Int?,
    durationSeconds: Int?,
    estimated1rm: Float?,
    isNewRecord: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isNewRecord) WLime.copy(alpha = 0.12f) else colors.card)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isNewRecord) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(WLime)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("РЕКОРД", fontSize = 9.sp, fontWeight = FontWeight.Black, color = colors.background)
                    }
                }
            }
            val subtitle = buildList<String> {
                if (weightKg != null && reps != null) add("${weightKg.toInt()} кг × $reps повт")
                else if (weightKg != null) add("${weightKg.toInt()} кг")
                else if (reps != null) add("$reps повт")
                else if (durationSeconds != null) add(formatTime(durationSeconds))
            }.joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 13.sp, color = colors.textSecondary)
            }
        }
        if (estimated1rm != null) {
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "1RM ~${estimated1rm.toInt()}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isNewRecord) WLime else colors.textSecondary
                )
                Text("кг (Epley)", fontSize = 10.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun FeedbackButton(
    label: String,
    emoji: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) WLime.copy(alpha = 0.15f) else colors.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(emoji, fontSize = 20.sp)
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) WLime else colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun formatTotalWeight(kg: Float): String {
    val rounded = kg.toInt()
    return if (rounded >= 1000) {
        val thousands = rounded / 1000
        val remainder = rounded % 1000
        "$thousands ${remainder.toString().padStart(3, '0')}"
    } else {
        "$rounded"
    }
}

// ── Resume prompt ─────────────────────────────────────────────────────────────

@Composable
private fun ResumePromptPhase(
    lastStepIndex: Int,
    totalSteps: Int,
    onResume: () -> Unit,
    onStartFresh: () -> Unit
) {
    val colors = LocalAppColors.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.card)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text("⚡", fontSize = 28.sp)
            }
            Text(
                stringResource(R.string.session_resume_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = colors.onBackground,
                textAlign = TextAlign.Center
            )
            Text(
                "${stringResource(R.string.session_resume_message)} $lastStepIndex / $totalSteps",
                fontSize = 13.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
            ) {
                Text(stringResource(R.string.session_resume_continue), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onStartFresh) {
                Text(stringResource(R.string.session_resume_fresh), color = colors.textSecondary, fontSize = 13.sp)
            }
        }
    }
}

// ── Exit dialog ───────────────────────────────────────────────────────────────

@Composable
private fun ExitDialog(
    onSaveAndExit: () -> Unit,
    onAbandon: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                stringResource(R.string.session_exit_title),
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.session_exit_message), color = colors.textSecondary, fontSize = 13.sp)
                Button(
                    onClick = onSaveAndExit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = colors.background)
                ) {
                    Text(stringResource(R.string.session_exit_save), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Text(
                    stringResource(R.string.session_exit_save_hint),
                    color = colors.textSecondary.copy(alpha = 0.6f),
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary)
                ) {
                    Text(stringResource(R.string.session_exit_back))
                }
                TextButton(
                    onClick = onAbandon,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF4D4D))
                ) {
                    Text(stringResource(R.string.session_exit_abandon), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    )
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatTime(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}:${s.toString().padStart(2, '0')}" else "0:${s.toString().padStart(2, '0')}"
}

private fun formatSummaryDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${s}s" else "${s}s"
}

private fun buildNextParams(step: WorkoutStep.Exercise): String {
    val entry = step.entry
    val parts = buildList {
        entry.reps?.let { add("${it} повт") }
        entry.durationSeconds?.let { add("${it}с") }
        entry.weightKg?.let { add("${it.toInt()} кг") }
    }
    return if (parts.isNotEmpty()) ", ${parts.joinToString(", ")}" else ""
}

// Extension to get a stable key for step remember
private fun WorkoutStep.Exercise.stepIndex(): String = "${blockIndex}_${entryIndex}_${setNumber}"

// import alias to avoid conflict with session models
private typealias ExerciseEntryDto = com.purefit.app.data.api.models.ExerciseEntryDto
private typealias SetBlockDto = com.purefit.app.data.api.models.SetBlockDto
