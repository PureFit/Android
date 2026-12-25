package com.purefit.app.ui.screens.catalog

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.api.models.ExerciseEntryDto
import com.purefit.app.data.api.models.IntervalRequest
import com.purefit.app.data.api.models.SetBlockDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.ui.theme.*

// ── Entry point ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutExerciseSheet(
    exerciseId: String,
    entry: ExerciseEntryDto,
    block: SetBlockDto,
    onDismiss: () -> Unit,
    onSave: (reps: Int?, weightKg: Float?, durationSeconds: Int?, rest: Int, intervals: List<IntervalRequest>) -> Unit,
    onNavigateToAI: () -> Unit = {},
    onNavigateToCatalog: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val repository = remember { ExerciseRepository(TokenDataStore(context)) }

    var detail by remember { mutableStateOf<ExerciseDetailsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var muscleSvg by remember { mutableStateOf<String?>(null) }
    var svgLoading by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedSetIndex by remember { mutableIntStateOf(0) }
    var showReplace by remember { mutableStateOf(false) }
    // Hoisted outside ModalBottomSheet so MuscleMapSheet renders in its own window above the sheet
    var muscleMapData by remember { mutableStateOf<com.purefit.app.ui.components.MuscleMapData.Load?>(null) }

    // ── Collapsing hero state ─────────────────────────────────────────────────
    val density = LocalDensity.current
    val maxHeroPx = with(density) { 220.dp.toPx() }
    val minHeroPx = with(density) { 56.dp.toPx() }
    var heroHeightPx by remember { mutableStateOf(maxHeroPx) }
    val collapseFraction by remember { derivedStateOf {
        1f - ((heroHeightPx - minHeroPx) / (maxHeroPx - minHeroPx)).coerceIn(0f, 1f)
    } }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Consume upward scroll to collapse hero
                if (available.y < 0f && heroHeightPx > minHeroPx) {
                    val newH = (heroHeightPx + available.y).coerceAtLeast(minHeroPx)
                    val consumed = newH - heroHeightPx
                    heroHeightPx = newH
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Expand hero when scrolled back to top
                if (available.y > 0f && heroHeightPx < maxHeroPx) {
                    val newH = (heroHeightPx + available.y).coerceAtMost(maxHeroPx)
                    val delta = newH - heroHeightPx
                    heroHeightPx = newH
                    return Offset(0f, delta)
                }
                return Offset.Zero
            }
        }
    }

    // Per-circle edits: index → (reps, weightKg, durationSeconds)
    // Initialised from entry.intervals[i] if it exists, otherwise from entry global fields
    val circleEdits = remember {
        androidx.compose.runtime.snapshots.SnapshotStateMap<Int, Triple<Int?, Float?, Int?>>().apply {
            for (i in 0 until block.setsCount) {
                val iv = entry.intervals.getOrNull(i)
                put(i, Triple(
                    iv?.reps ?: entry.reps,
                    iv?.weightKg ?: entry.weightKg,
                    iv?.durationSeconds ?: entry.durationSeconds
                ))
            }
        }
    }
    // Per-circle cardio data: index → (distanceMeters, speedKmh)
    val cardioEdits = remember {
        androidx.compose.runtime.snapshots.SnapshotStateMap<Int, Pair<Float?, Float?>>().apply {
            for (i in 0 until block.setsCount) {
                val iv = entry.intervals.getOrNull(i)
                put(i, Pair(
                    iv?.distanceMeters ?: entry.distanceMeters,
                    iv?.speedKmh ?: entry.speedKmh
                ))
            }
        }
    }

    LaunchedEffect(exerciseId) {
        loading = true
        detail = repository.getExerciseById(exerciseId)
        loading = false
        detail?.let { ex ->
            if (ex.primaryMuscles.isNotEmpty() || ex.secondaryMuscles.isNotEmpty()) {
                svgLoading = true
                muscleSvg = repository.getMuscleSvg(ex.primaryMuscles, ex.secondaryMuscles)
                svgLoading = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .nestedScroll(nestedScrollConnection)
        ) {
            // ── Collapsing hero ───────────────────────────────────────────────
            val heroHeight: Dp = with(density) { heroHeightPx.toDp() }
            // Corner radius shrinks from Radius.sheet → 0 as hero collapses
            val heroCornerRadius = Radius.sheet * (1f - collapseFraction)
            // Background transitions White → #0C0E0A
            val heroBgColor = lerp(Color.White, Color(0xFF0C0E0A), collapseFraction)
            // GIF fades out in first 70% of collapse
            val gifAlpha = (1f - collapseFraction / 0.7f).coerceIn(0f, 1f)
            // Exercise name fades in after 60% collapse
            val nameAlpha = ((collapseFraction - 0.6f) / 0.4f).coerceIn(0f, 1f)
            // Close icon: Black on white → onBackground on dark
            val iconTint = lerp(Color.Black, colors.onBackground, collapseFraction)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .clip(RoundedCornerShape(topStart = heroCornerRadius, topEnd = heroCornerRadius))
                    .background(heroBgColor)
            ) {
                // GIF — visible when mostly expanded
                if (gifAlpha > 0f) {
                    detail?.gifUrl?.let { url ->
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(url).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(Dimens.base)
                                .alpha(gifAlpha)
                        )
                    }
                }
                // Exercise name — visible when mostly collapsed
                if (nameAlpha > 0f) {
                    detail?.let { ex ->
                        Text(
                            text = ex.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground.copy(alpha = nameAlpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 52.dp)
                        )
                    }
                }
                // Close button — always visible
                Box(
                    modifier = Modifier
                        .padding(Dimens.base)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.12f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ── Scrollable content ────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // ── Title + subtitle ─────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .padding(horizontal = Dimens.screenH)
                        .padding(top = Dimens.base, bottom = Dimens.md)
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Lime, strokeWidth = 2.dp)
                    } else {
                        val ex = detail
                        if (ex != null) {
                            Text(
                                text = ex.name,
                                style = MaterialTheme.typography.headlineLarge,
                                color = colors.onBackground
                            )
                            val equip = ex.equipmentsRu.takeIf { it.isNotEmpty() } ?: ex.equipments
                            val subtitle = listOfNotNull(
                                ex.category.takeIf { it.isNotBlank() },
                                equip.take(2).joinToString(", ").takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (subtitle.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(subtitle, fontSize = 13.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }

                // ── Pill tab selector ────────────────────────────────────────
                WorkoutExTabRow(selectedTab = selectedTab, onSelect = { selectedTab = it }, colors = colors)

                Spacer(Modifier.height(Dimens.base))

                // ── Tab content ──────────────────────────────────────────────
                when (selectedTab) {
                    0 -> SetsTab(
                        block = block,
                        entry = entry,
                        selectedSetIndex = selectedSetIndex,
                        onSetSelect = { selectedSetIndex = it },
                        circleEdits = circleEdits,
                        onCircleEdit = { idx, reps, weight, duration ->
                            circleEdits[idx] = Triple(reps, weight, duration)
                        },
                        cardioEdits = cardioEdits,
                        onCardioEdit = { idx, distM, speedK ->
                            cardioEdits[idx] = Pair(distM, speedK)
                        },
                        referenceSpeedKmh = detail?.exerciseTypes?.firstOrNull { it.referenceSpeedKmh != null }?.referenceSpeedKmh,
                        colors = colors
                    )
                    1 -> TechniqueTab(detail = detail, colors = colors)
                    2 -> MusclesTab(
                        detail = detail,
                        muscleSvg = muscleSvg,
                        svgLoading = svgLoading,
                        colors = colors,
                        onShowMuscleMap = { data -> muscleMapData = data }
                    )
                }

                Spacer(Modifier.height(Dimens.xl))

                // ── Bottom buttons ───────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.screenH)
                        .padding(bottom = Dimens.base),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.md)
                ) {
                    OutlinedButton(
                        onClick = { showReplace = true },
                        modifier = Modifier.height(52.dp),
                        shape = RoundedCornerShape(Radius.button),
                        border = BorderStroke(1.dp, colors.surfaceVariant),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.exercise_replace), fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            val intervals = (0 until block.setsCount).map { i ->
                                val (r, w, d) = circleEdits[i] ?: Triple(entry.reps, entry.weightKg, entry.durationSeconds)
                                val (distM, speedK) = cardioEdits[i] ?: Pair(entry.distanceMeters, entry.speedKmh)
                                IntervalRequest(reps = r, weightKg = w, durationSeconds = d, distanceMeters = distM, speedKmh = speedK)
                            }
                            val first = circleEdits[0] ?: Triple(entry.reps, entry.weightKg, entry.durationSeconds)
                            onSave(first.first, first.second, first.third, entry.restAfterCurrentEntrySeconds, intervals)
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(Radius.button),
                        colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A))
                    ) {
                        Text("Готово", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
    }

    // ── Replace sheet ─────────────────────────────────────────────────────────
    if (showReplace) {
        ReplaceExerciseSheet(
            relatedExercises = detail?.relatedExercises ?: emptyList(),
            onDismiss = { showReplace = false },
            onAskTrainer = { showReplace = false; onNavigateToAI() },
            onFindInCatalog = { showReplace = false; onNavigateToCatalog() }
        )
    }

    // ── Muscle map (outside ModalBottomSheet to render above it) ──────────────
    muscleMapData?.let { data ->
        com.purefit.app.ui.components.MuscleMapSheet(
            data = data,
            onDismiss = { muscleMapData = null }
        )
    }
}

// ── Pill tab selector ─────────────────────────────────────────────────────────

@Composable
private fun WorkoutExTabRow(
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    colors: AppColors
) {
    val tabs = listOf(
        stringResource(R.string.exercise_tab_sets),
        stringResource(R.string.exercise_tab_technique),
        stringResource(R.string.exercise_tab_muscles)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH)
            .clip(RoundedCornerShape(Radius.chip))
            .background(colors.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        tabs.forEachIndexed { index, label ->
            val isSelected = selectedTab == index
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) colors.onBackground else Color.Transparent,
                animationSpec = tween(Motion.FAST),
                label = "tabBg$index"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) colors.background else colors.textSecondary,
                animationSpec = tween(Motion.FAST),
                label = "tabText$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.chip))
                    .background(bgColor)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = textColor
                )
            }
        }
    }
}

// ── Sets tab ──────────────────────────────────────────────────────────────────

@Composable
private fun SetsTab(
    block: SetBlockDto,
    entry: ExerciseEntryDto,
    selectedSetIndex: Int,
    onSetSelect: (Int) -> Unit,
    circleEdits: Map<Int, Triple<Int?, Float?, Int?>>,
    onCircleEdit: (idx: Int, reps: Int?, weight: Float?, duration: Int?) -> Unit,
    cardioEdits: Map<Int, Pair<Float?, Float?>> = emptyMap(),
    onCardioEdit: (idx: Int, distanceMeters: Float?, speedKmh: Float?) -> Unit = { _, _, _ -> },
    referenceSpeedKmh: Float? = null,
    colors: AppColors
) {
    val isMultiExercise = block.exerciseEntries.size > 1
    val contextLabel = if (isMultiExercise)
        stringResource(R.string.exercise_sets_context_circles, block.name ?: "Block", block.setsCount)
    else
        stringResource(R.string.exercise_sets_context, block.name ?: "Block", block.setsCount)
    val restLabel = stringResource(R.string.exercise_rest_between, formatRestShort(block.restBetweenSetsSeconds))
    val isTimeBased = entry.durationSeconds != null && entry.reps == null
    // Cardio with distance: has referenceSpeedKmh defined in its exercise type
    val isCardioWithDistance = referenceSpeedKmh != null || entry.distanceMeters != null

    val current = circleEdits[selectedSetIndex] ?: Triple(entry.reps, entry.weightKg, entry.durationSeconds)
    val currentReps = current.first
    val currentWeight = current.second
    val currentDuration = current.third
    val currentCardioPair = cardioEdits[selectedSetIndex] ?: Pair(entry.distanceMeters, entry.speedKmh)
    val currentDistM = currentCardioPair.first
    val currentSpeedKmh = currentCardioPair.second

    // "Make all same" visibility
    val allSame = if (isTimeBased && isCardioWithDistance) {
        (0 until block.setsCount).all {
            circleEdits[it]?.third == currentDuration && cardioEdits[it]?.first == currentDistM
        }
    } else if (isTimeBased) {
        (0 until block.setsCount).all { circleEdits[it]?.third == currentDuration }
    } else {
        (0 until block.setsCount).all {
            circleEdits[it]?.first == currentReps && circleEdits[it]?.second == currentWeight
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Block context row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.screenH),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(contextLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            Text(restLabel, fontSize = 13.sp, color = colors.textSecondary)
        }

        Spacer(Modifier.height(Dimens.md))

        // Set tiles
        LazyRow(
            contentPadding = PaddingValues(horizontal = Dimens.screenH),
            horizontalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            itemsIndexed(List(block.setsCount) { it }) { idx, _ ->
                val isSelected = selectedSetIndex == idx
                val tileLabel = if (isMultiExercise)
                    stringResource(R.string.exercise_circle_label, idx + 1)
                else
                    stringResource(R.string.exercise_set_label, idx + 1)

                val tile = circleEdits[idx] ?: Triple(entry.reps, entry.weightKg, entry.durationSeconds)
                val tileReps = tile.first
                val tileWeight = tile.second
                val tileDuration = tile.third
                val tileCardio = cardioEdits[idx] ?: Pair(entry.distanceMeters, entry.speedKmh)
                val tileDistM = tileCardio.first

                Column(
                    modifier = Modifier
                        .width(100.dp)
                        .clip(RoundedCornerShape(Radius.card))
                        .background(if (isSelected) colors.onBackground else colors.surfaceVariant)
                        .clickable { onSetSelect(idx) }
                        .padding(Dimens.md),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = tileLabel,
                        fontSize = 12.sp,
                        color = if (isSelected) colors.background.copy(alpha = 0.6f) else colors.textSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    if (isTimeBased && isCardioWithDistance) {
                        Text(
                            text = formatDurationShort(tileDuration ?: 0),
                            style = NumDisplayMedium,
                            color = if (isSelected) colors.background else colors.onBackground
                        )
                        Text(
                            text = if (tileDistM != null) "${String.format("%.1f", tileDistM / 1000f)} км" else "— км",
                            fontSize = 12.sp,
                            color = if (isSelected) colors.background.copy(alpha = 0.6f) else colors.textSecondary
                        )
                    } else if (isTimeBased) {
                        Text(
                            text = "${tileDuration ?: "—"}",
                            style = NumDisplayMedium,
                            color = if (isSelected) colors.background else colors.onBackground
                        )
                        Text(
                            text = "сек",
                            fontSize = 12.sp,
                            color = if (isSelected) colors.background.copy(alpha = 0.6f) else colors.textSecondary
                        )
                    } else {
                        Text(
                            text = "${tileWeight?.toInt() ?: "—"}",
                            style = NumDisplayMedium,
                            color = if (isSelected) colors.background else colors.onBackground
                        )
                        Text(
                            text = "кг × ${tileReps ?: "—"}",
                            fontSize = 12.sp,
                            color = if (isSelected) colors.background.copy(alpha = 0.6f) else colors.textSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(Dimens.xl))

        // Editor
        if (isTimeBased && isCardioWithDistance) {
            // Cardio with distance: time + distance, computed pace shown below
            val computedPace: String? = if (currentDuration != null && currentDuration > 0 && currentDistM != null && currentDistM > 0) {
                val distKm = currentDistM / 1000f
                val durationMin = currentDuration / 60f
                val paceMinPerKm = durationMin / distKm
                val paceMin = paceMinPerKm.toInt()
                val paceSec = ((paceMinPerKm - paceMin) * 60).toInt()
                "$paceMin:${paceSec.toString().padStart(2, '0')} мин/км"
            } else null
            val hasOldDataOnly = entry.distanceMeters == null && entry.durationSeconds != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenH),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                // Time column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Radius.card))
                        .background(colors.surface)
                        .padding(Dimens.base),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Время", fontSize = 13.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(Dimens.sm))
                    Text(
                        text = formatDurationShort(currentDuration ?: 0),
                        style = NumDisplayLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(Dimens.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        StepperButton(label = "−", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, null, null, ((currentDuration ?: 0) - 30).coerceAtLeast(0))
                        }
                        StepperButton(label = "+", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, null, null, (currentDuration ?: 0) + 30)
                        }
                    }
                }
                // Distance column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Radius.card))
                        .background(colors.surface)
                        .padding(Dimens.base),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Дистанция, км", fontSize = 13.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(Dimens.sm))
                    Text(
                        text = if (currentDistM != null) String.format("%.1f", currentDistM / 1000f) else "—",
                        style = NumDisplayLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(Dimens.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        StepperButton(label = "−", modifier = Modifier.weight(1f)) {
                            onCardioEdit(selectedSetIndex, ((currentDistM ?: 0f) - 500f).coerceAtLeast(0f), currentSpeedKmh)
                        }
                        StepperButton(label = "+", modifier = Modifier.weight(1f)) {
                            onCardioEdit(selectedSetIndex, (currentDistM ?: 0f) + 500f, currentSpeedKmh)
                        }
                    }
                }
            }
            if (computedPace != null) {
                Spacer(Modifier.height(Dimens.sm))
                Text(
                    text = "Темп: $computedPace",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Dimens.screenH)
                )
            }
            if (hasOldDataOnly) {
                Spacer(Modifier.height(Dimens.sm))
                Text(
                    text = "Укажи дистанцию, чтобы посчитать нагрузку",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = Dimens.screenH)
                )
            }
        } else if (isTimeBased) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenH)
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surface)
                    .padding(Dimens.base),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.exercise_time), fontSize = 13.sp, color = colors.textSecondary)
                Spacer(Modifier.height(Dimens.sm))
                Text(
                    text = "${currentDuration ?: 0} сек",
                    style = NumDisplayLarge,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(Dimens.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.md)
                ) {
                    StepperButton(label = "−", modifier = Modifier.weight(1f)) {
                        onCircleEdit(selectedSetIndex, currentReps, currentWeight, ((currentDuration ?: 0) - 5).coerceAtLeast(0))
                    }
                    StepperButton(label = "+", modifier = Modifier.weight(1f)) {
                        onCircleEdit(selectedSetIndex, currentReps, currentWeight, (currentDuration ?: 0) + 5)
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenH),
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                // Weight column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Radius.card))
                        .background(colors.surface)
                        .padding(Dimens.base),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.exercise_weight_kg), fontSize = 13.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(Dimens.sm))
                    Text(
                        text = "${currentWeight?.toInt() ?: 0}",
                        style = NumDisplayLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(Dimens.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        StepperButton(label = "−", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, currentReps, ((currentWeight ?: 0f) - 2.5f).coerceAtLeast(0f), currentDuration)
                        }
                        StepperButton(label = "+", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, currentReps, (currentWeight ?: 0f) + 2.5f, currentDuration)
                        }
                    }
                }

                // Reps column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(Radius.card))
                        .background(colors.surface)
                        .padding(Dimens.base),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.exercise_reps), fontSize = 13.sp, color = colors.textSecondary)
                    Spacer(Modifier.height(Dimens.sm))
                    Text(
                        text = "${currentReps ?: 0}",
                        style = NumDisplayLarge,
                        color = colors.onBackground
                    )
                    Spacer(Modifier.height(Dimens.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                        StepperButton(label = "−", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, ((currentReps ?: 0) - 1).coerceAtLeast(0), currentWeight, currentDuration)
                        }
                        StepperButton(label = "+", modifier = Modifier.weight(1f)) {
                            onCircleEdit(selectedSetIndex, (currentReps ?: 0) + 1, currentWeight, currentDuration)
                        }
                    }
                }
            }
        }

        // "Make all same" button — shown only when circles differ
        if (!allSame) {
            Spacer(Modifier.height(Dimens.md))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.screenH)
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surfaceVariant)
                    .clickable {
                        for (i in 0 until block.setsCount) {
                            onCircleEdit(i, currentReps, currentWeight, currentDuration)
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Сделать все такими же",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
            }
        }

        // Last time row
        Spacer(Modifier.height(Dimens.base))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.screenH),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(stringResource(R.string.exercise_last_time), fontSize = 13.sp, color = colors.textSecondary)
            Text(stringResource(R.string.exercise_last_time_none), fontSize = 13.sp, color = colors.textHint)
        }
    }
}

// ── Stepper button ────────────────────────────────────────────────────────────

@Composable
private fun StepperButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Light, color = colors.onBackground)
    }
}

// ── Technique tab ─────────────────────────────────────────────────────────────

@Composable
private fun TechniqueTab(detail: ExerciseDetailsDto?, colors: AppColors) {
    if (detail == null) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH),
        verticalArrangement = Arrangement.spacedBy(Dimens.base)
    ) {
        detail.instructions.forEachIndexed { index, step ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Text(
                    text = "${index + 1}",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Lime,
                    modifier = Modifier.width(28.dp)
                )
                Text(
                    text = step,
                    fontSize = 15.sp,
                    color = colors.onBackground,
                    lineHeight = 22.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ── Muscles tab ───────────────────────────────────────────────────────────────

// Groups muscle name: "Большая грудная (грудинная головка)" → "Большая грудная"
private fun muscleGroupName(name: String): String =
    if (name.contains('(')) name.substringBefore('(').trim() else name

private val MuscleRolePrimary = Color(0xFFF2392E)
private val MuscleRoleSecondary = Color(0xFFFF9A3D)
private val MuscleRolePrimaryLabel = Color(0xFFFF8A7A)
private val MuscleRoleSecondaryLabel = Color(0xFFFFB470)

@Composable
private fun MusclesTab(
    detail: ExerciseDetailsDto?,
    muscleSvg: String?,
    svgLoading: Boolean,
    colors: AppColors,
    onShowMuscleMap: (com.purefit.app.ui.components.MuscleMapData.Load) -> Unit = {}
) {
    if (detail == null) return

    val isFlexibility = detail.category.lowercase() == "flexibility"

    // Always use MuscleSvgMap for Russian names (overrides backend translation)
    val primaryRu = detail.primaryMuscles.map { MuscleSvgMap.getRuName(it) }
    val secondaryRu = detail.secondaryMuscles.map { MuscleSvgMap.getRuName(it) }

    // SVG region IDs for coloring the preview
    val primarySvgIds = detail.primaryMuscles.mapNotNull { MuscleSvgMap.getSvgId(it) }.distinct()
    val secondarySvgIds = detail.secondaryMuscles.mapNotNull { MuscleSvgMap.getSvgId(it) }.distinct()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH),
        horizontalArrangement = Arrangement.spacedBy(Dimens.base),
        verticalAlignment = Alignment.Top
    ) {
        // Body SVG figure — color primary red, secondary orange
        Box(
            modifier = Modifier
                .width(140.dp)
                .height(220.dp)
                .clip(RoundedCornerShape(Radius.lg))
                .background(colors.card)
                .clickable {
                    if (muscleSvg != null) {
                        val percentages = buildMap<String, Float> {
                            detail.primaryMuscles.forEach { put(it, 100f) }
                            detail.secondaryMuscles.forEach { putIfAbsent(it, 50f) }
                        }
                        onShowMuscleMap(
                            com.purefit.app.ui.components.MuscleMapData.Load(
                                percentages = percentages,
                                subtitle = detail.nameRu ?: detail.name,
                                svg = muscleSvg
                            )
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                svgLoading -> CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Lime, strokeWidth = 2.dp)
                muscleSvg != null -> {
                    val primaryIdsJs = primarySvgIds.joinToString(",") { "'$it'" }
                    val secondaryIdsJs = secondarySvgIds.joinToString(",") { "'$it'" }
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
                            val dark = muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                            val html = """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<style>*{-webkit-user-select:none;}html,body{margin:0;padding:0;background:transparent;}svg{width:100%;height:auto;display:block;}</style>
<script>
function init(){
  [$primaryIdsJs].forEach(function(id){var e=document.getElementById(id);if(e)e.setAttribute('fill','#F2392E');});
  [$secondaryIdsJs].forEach(function(id){var e=document.getElementById(id);if(e)e.setAttribute('fill','#FF9A3D');});
}
document.addEventListener('DOMContentLoaded',init);
</script>
</head><body>$dark</body></html>""".trimIndent()
                            wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(colors.cardButton),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            tint = colors.onBackground,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                else -> Icon(Icons.Default.FitnessCenter, null, tint = colors.textHint, modifier = Modifier.size(32.dp))
            }
        }

        // Muscle list: primary first, then secondary. No fake percentages.
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.md)
        ) {
            primaryRu.forEach { name ->
                MuscleRow(
                    name = name,
                    roleLabel = if (isFlexibility) "Растягивается" else "Основная",
                    dotColor = MuscleRolePrimary,
                    labelColor = MuscleRolePrimaryLabel,
                    colors = colors
                )
            }
            secondaryRu.forEach { name ->
                MuscleRow(
                    name = name,
                    roleLabel = "Помогает",
                    dotColor = MuscleRoleSecondary,
                    labelColor = MuscleRoleSecondaryLabel,
                    colors = colors
                )
            }
        }
    }
}

@Composable
private fun MuscleRow(
    name: String,
    roleLabel: String,
    dotColor: Color,
    labelColor: Color,
    colors: AppColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Role dot
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name.replaceFirstChar { it.uppercase() },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Text(
                text = roleLabel,
                fontSize = 11.sp,
                color = labelColor
            )
        }
    }
}

// ── Replace sheet ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReplaceExerciseSheet(
    relatedExercises: List<ExerciseDto>,
    onDismiss: () -> Unit,
    onAskTrainer: () -> Unit,
    onFindInCatalog: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        dragHandle = { Box(modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) {
            Box(modifier = Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant))
        }}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.screenH)
                .navigationBarsPadding()
                .padding(bottom = Dimens.base)
        ) {
            Text(
                text = stringResource(R.string.exercise_replace_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.onBackground
            )
            Spacer(Modifier.height(Dimens.base))

            // Related exercises
            relatedExercises.take(3).forEach { ex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.card))
                        .background(colors.surfaceVariant)
                        .clickable { onDismiss() }
                        .padding(Dimens.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.md)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(Radius.md))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(ex.gifUrl ?: ex.imageUrl).crossfade(true).build(),
                            contentDescription = ex.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(4.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                        val info = listOfNotNull(
                            ex.primaryMusclesRu.firstOrNull() ?: ex.primaryMuscles.firstOrNull()
                        ).joinToString(", ")
                        if (info.isNotBlank()) Text(info, fontSize = 12.sp, color = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(Dimens.sm))
            }

            Spacer(Modifier.height(Dimens.sm))

            // Ask trainer button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surfaceVariant)
                    .clickable { onAskTrainer() }
                    .padding(Dimens.base),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Icon(Icons.Default.SmartToy, contentDescription = null, tint = Lime, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.exercise_ask_trainer), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            }

            Spacer(Modifier.height(Dimens.sm))

            // Find in catalog button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.card))
                    .background(colors.surfaceVariant)
                    .clickable { onFindInCatalog() }
                    .padding(Dimens.base),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.exercise_find_in_catalog), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatDurationShort(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}:${s.toString().padStart(2, '0')}" else "${s}с"
}

private fun formatRestShort(seconds: Int): String {
    if (seconds <= 0) return "0с"
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0 && s == 0) "${m}мин"
    else if (m > 0) "${m}м ${s}с"
    else "${s}с"
}
