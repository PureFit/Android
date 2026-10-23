package com.purefit.app.ui.screens.session

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.stringResource
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseIntervalDto
import com.purefit.app.data.api.models.SetBlockDto
import com.purefit.app.ui.theme.Lime
import kotlin.math.min
import kotlinx.coroutines.delay

// ── Workout palette (always dark, even in light theme) ────────────────────────
private val WBg          = Color(0xFF080810)
private val WCard        = Color(0xFF12121C)
private val WSurface     = Color(0xFF1A1A28)
private val WText        = Color(0xFFFFFFFF)
private val WTextSub     = Color(0xFF8A8AA0)
private val WLime        = Color(0xFFCCF518)
private val WRest        = Color(0xFF4C9BF0)
private val WRestDim     = Color(0xFF1A2E4A)

private val motivationalMessages = listOf(
    "Keep pushing!", "You're on fire!", "Beast mode activated!",
    "Don't stop now!", "Almost there!", "Crushing it!",
    "Stay strong!", "One more set!", "You've got this!"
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

    var showExitDialog by remember { mutableStateOf(false) }

    // Перехватываем системный свайп/кнопку назад во время активной тренировки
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
            .background(WBg)
    ) {
        AnimatedContent(
            targetState = animKey,
            transitionSpec = {
                when {
                    targetState.startsWith("countdown") -> fadeIn(tween(400)) togetherWith fadeOut(tween(200))
                    targetState == "summary" -> slideInVertically(tween(500)) { it } + fadeIn(tween(400)) togetherWith
                            slideOutVertically(tween(300)) { -it } + fadeOut(tween(200))
                    else -> slideInHorizontally(tween(350, easing = EaseOutCubic)) { it / 3 } + fadeIn(tween(300)) togetherWith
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
                        onDone = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            vm.nextStep()
                        },
                        onSkipRest = { vm.skipRest() },
                        onPause = { vm.pause() },
                        onResume = { vm.resume() },
                        onSkipExercise = { vm.skipCurrentExercise() },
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CircularProgressIndicator(color = WLime, strokeWidth = 3.dp, modifier = Modifier.size(48.dp))
            Text(stringResource(R.string.session_preparing), color = WTextSub, fontSize = 14.sp)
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

    val label = if (seconds == 0) "GO!" else seconds.toString()
    val labelColor = if (seconds == 0) WLime else WText

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Pulsing rings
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
                .background(WCard),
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
            color = WTextSub,
            fontSize = 14.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp)
        )
    }
}

// ── Active workout ────────────────────────────────────────────────────────────

@Composable
private fun ActivePhase(
    phase: SessionPhase.Active,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onDone: () -> Unit,
    onSkipRest: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkipExercise: () -> Unit,
    onExitRequest: () -> Unit,
    onCompleteEarly: () -> Unit,
    onToggleOverview: () -> Unit,
    allSteps: List<WorkoutStep>
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (phase.isPaused) Modifier.blur(4.dp) else Modifier)
        ) {
            // ── Top bar ───────────────────────────────────────────────────────
            TopBar(
                elapsed = phase.elapsedSeconds,
                progress = if (phase.totalExerciseCount > 0)
                    phase.completedExerciseCount.toFloat() / phase.totalExerciseCount else 0f,
                onPause = onPause,
                onOverview = onToggleOverview,
                isPaused = phase.isPaused
            )

            AnimatedContent(
                targetState = phase.step,
                transitionSpec = {
                    slideInHorizontally(tween(380, easing = EaseOutCubic)) { it / 4 } + fadeIn(tween(300)) togetherWith
                            slideOutHorizontally(tween(250)) { -it / 4 } + fadeOut(tween(200))
                },
                label = "step"
            ) { step ->
                when (step) {
                    is WorkoutStep.Exercise -> ExerciseStep(
                        step = step,
                        exerciseNames = exerciseNames,
                        exerciseImages = exerciseImages,
                        onDone = onDone
                    )
                    is WorkoutStep.Rest -> RestStep(
                        step = step,
                        secondsLeft = phase.restSecondsLeft,
                        exerciseNames = exerciseNames,
                        onSkip = onSkipRest
                    )
                }
            }
        }

        // ── Pause overlay ─────────────────────────────────────────────────────
        AnimatedVisibility(
            visible = phase.isPaused,
            enter = fadeIn(tween(250)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize().zIndex(10f)
        ) {
            PauseOverlay(
                onResume = onResume,
                onSkip = { onResume(); onSkipExercise() },
                onCompleteEarly = onCompleteEarly,
                onExit = onExitRequest
            )
        }

        // ── Overview bottom sheet ─────────────────────────────────────────────
        AnimatedVisibility(
            visible = phase.showOverview,
            enter = slideInVertically(tween(350, easing = EaseOutCubic)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(tween(300)) { it } + fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(10f)
        ) {
            OverviewSheet(
                allSteps = allSteps,
                currentStepIndex = phase.stepIndex,
                exerciseNames = exerciseNames,
                onDismiss = onToggleOverview
            )
        }
    }
}

// ── Top bar ───────────────────────────────────────────────────────────────────

@Composable
private fun TopBar(
    elapsed: Int,
    progress: Float,
    onPause: () -> Unit,
    onOverview: () -> Unit,
    isPaused: Boolean
) {
    val animProgress by animateFloatAsState(progress, tween(600, easing = EaseOutCubic), label = "progress")

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp, bottom = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Elapsed time
            Text(
                text = formatTime(elapsed),
                color = WTextSub,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            // Progress text
            Text(
                text = "${(progress * 100).toInt()}%",
                color = WLime,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(6.dp))

        // Global progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(WSurface)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(WLime.copy(alpha = 0.7f), WLime)))
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Overview button
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(WSurface)
                    .clickable(onClick = onOverview),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.List, null, tint = WTextSub, modifier = Modifier.size(18.dp))
            }

            // Pause / Resume button
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isPaused) WLime else WSurface)
                    .clickable(onClick = onPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                    null,
                    tint = if (isPaused) WBg else WTextSub,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ── Exercise step ─────────────────────────────────────────────────────────────

@Composable
private fun ExerciseStep(
    step: WorkoutStep.Exercise,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onDone: () -> Unit
) {
    val entry = step.entry
    val name = exerciseNames[entry.exerciseId] ?: "Exercise"
    val imageUrl = exerciseImages[entry.exerciseId]
    val isDuration = entry.durationSeconds != null && entry.reps == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // ── Block header ──────────────────────────────────────────────────────
        BlockHeader(step = step, exerciseNames = exerciseNames)
        Spacer(Modifier.height(12.dp))

        // ── GIF card ──────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(WCard)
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
                    Icon(Icons.Default.FitnessCenter, null, tint = WTextSub, modifier = Modifier.size(64.dp))
                }
            }

            // Gradient overlay at bottom for text
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.45f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, WBg.copy(alpha = 0.95f)))
                    )
            )

            // Exercise name on image
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                Text(
                    name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = WText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                ParamsRow(entry = entry)
            }
        }

        Spacer(Modifier.height(12.dp))

        // ── Action area ───────────────────────────────────────────────────────
        val durationIntervals = entry.intervals.filter { it.durationSeconds != null && it.durationSeconds > 0 }
        when {
            isDuration -> {
                DurationTimer(
                    totalSeconds = entry.durationSeconds!!,
                    onDone = onDone
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, WTextSub.copy(alpha = 0.4f))
                ) {
                    Text(stringResource(R.string.session_complete_early), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WTextSub)
                }
            }
            durationIntervals.isNotEmpty() -> {
                IntervalTimer(intervals = durationIntervals, onDone = onDone)
            }
            else -> {
                Button(
                    onClick = onDone,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = WBg)
                ) {
                    Icon(Icons.Default.Check, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.session_set_done), fontSize = 16.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

// ── Block header (set counter + entry dots) ───────────────────────────────────

@Composable
private fun BlockHeader(step: WorkoutStep.Exercise, exerciseNames: Map<String, String>) {
    val block = step.block
    val sortedEntries = block.exerciseEntries.sortedBy { it.order }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WSurface)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                block.name?.takeIf { it.isNotBlank() } ?: "${stringResource(R.string.session_block_label)} ${step.blockIndex + 1}",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = WText
            )
            Text(
                "${stringResource(R.string.session_set_of)} ${step.setNumber} / ${step.totalSets}",
                fontSize = 11.sp,
                color = WTextSub
            )
        }

        // Entry dots
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            sortedEntries.forEachIndexed { idx, entry ->
                val isCurrent = idx == step.entryIndex
                val isDone = idx < step.entryIndex
                val dotColor = when {
                    isCurrent -> WLime
                    isDone    -> WLime.copy(alpha = 0.4f)
                    else      -> WCard
                }
                Box(
                    modifier = Modifier
                        .size(if (isCurrent) 10.dp else 7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

// ── Params row ────────────────────────────────────────────────────────────────

@Composable
private fun ParamsRow(entry: ExerciseEntryDto) {
    val parts = buildList {
        if (entry.intervals.isNotEmpty()) add("${entry.intervals.size} intervals")
        else {
            entry.reps?.let { add("$it reps") }
            entry.durationSeconds?.let { add(formatTime(it)) }
            entry.distanceMeters?.let { add("${it.toInt()}m") }
        }
        entry.weightKg?.let { add("${it.toInt()} kg") }
    }
    if (parts.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEach { p ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WText.copy(alpha = 0.12f))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(p, fontSize = 12.sp, color = WText.copy(alpha = 0.9f), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ── Duration timer ────────────────────────────────────────────────────────────

@Composable
private fun DurationTimer(totalSeconds: Int, onDone: () -> Unit) {
    var secondsLeft by remember(totalSeconds) { mutableIntStateOf(totalSeconds) }

    LaunchedEffect(totalSeconds) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        onDone()
    }

    val progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f
    val animProgress by animateFloatAsState(progress, tween(900, easing = LinearEasing), label = "dur")

    Box(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(120.dp),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                progress = { animProgress },
                modifier = Modifier.size(120.dp),
                color = WLime,
                trackColor = WSurface,
                strokeWidth = 8.dp,
                strokeCap = StrokeCap.Round
            )
            Text(
                formatTime(secondsLeft),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = WText
            )
        }
    }
}

// ── Interval timer ────────────────────────────────────────────────────────────

@Composable
private fun IntervalTimer(intervals: List<ExerciseIntervalDto>, onDone: () -> Unit) {
    var currentIndex by remember { mutableIntStateOf(0) }
    val interval = intervals.getOrNull(currentIndex)
    val totalSeconds = interval?.durationSeconds ?: 0
    var secondsLeft by remember(currentIndex) { mutableIntStateOf(totalSeconds) }

    LaunchedEffect(currentIndex) {
        while (secondsLeft > 0) {
            delay(1000)
            secondsLeft--
        }
        if (currentIndex < intervals.lastIndex) {
            currentIndex++
        } else {
            onDone()
        }
    }

    val progress = if (totalSeconds > 0) secondsLeft.toFloat() / totalSeconds else 0f
    val animProgress by animateFloatAsState(progress, tween(900, easing = LinearEasing), label = "iv")

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            "Interval ${currentIndex + 1} / ${intervals.size}",
            fontSize = 12.sp,
            color = WTextSub,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(8.dp))
        Box(modifier = Modifier.size(100.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { animProgress },
                modifier = Modifier.size(100.dp),
                color = WLime,
                trackColor = WSurface,
                strokeWidth = 8.dp,
                strokeCap = StrokeCap.Round
            )
            Text(formatTime(secondsLeft), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = WText)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                if (currentIndex < intervals.lastIndex) currentIndex++
                else onDone()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, WTextSub.copy(alpha = 0.4f))
        ) {
            Text(
                if (currentIndex < intervals.lastIndex) "NEXT INTERVAL" else stringResource(R.string.session_complete_early),
                fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WTextSub
            )
        }
    }
}

// ── Rest step ─────────────────────────────────────────────────────────────────

@Composable
private fun RestStep(
    step: WorkoutStep.Rest,
    secondsLeft: Int,
    exerciseNames: Map<String, String>,
    onSkip: () -> Unit
) {
    val progress = if (step.totalSeconds > 0) secondsLeft.toFloat() / step.totalSeconds else 0f
    val animProgress by animateFloatAsState(progress, tween(900, easing = LinearEasing), label = "rest")

    val infiniteTransition = rememberInfiniteTransition(label = "restPulse")
    val pulse1 by infiniteTransition.animateFloat(
        1f, 1.25f,
        infiniteRepeatable(tween(1200, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "p1"
    )
    val pulse2 by infiniteTransition.animateFloat(
        1f, 1.5f,
        infiniteRepeatable(tween(1200, 300, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "p2"
    )
    val pulse3 by infiniteTransition.animateFloat(
        1f, 1.7f,
        infiniteRepeatable(tween(1200, 600, easing = EaseInOutSine), RepeatMode.Reverse),
        label = "p3"
    )

    val restLabel = when (step.type) {
        RestType.BetweenBlocks  -> stringResource(R.string.session_rest_between_blocks)
        RestType.BetweenSets    -> stringResource(R.string.session_rest_between_sets)
        RestType.BetweenEntries -> stringResource(R.string.session_rest_label)
    }

    // Resolve "next" label
    val nextLabel = exerciseNames[step.nextLabel] ?: step.nextLabel

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f))

        // Pulsing rings + timer circle
        Box(
            modifier = Modifier.size(260.dp),
            contentAlignment = Alignment.Center
        ) {
            listOf(pulse3 to 0.04f, pulse2 to 0.07f, pulse1 to 0.11f).forEach { (scale, alpha) ->
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(WRest.copy(alpha = alpha))
                )
            }

            CircularProgressIndicator(
                progress = { animProgress },
                modifier = Modifier.size(180.dp),
                color = WRest,
                trackColor = WRestDim,
                strokeWidth = 8.dp,
                strokeCap = StrokeCap.Round
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    restLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WRest.copy(alpha = 0.7f),
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    formatTime(secondsLeft),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black,
                    color = WText
                )
                Text(
                    stringResource(R.string.session_seconds),
                    fontSize = 13.sp,
                    color = WTextSub
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        // Next exercise card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(WSurface)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(stringResource(R.string.session_next), fontSize = 10.sp, color = WTextSub, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text(
                nextLabel,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = WText,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(24.dp))

        TextButton(onClick = onSkip) {
            Text(
                stringResource(R.string.session_skip_rest),
                color = WTextSub,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(Modifier.weight(1f))
    }
}

// ── Pause overlay ─────────────────────────────────────────────────────────────

@Composable
private fun PauseOverlay(
    onResume: () -> Unit,
    onSkip: () -> Unit,
    onCompleteEarly: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(WCard)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(WSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Pause, null, tint = WLime, modifier = Modifier.size(28.dp))
            }

            Text(stringResource(R.string.session_pause_title), fontSize = 24.sp, fontWeight = FontWeight.Black, color = WText)
            Text(stringResource(R.string.session_pause_subtitle), fontSize = 13.sp, color = WTextSub)

            Spacer(Modifier.height(4.dp))

            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = WBg)
            ) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.session_pause_resume), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WTextSub),
                border = BorderStroke(1.dp, WSurface)
            ) {
                Text(stringResource(R.string.session_pause_skip), fontSize = 14.sp)
            }

            OutlinedButton(
                onClick = onCompleteEarly,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WLime),
                border = BorderStroke(1.dp, WLime.copy(alpha = 0.4f))
            ) {
                Icon(Icons.Default.CheckCircle, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.session_pause_complete), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }

            TextButton(onClick = onExit) {
                Text(stringResource(R.string.session_pause_exit), color = WTextSub, fontSize = 13.sp)
            }
        }
    }
}

// ── Overview sheet ────────────────────────────────────────────────────────────

@Composable
private fun OverviewSheet(
    allSteps: List<WorkoutStep>,
    currentStepIndex: Int,
    exerciseNames: Map<String, String>,
    onDismiss: () -> Unit
) {
    // Group steps by block
    val exerciseSteps = allSteps.filterIsInstance<WorkoutStep.Exercise>()
    val blocks = exerciseSteps.map { it.block }.distinctBy { it.id }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.75f)
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(WCard)
    ) {
        Column {
            // Handle + title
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
                        .background(WSurface)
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
                    color = WText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, null, tint = WTextSub, modifier = Modifier.size(18.dp))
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
    val headerColor = when {
        isDone   -> WLime.copy(alpha = 0.7f)
        isActive -> WLime
        else     -> WTextSub
    }
    val uniqueEntries = steps.map { it.entry }.distinctBy { it.exerciseId }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    block.name?.takeIf { it.isNotBlank() } ?: "${stringResource(R.string.session_block_label)} ${blockIndex + 1}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDone) WTextSub else WText
                )
            }
            Text(
                "${block.setsCount}×",
                fontSize = 12.sp,
                color = WTextSub
            )
        }

        HorizontalDivider(color = WCard, thickness = 1.dp)

        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    else           -> WTextSub.copy(alpha = 0.3f)
                                }
                            )
                    )
                    Text(
                        exerciseNames[entry.exerciseId] ?: "Exercise",
                        fontSize = 12.sp,
                        color = when {
                            isEntryCurrent -> WText
                            isEntryDone    -> WTextSub.copy(alpha = 0.5f)
                            else           -> WTextSub
                        },
                        fontWeight = if (isEntryCurrent) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

// ── Summary ───────────────────────────────────────────────────────────────────

@Composable
private fun SummaryPhase(
    phase: SessionPhase.Summary,
    setName: String,
    onFinish: () -> Unit
) {
    // Animated entrance for each stat
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(100); visible = true }

    val message = remember { motivationalMessages.random() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(0.8f))

        // Trophy icon with glow
        Box(
            modifier = Modifier.size(100.dp),
            contentAlignment = Alignment.Center
        ) {
            val glowAnim by rememberInfiniteTransition(label = "glow").animateFloat(
                0.3f, 0.7f,
                infiniteRepeatable(tween(1800, easing = EaseInOutSine), RepeatMode.Reverse),
                label = "glowA"
            )
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(WLime.copy(alpha = glowAnim * 0.15f))
            )
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(WLime.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.EmojiEvents, null, tint = WLime, modifier = Modifier.size(40.dp))
            }
        }

        Spacer(Modifier.height(20.dp))

        AnimatedVisibility(visible = visible, enter = fadeIn(tween(600)) + slideInVertically(tween(500)) { 40 }) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.session_complete_title), fontSize = 28.sp, fontWeight = FontWeight.Black, color = WText)
                Text(setName, fontSize = 14.sp, color = WTextSub)
                Spacer(Modifier.height(4.dp))
                Text(message, fontSize = 15.sp, color = WLime, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(32.dp))

        // Stats row
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(700, 200)) + slideInVertically(tween(600, 200)) { 40 }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(WCard)
                    .padding(vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStat(
                    value = formatTime(phase.durationSeconds),
                    label = stringResource(R.string.session_complete_duration)
                )
                Box(Modifier.width(1.dp).height(40.dp).background(WSurface))
                SummaryStat(
                    value = "${phase.blocksCompleted}",
                    label = stringResource(R.string.session_complete_blocks)
                )
                Box(Modifier.width(1.dp).height(40.dp).background(WSurface))
                SummaryStat(
                    value = "${phase.setsCompleted}",
                    label = stringResource(R.string.session_complete_sets)
                )
            }
        }

        Spacer(Modifier.weight(1f))

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(700, 400)) + slideInVertically(tween(600, 400)) { 40 }
        ) {
            Button(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = WBg)
            ) {
                Text(stringResource(R.string.session_complete_finish), fontSize = 16.sp, fontWeight = FontWeight.Black)
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SummaryStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black, color = WText)
        Text(label, fontSize = 12.sp, color = WTextSub)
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .padding(32.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(WCard)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(WSurface),
                contentAlignment = Alignment.Center
            ) {
                Text("⚡", fontSize = 28.sp)
            }
            Text(stringResource(R.string.session_resume_title), fontSize = 20.sp, fontWeight = FontWeight.Black, color = WText, textAlign = TextAlign.Center)
            Text(
                "${stringResource(R.string.session_resume_message)} $lastStepIndex / $totalSteps",
                fontSize = 13.sp, color = WTextSub, textAlign = TextAlign.Center
            )
            Button(
                onClick = onResume,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = WBg)
            ) {
                Text(stringResource(R.string.session_resume_continue), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onStartFresh) {
                Text(stringResource(R.string.session_resume_fresh), color = WTextSub, fontSize = 13.sp)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WCard,
        shape = RoundedCornerShape(20.dp),
        title = { Text(stringResource(R.string.session_exit_title), color = WText, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.session_exit_message), color = WTextSub, fontSize = 13.sp)
                Button(
                    onClick = onSaveAndExit,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WLime, contentColor = WBg)
                ) {
                    Text(stringResource(R.string.session_exit_save), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                Text(
                    stringResource(R.string.session_exit_save_hint),
                    color = WTextSub.copy(alpha = 0.6f), fontSize = 11.sp
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDismiss, colors = ButtonDefaults.textButtonColors(contentColor = WTextSub)) {
                    Text(stringResource(R.string.session_exit_back))
                }
                TextButton(onClick = onAbandon, colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF4D4D))) {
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
    return if (m > 0) "${m}m ${s.toString().padStart(2, '0')}s" else "${s}s"
}

// import alias to avoid conflict with session models
private typealias ExerciseEntryDto = com.purefit.app.data.api.models.ExerciseEntryDto
private typealias SetBlockDto = com.purefit.app.data.api.models.SetBlockDto
