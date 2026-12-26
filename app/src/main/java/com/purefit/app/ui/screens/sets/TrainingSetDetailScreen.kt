package com.purefit.app.ui.screens.sets

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.*
import com.purefit.app.ui.screens.catalog.WorkoutExerciseSheet
import com.purefit.app.ui.theme.*
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableColumn

// ── Muscle group aggregation ──────────────────────────────────────────────────

private fun muscleToGroupRu(key: String): String {
    val k = key.lowercase()
    return when {
        k.contains("pec") || k.contains("chest")                     -> "Грудь"
        k.contains("lat") || (k.contains("back") && !k.contains("lower")) -> "Широчайшие"
        k.contains("lowerback") || k.contains("lower_back") || k.contains("erector") -> "Нижняя спина"
        k.contains("trap")                                            -> "Трапеции"
        k.contains("rhomboid")                                        -> "Ромбовидные"
        k.contains("frontdelt") || k.contains("front_delt") || k.contains("anteriordelt") -> "Передние дельты"
        k.contains("sidedelt") || k.contains("side_delt") || k.contains("lateraldelt")    -> "Боковые дельты"
        k.contains("reardelt") || k.contains("rear_delt") || k.contains("posteriordelt")  -> "Задние дельты"
        k.contains("delt") || k.contains("shoulder")                 -> "Плечи"
        k.contains("tricep")                                          -> "Трицепс"
        k.contains("bicep")                                           -> "Бицепс"
        k.contains("forearm")                                         -> "Предплечья"
        k.contains("quad")                                            -> "Квадрицепс"
        k.contains("hamstring")                                       -> "Бицепс бедра"
        k.contains("glute")                                           -> "Ягодицы"
        k.contains("calf") || k.contains("calve")                    -> "Икры"
        k.contains("shin") || k.contains("tibial")                   -> "Голени"
        k.contains("adduct")                                          -> "Приводящие"
        k.contains("abduct")                                          -> "Отводящие"
        k.contains("hipflex") || k.contains("hip_flex")              -> "Сгибатели бедра"
        k.contains("obliq")                                           -> "Косые"
        k.contains("abs") || k.contains("abdomin")                   -> "Пресс"
        k.contains("core")                                            -> "Корпус"
        k.contains("neck")                                            -> "Шея"
        k.contains("rotator")                                         -> "Вращательная манжета"
        else -> com.purefit.app.ui.screens.catalog.MuscleSvgMap.getRuName(key)
    }
}

/** Merge sub-muscles into groups and sum percentages. */
private fun aggregateMuscleGroups(raw: Map<String, Float>): Map<String, Float> {
    val grouped = mutableMapOf<String, Float>()
    for ((k, v) in raw) {
        val group = muscleToGroupRu(k)
        grouped[group] = (grouped[group] ?: 0f) + v
    }
    return grouped
}

// ── Duration estimate ─────────────────────────────────────────────────────────

private fun computeEstimatedMinutes(blocks: List<SetBlockDto>): Int {
    var totalSeconds = 0
    for (block in blocks) {
        val rounds = block.setsCount
        var perRound = 0
        for (entry in block.exerciseEntries) {
            perRound += entry.durationSeconds ?: ((entry.reps ?: 10) * 3)
            perRound += entry.restAfterCurrentEntrySeconds
        }
        totalSeconds += perRound * rounds
        totalSeconds += block.restBetweenSetsSeconds * (rounds - 1).coerceAtLeast(0)
        totalSeconds += block.restAfterBlockSeconds
    }
    return (totalSeconds / 60).coerceAtLeast(1)
}

// ── Rounds label (Russian plural) ─────────────────────────────────────────────

@Composable
private fun roundsLabel(count: Int): String {
    return when {
        count % 10 == 1 && count % 100 != 11 -> "$count ${stringResource(R.string.workout_round_1)}"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "$count ${stringResource(R.string.workout_rounds_2_4)}"
        else -> "$count ${stringResource(R.string.workout_rounds_5plus)}"
    }
}

// ── Rest format ───────────────────────────────────────────────────────────────

/** Unified time format: "45 сек", "5 мин", "1 мин 30 сек" */
private fun formatRest(seconds: Int): String = when {
    seconds >= 60 && seconds % 60 == 0 -> "${seconds / 60} мин"
    seconds >= 60 -> "${seconds / 60} мин ${seconds % 60} сек"
    else -> "$seconds сек"
}

/** Same as formatRest — single consistent format everywhere */
private fun formatRestRu(seconds: Int): String = formatRest(seconds)

/** Same as formatRest — single consistent format everywhere */
private fun formatRestMmSs(seconds: Int): String = formatRest(seconds)

// ── Entry params ──────────────────────────────────────────────────────────────

private fun formatPaceDetail(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')} на 500 м"
}

private fun entryParams(entry: ExerciseEntryDto): String {
    val parts = buildList {
        if (entry.intervals.isNotEmpty()) {
            val n = entry.intervals.size
            val dur = entry.intervals.firstOrNull()?.durationSeconds
            if (dur != null) add("$n × ${formatRest(dur)}") else add("$n инт.")
        } else {
            entry.durationSeconds?.let { add(formatRest(it)) }
            entry.distanceMeters?.let { m ->
                val km = m / 1000f
                add(if (km.toLong().toFloat() == km) "${km.toLong()} км" else "%.1f км".format(km))
            }
            entry.speedKmh?.let { spd ->
                val paceSec = (1800f / spd).toInt().coerceIn(60, 300)
                add(formatPaceDetail(paceSec))
            }
            entry.intensity?.let { lvl ->
                val label = when (lvl) { 1 -> "Легко"; 3 -> "Тяжело"; else -> "Средне" }
                add(label)
            }
            if (entry.reps != null && entry.weightKg != null) add("${entry.weightKg!!.toInt()} кг × ${entry.reps}")
            else entry.reps?.let { add("$it раз") }
        }
    }
    return parts.joinToString(" · ").ifEmpty { "—" }
}

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingSetDetailScreen(
    setId: String,
    onBack: () -> Unit,
    readOnly: Boolean = false,
    planTrainingId: String? = null,
    sessionRefreshTrigger: Long = 0L,
    onStartWorkout: ((setId: String, planTrainingId: String?) -> Unit)? = null,
    onViewProfile: ((userId: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val viewModel: TrainingSetDetailViewModel = viewModel(
        key = setId,
        factory = TrainingSetDetailViewModel.Factory(context)
    )

    val set by viewModel.set.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val exerciseNames by viewModel.exerciseNames.collectAsState()
    val exerciseImages by viewModel.exerciseImages.collectAsState()
    val firstExerciseImageUrl by viewModel.firstExerciseImageUrl.collectAsState()
    val isSaved by viewModel.isSaved.collectAsState()
    val isSaving by viewModel.isSaving.collectAsState()
    val exerciseDetailsMap by viewModel.exerciseDetailsMap.collectAsState()
    val muscleSvg by viewModel.muscleSvg.collectAsState()
    val muscleSvgLoading by viewModel.muscleSvgLoading.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val hasActiveSession by viewModel.hasActiveSession.collectAsState()
    val planContext by viewModel.planContext.collectAsState()
    val clientMusclePercentages by viewModel.clientMusclePercentages.collectAsState()
    val loadStatus by viewModel.loadStatus.collectAsState()
    val loadResult by viewModel.loadResult.collectAsState()

    LaunchedEffect(setId) { viewModel.loadSet(setId) }
    LaunchedEffect(sessionRefreshTrigger) {
        if (sessionRefreshTrigger > 0L) viewModel.checkActiveSession(setId)
    }
    LaunchedEffect(planTrainingId) {
        planTrainingId?.let { viewModel.loadPlanContext(it) }
    }

    val colors = LocalAppColors.current
    val accentColor = if (colors.isDark) Lime else LimeDark

    var isEditing by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showMuscleMap by remember { mutableStateOf(false) }

    val currentSet = set
    // Effective percentages: prefer server values, fall back to client-computed
    val effectiveMusclePercentages: Map<String, Float>? =
        currentSet?.musclePercentages?.takeIf { it.any { e -> e.value > 0f } }
            ?: clientMusclePercentages.takeIf { it.isNotEmpty() }
    if (showMuscleMap && currentSet != null && !effectiveMusclePercentages.isNullOrEmpty()) {
        com.purefit.app.ui.components.MuscleMapSheet(
            data = com.purefit.app.ui.components.MuscleMapData.Load(
                percentages = effectiveMusclePercentages,
                subtitle = currentSet.name ?: "",
                svg = muscleSvg
            ),
            onDismiss = { showMuscleMap = false }
        )
    }

    var showAddBlockSheet by remember { mutableStateOf(false) }
    var showEditSetSheet by remember { mutableStateOf(false) }
    var addEntryForBlock by remember { mutableStateOf<SetBlockDto?>(null) }
    var pickerExercise by remember { mutableStateOf<ExerciseDto?>(null) }

    data class SelectedExercise(val exerciseId: String, val entry: ExerciseEntryDto, val block: SetBlockDto)
    var selectedExercise by remember { mutableStateOf<SelectedExercise?>(null) }

    var editEntry by remember { mutableStateOf<Pair<SetBlockDto, ExerciseEntryDto>?>(null) }

    val editSetSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val addBlockSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pickerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val configSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editEntrySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Which rest rows are expanded in edit mode
    var editingRestEntryId by remember { mutableStateOf<String?>(null) }
    var editingRestBlockId by remember { mutableStateOf<String?>(null) }
    var editingRestAfterBlockId by remember { mutableStateOf<String?>(null) }

    // For undo delete
    var pendingDeleteBlock by remember { mutableStateOf<Pair<Int, SetBlockDto>?>(null) }

    when {
        isLoading && set == null -> {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            return
        }
        set == null -> {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Error, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(40.dp))
                    Text(stringResource(R.string.detail_failed_load), color = colors.textSecondary, fontSize = 14.sp)
                }
            }
            return
        }
    }

    val s = set!!
    val isOwner = !readOnly &&
        s.createdByUserId != null && s.createdByUserId.isNotBlank() &&
        currentUserId != null && s.createdByUserId == currentUserId
    val sortedBlocks = s.setBlocks.sortedBy { it.order }

    val localBlocks = remember { mutableStateListOf<SetBlockDto>() }
    LaunchedEffect(sortedBlocks) {
        localBlocks.clear()
        localBlocks.addAll(sortedBlocks)
    }

    fun deleteBlockWithUndo(block: SetBlockDto, index: Int) {
        localBlocks.removeAt(index)
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.workout_block_deleted, block.name ?: ""),
                actionLabel = context.getString(R.string.workout_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                localBlocks.add(index.coerceAtMost(localBlocks.size), block)
            } else {
                viewModel.deleteBlock(s.id, block.id)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0),
        bottomBar = {
            if (!isEditing && onStartWorkout != null) {
                val showSave = !isOwner && !readOnly
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSave) {
                        OutlinedButton(
                            onClick = { viewModel.forkSet(setId) },
                            enabled = !isSaving && !isSaved,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isSaved) Lime else colors.surfaceVariant)
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(color = Lime, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    if (isSaved) Icons.Default.Check else Icons.Default.BookmarkAdd,
                                    null, modifier = Modifier.size(18.dp),
                                    tint = if (isSaved) Lime else colors.onBackground
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isSaved) "Сохранено" else "Сохранить себе",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSaved) Lime else colors.onBackground
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { onStartWorkout.invoke(setId, planTrainingId) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Lime,
                            contentColor = Color(0xFF1A1A1A)
                        )
                    ) {
                        Icon(
                            if (hasActiveSession) Icons.Default.PlayCircle else Icons.Default.PlayArrow,
                            null, modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasActiveSession) stringResource(R.string.workout_continue)
                            else stringResource(R.string.workout_start),
                            fontSize = 15.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        containerColor = colors.screenBackground
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.screenBackground)
        ) {
            // ── Fixed top bar ────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0F0B26))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isEditing) {
                    // "Отменить" dark pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surface)
                            .clickable { isEditing = false }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            stringResource(R.string.workout_cancel_btn),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.onBackground
                        )
                    }
                    // Title in center
                    Text(
                        s.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        textAlign = TextAlign.Center
                    )
                    // "Готово" lime pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Lime)
                            .clickable {
                                isEditing = false
                                viewModel.onEditModeExited(setId)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            stringResource(R.string.workout_done_btn),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1A1A1A)
                        )
                    }
                } else {
                    // Back button
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = colors.onBackground, modifier = Modifier.size(22.dp))
                    }
                    // Title in center
                    Text(
                        s.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        textAlign = TextAlign.Center
                    )
                    // "Изменить" pill (owner only)
                    if (isOwner) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(colors.surface)
                                .clickable { isEditing = true }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(Icons.Default.Edit, null, tint = colors.onBackground, modifier = Modifier.size(14.dp))
                                Text(
                                    stringResource(R.string.workout_edit_btn),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.onBackground
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.size(40.dp))
                    }
                }
            }

            // ── Scrollable content ─────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = paddingValues.calculateBottomPadding())
            ) {
                // ── Hero image ─────────────────────────────────────────────────
                // s.imageUrl = workout photo (crop to fill); fallback = exercise GIF (fit, white bg)
                val workoutPhotoUrl = s.imageUrl?.takeIf { it.isNotBlank() }
                val gifFallbackUrl = firstExerciseImageUrl
                val heroIsPhoto = workoutPhotoUrl != null
                val heroUrl = workoutPhotoUrl ?: gifFallbackUrl
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(if (heroIsPhoto) Color(0xFF1F231B) else Color.White)
                ) {
                    if (heroUrl != null) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(heroUrl).crossfade(true).build(),
                            contentDescription = null,
                            contentScale = if (heroIsPhoto) ContentScale.Crop else ContentScale.Fit,
                            alignment = if (heroIsPhoto) Alignment.TopCenter else Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle gradient at top so back button and status bar stay readable
                        if (heroIsPhoto) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp)
                                    .align(Alignment.TopStart)
                                    .background(
                                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.35f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                // ── Title section ──────────────────────────────────────────────
                val minutes = computeEstimatedMinutes(sortedBlocks)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Name: Sofia Sans 50sp
                    Text(
                        s.name,
                        fontFamily = SofiaSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 50.sp,
                        lineHeight = (50 * 0.9f).sp,
                        color = colors.onBackground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Author row: avatar + name (clickable) + type · duration
                    val authorName = s.createdByUsername
                    if (!authorName.isNullOrBlank() || s.trainingType != null || minutes > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!authorName.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .clickable(
                                            enabled = s.createdByUserId != null,
                                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                            indication = null
                                        ) { s.createdByUserId?.let { onViewProfile?.invoke(it) } },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (!s.createdByAvatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = s.createdByAvatarUrl,
                                            contentDescription = authorName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(32.dp).clip(CircleShape)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.size(32.dp).clip(CircleShape).background(Lime.copy(0.25f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(authorName.firstOrNull()?.uppercase() ?: "?", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                                        }
                                    }
                                    Text(authorName, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                                }
                            }
                            val typePart = s.trainingType?.let { translateTrainingTypeDetail(it) }
                            val durationPart = if (minutes > 0) "$minutes мин" else null
                            val metaParts = listOfNotNull(typePart, durationPart)
                            if (metaParts.isNotEmpty()) {
                                if (!authorName.isNullOrBlank()) {
                                    Text("·", fontSize = 14.sp, color = colors.textSecondary)
                                }
                                Text(metaParts.joinToString(" · "), fontSize = 14.sp, color = colors.textSecondary)
                            }
                        }
                    }

                    planContext?.let { ctx ->
                        if (ctx.planName.isNotBlank()) {
                            Text(
                                "${ctx.planName}, ${stringResource(R.string.workout_plan_week, ctx.weekNumber, ctx.totalWeeks)}",
                                fontSize = 13.sp, color = colors.textSecondary
                            )
                        }
                    }

                    // Like / dislike / "Сделали N" row (for public workouts, non-editing)
                    if (!isEditing) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val canVote = !isOwner
                            val isLiked    = s.userVote == "Like"
                            val isDisliked = s.userVote == "Dislike"
                            val likedBg   = if (isLiked) Color(0xFFF2F4EC) else Color(0xFF1F231B)
                            val dislikedBg = if (isDisliked) Color(0xFFF2F4EC) else Color(0xFF1F231B)
                            val likedText  = if (isLiked) Color(0xFF1A1A1A) else Color.White
                            val dislikedText = if (isDisliked) Color(0xFF1A1A1A) else Color.White

                            // Like button
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(likedBg)
                                    .then(if (canVote) Modifier.clickable { viewModel.voteSet(setId, true) } else Modifier)
                                    .padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                                        null, tint = likedText, modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        if (s.likesCount > 0) formatLikeCount(s.likesCount) else "Нравится",
                                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = likedText
                                    )
                                }
                            }

                            // Dislike button (only if not own workout)
                            if (canVote) {
                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(dislikedBg)
                                        .clickable { viewModel.voteSet(setId, false) }
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            if (isDisliked) Icons.Default.ThumbDown else Icons.Outlined.ThumbDown,
                                            null, tint = dislikedText, modifier = Modifier.size(16.dp)
                                        )
                                        if (s.dislikesCount > 0) {
                                            Text(formatLikeCount(s.dislikesCount), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = dislikedText)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.weight(1f))

                            // "Сделали N"
                            if (s.uniqueUsersCount > 0) {
                                Text("Сделали ${formatLikeCount(s.uniqueUsersCount)}", fontSize = 13.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }

                // ── Blocks ─────────────────────────────────────────────────────
                if (isEditing && isOwner) {
                    // Edit mode: reorderable blocks
                    ReorderableColumn(
                        list = localBlocks,
                        onSettle = { from, to ->
                            localBlocks.add(to, localBlocks.removeAt(from))
                            viewModel.reorderBlocks(s.id, localBlocks.map { it.id })
                        },
                        modifier = Modifier.fillMaxWidth().wrapContentHeight()
                    ) { index, block, isDragging ->
                        key(block.id) {
                            val elevation by animateFloatAsState(if (isDragging) 8f else 0f, label = "blockElev")
                            Column(modifier = Modifier.graphicsLayer { shadowElevation = elevation }) {
                                WorkoutBlockEdit(
                                    block = block,
                                    exerciseNames = exerciseNames,
                                    exerciseImages = exerciseImages,
                                    dragHandleModifier = Modifier.draggableHandle(),
                                    editingRestEntryId = editingRestEntryId,
                                    editingRestBlockId = editingRestBlockId,
                                    onToggleRestEntry = { entryId ->
                                        editingRestEntryId = if (editingRestEntryId == entryId) null else entryId
                                    },
                                    onToggleRestBlock = { blockId ->
                                        editingRestBlockId = if (editingRestBlockId == blockId) null else blockId
                                    },
                                    onIncreaseSets = {
                                        val updated = block.copy(setsCount = block.setsCount + 1)
                                        val idx = localBlocks.indexOfFirst { it.id == block.id }
                                        if (idx >= 0) localBlocks[idx] = updated
                                        viewModel.updateBlock(s.id, block.id, block.name, block.setsCount + 1, block.restBetweenSetsSeconds, block.restAfterBlockSeconds) {}
                                    },
                                    onDecreaseSets = {
                                        if (block.setsCount > 1) {
                                            val updated = block.copy(setsCount = block.setsCount - 1)
                                            val idx = localBlocks.indexOfFirst { it.id == block.id }
                                            if (idx >= 0) localBlocks[idx] = updated
                                            viewModel.updateBlock(s.id, block.id, block.name, block.setsCount - 1, block.restBetweenSetsSeconds, block.restAfterBlockSeconds) {}
                                        }
                                    },
                                    onDeleteBlock = { deleteBlockWithUndo(block, index) },
                                    onDeleteEntry = { entryId -> viewModel.deleteEntry(s.id, block.id, entryId) },
                                    onAddEntry = { addEntryForBlock = block; viewModel.searchExercises("") },
                                    onExerciseClick = { exId ->
                                        val entry = block.exerciseEntries.find { it.exerciseId == exId }
                                        if (entry != null) selectedExercise = SelectedExercise(exId, entry, block)
                                    },
                                    onReorderEntries = { ids -> viewModel.reorderEntries(s.id, block.id, ids) },
                                    onIncreaseRestEntry = { entry ->
                                        val newRest = entry.restAfterCurrentEntrySeconds + 15
                                        viewModel.updateEntry(s.id, block.id, entry.id, entry.reps, entry.durationSeconds, entry.distanceMeters, entry.weightKg, entry.speedKmh, newRest) {}
                                    },
                                    onDecreaseRestEntry = { entry ->
                                        val newRest = (entry.restAfterCurrentEntrySeconds - 15).coerceAtLeast(0)
                                        viewModel.updateEntry(s.id, block.id, entry.id, entry.reps, entry.durationSeconds, entry.distanceMeters, entry.weightKg, entry.speedKmh, newRest) {}
                                    },
                                    onIncreaseRestBetween = {
                                        val newRest = block.restBetweenSetsSeconds + 15
                                        val idx = localBlocks.indexOfFirst { it.id == block.id }
                                        if (idx >= 0) localBlocks[idx] = block.copy(restBetweenSetsSeconds = newRest)
                                        viewModel.updateBlock(s.id, block.id, block.name, block.setsCount, newRest, block.restAfterBlockSeconds) {}
                                    },
                                    onDecreaseRestBetween = {
                                        val newRest = (block.restBetweenSetsSeconds - 15).coerceAtLeast(0)
                                        val idx = localBlocks.indexOfFirst { it.id == block.id }
                                        if (idx >= 0) localBlocks[idx] = block.copy(restBetweenSetsSeconds = newRest)
                                        viewModel.updateBlock(s.id, block.id, block.name, block.setsCount, newRest, block.restAfterBlockSeconds) {}
                                    }
                                )
                                // Between blocks: restAfterBlock editable
                                if (index < localBlocks.size - 1) {
                                    val isExpandedAfter = editingRestAfterBlockId == block.id
                                    RestAfterBlockRowEdit(
                                        restSeconds = block.restAfterBlockSeconds,
                                        isExpanded = isExpandedAfter,
                                        onToggle = {
                                            editingRestAfterBlockId = if (isExpandedAfter) null else block.id
                                        },
                                        onIncrease = {
                                            val newRest = block.restAfterBlockSeconds + 15
                                            val idx = localBlocks.indexOfFirst { it.id == block.id }
                                            if (idx >= 0) localBlocks[idx] = block.copy(restAfterBlockSeconds = newRest)
                                            viewModel.updateBlock(s.id, block.id, block.name, block.setsCount, block.restBetweenSetsSeconds, newRest) {}
                                        },
                                        onDecrease = {
                                            val newRest = (block.restAfterBlockSeconds - 15).coerceAtLeast(0)
                                            val idx = localBlocks.indexOfFirst { it.id == block.id }
                                            if (idx >= 0) localBlocks[idx] = block.copy(restAfterBlockSeconds = newRest)
                                            viewModel.updateBlock(s.id, block.id, block.name, block.setsCount, block.restBetweenSetsSeconds, newRest) {}
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // "+ Новый блок" button
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceVariant)
                            .clickable { showAddBlockSheet = true }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Add, null, tint = accentColor, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.workout_new_block), color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    // View mode
                    localBlocks.forEachIndexed { index, block ->
                        WorkoutBlockView(
                            block = block,
                            exerciseNames = exerciseNames,
                            exerciseImages = exerciseImages,
                            onExerciseClick = { exId ->
                                val entry = block.exerciseEntries.find { it.exerciseId == exId }
                                if (entry != null) selectedExercise = SelectedExercise(exId, entry, block)
                            }
                        )
                        // Between blocks: restAfterBlock label
                        if (index < localBlocks.size - 1 && block.restAfterBlockSeconds > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Timer, null, tint = colors.textSecondary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "${stringResource(R.string.workout_rest_next_block)} ${formatRest(block.restAfterBlockSeconds)}",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // ── AI Workout Load card (view mode only) ──────────────────
                    val hasExercises = s.setBlocks.any { it.exerciseEntries.isNotEmpty() }
                    if (hasExercises && !isEditing) {
                        WorkoutLoadCard(
                            status = loadStatus,
                            result = loadResult,
                            onRetry = { viewModel.retryLoad() },
                            onExpand = { showMuscleMap = true },
                            colors = colors,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                }

                // Extra spacer so last content clears the bottom bar
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // ── Sheets ────────────────────────────────────────────────────────────────

    selectedExercise?.let { sel ->
        WorkoutExerciseSheet(
            exerciseId = sel.exerciseId,
            entry = sel.entry,
            block = sel.block,
            onDismiss = { selectedExercise = null },
            onSave = { reps, weight, duration, rest, intervals ->
                viewModel.updateEntry(s.id, sel.block.id, sel.entry.id, reps, duration, null, weight, null, rest, intervals) {
                    selectedExercise = null
                }
            }
        )
    }

    editEntry?.let { (block, entry) ->
        ModalBottomSheet(
            onDismissRequest = { editEntry = null },
            sheetState = editEntrySheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            EditEntrySheetContent(
                entry = entry,
                exerciseDetails = exerciseDetailsMap[entry.exerciseId],
                exerciseName = exerciseNames[entry.exerciseId] ?: "",
                exerciseImageUrl = exerciseImages[entry.exerciseId],
                onConfirm = { _, reps, duration, distance, weight, speed, intensity, rest ->
                    viewModel.updateEntry(s.id, block.id, entry.id, reps, duration, distance, weight, speed, rest, intensity = intensity) {
                        scope.launch { editEntrySheetState.hide() }.invokeOnCompletion { editEntry = null }
                    }
                },
                onDismiss = { scope.launch { editEntrySheetState.hide() }.invokeOnCompletion { editEntry = null } }
            )
        }
    }

    if (showEditSetSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEditSetSheet = false },
            sheetState = editSetSheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            EditSetSheetContent(
                set = s,
                onConfirm = { name, desc, imgUrl, accessType, trainingType, bodyPartFocus ->
                    viewModel.updateSet(s.id, name, desc, imgUrl, accessType, trainingType, bodyPartFocus) {
                        scope.launch { editSetSheetState.hide() }.invokeOnCompletion { showEditSetSheet = false }
                    }
                },
                onDismiss = { scope.launch { editSetSheetState.hide() }.invokeOnCompletion { showEditSetSheet = false } }
            )
        }
    }

    if (showAddBlockSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddBlockSheet = false },
            sheetState = addBlockSheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            AddBlockSheetContent(
                onConfirm = { name, setsCount, restBetweenSets, restAfterBlock ->
                    viewModel.addBlock(s.id, name, setsCount, restBetweenSets, restAfterBlock) {
                        scope.launch { addBlockSheetState.hide() }.invokeOnCompletion { showAddBlockSheet = false }
                    }
                },
                onDismiss = { scope.launch { addBlockSheetState.hide() }.invokeOnCompletion { showAddBlockSheet = false } }
            )
        }
    }

    if (addEntryForBlock != null && pickerExercise == null) {
        val pickerResults by viewModel.pickerResults.collectAsState()
        val pickerLoading by viewModel.pickerLoading.collectAsState()
        ModalBottomSheet(
            onDismissRequest = { addEntryForBlock = null },
            sheetState = pickerSheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            ExercisePickerContent(
                results = pickerResults,
                isLoading = pickerLoading,
                onSearch = { viewModel.searchExercises(it) },
                onSelect = { ex -> pickerExercise = ex },
                onDismiss = { scope.launch { pickerSheetState.hide() }.invokeOnCompletion { addEntryForBlock = null } }
            )
        }
    }

    if (addEntryForBlock != null && pickerExercise != null) {
        val block = addEntryForBlock!!
        val exercise = pickerExercise!!
        ModalBottomSheet(
            onDismissRequest = { pickerExercise = null },
            sheetState = configSheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            EntryConfigContent(
                exercise = exercise,
                onConfirm = { exerciseTypeId, reps, duration, distance, weight, speed, intensity, rest ->
                    viewModel.addEntry(s.id, block.id, exercise.id, exerciseTypeId, reps, duration, distance, weight, speed, rest, intensity = intensity) {
                        scope.launch { configSheetState.hide() }.invokeOnCompletion {
                            pickerExercise = null
                            addEntryForBlock = null
                        }
                    }
                },
                onDismiss = { scope.launch { configSheetState.hide() }.invokeOnCompletion { pickerExercise = null } }
            )
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun translateTrainingTypeDetail(type: String): String = when (type) {
    "Strength"    -> "Сила"
    "Hypertrophy" -> "Гипертрофия"
    "Cardio"      -> "Кардио"
    "Mobility"    -> "Мобильность"
    "FullBody"    -> "Всё тело"
    "Push"        -> "Толчок"
    "Pull"        -> "Тяга"
    else          -> type
}

private fun formatLikeCount(n: Int): String = when {
    n >= 10_000 -> "${n / 1000}к"
    n >= 1_000  -> "${n / 1000}.${(n % 1000) / 100}к"
    else        -> n.toString()
}

// ── WorkoutBlockView (read-only) ──────────────────────────────────────────────

@Composable
private fun WorkoutBlockView(
    block: SetBlockDto,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    onExerciseClick: (String) -> Unit
) {
    val colors = LocalAppColors.current
    val sortedEntries = block.exerciseEntries.sortedBy { it.order }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                block.name?.takeIf { it.isNotBlank() } ?: "Блок ${block.order}",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                roundsLabel(block.setsCount),
                fontFamily = SofiaSansFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                lineHeight = 24.sp,
                color = colors.textSecondary
            )
        }
        Spacer(Modifier.height(12.dp))

        // Exercise rows
        sortedEntries.forEachIndexed { i, entry ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onExerciseClick(entry.exerciseId) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Thumbnail 64dp
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    val imgUrl = exerciseImages[entry.exerciseId]
                    if (!imgUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current).data(imgUrl).crossfade(true).build(),
                            contentDescription = exerciseNames[entry.exerciseId],
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.ic_exercise_placeholder),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                // Name + params
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        exerciseNames[entry.exerciseId] ?: "...",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        entryParams(entry),
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                }
                Icon(
                    Icons.Default.ChevronRight,
                    null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            // Rest between exercises (not after last)
            if (i < sortedEntries.size - 1 && entry.restAfterCurrentEntrySeconds > 0) {
                RestRowView(entry.restAfterCurrentEntrySeconds)
            }
        }

        // Rest between rounds
        if (block.restBetweenSetsSeconds > 0) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Default.Timer, null, tint = Color(0xFFA5AB99), modifier = Modifier.size(12.dp))
                Text(
                    "Отдых между кругами ${formatRestMmSs(block.restBetweenSetsSeconds)}",
                    fontSize = 12.sp,
                    color = Color(0xFFA5AB99)
                )
            }
        }
    }
}

// ── RestRowView ───────────────────────────────────────────────────────────────

@Composable
private fun RestRowView(seconds: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Timer, null, tint = Color(0xFFA5AB99), modifier = Modifier.size(11.dp))
        Spacer(Modifier.width(4.dp))
        Text("Отдых ${formatRestRu(seconds)}", fontSize = 12.sp, color = Color(0xFFA5AB99))
    }
}

// ── WorkoutBlockEdit ──────────────────────────────────────────────────────────

@Composable
private fun WorkoutBlockEdit(
    block: SetBlockDto,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    dragHandleModifier: Modifier,
    editingRestEntryId: String?,
    editingRestBlockId: String?,
    onToggleRestEntry: (String) -> Unit,
    onToggleRestBlock: (String) -> Unit,
    onIncreaseSets: () -> Unit,
    onDecreaseSets: () -> Unit,
    onDeleteBlock: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAddEntry: () -> Unit,
    onExerciseClick: (String) -> Unit,
    onReorderEntries: (List<String>) -> Unit,
    onIncreaseRestEntry: (ExerciseEntryDto) -> Unit,
    onDecreaseRestEntry: (ExerciseEntryDto) -> Unit,
    onIncreaseRestBetween: () -> Unit,
    onDecreaseRestBetween: () -> Unit
) {
    val colors = LocalAppColors.current
    val accentColor = if (colors.isDark) Lime else LimeDark
    val sortedEntries = block.exerciseEntries.sortedBy { it.order }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp)
    ) {
        // Block header: drag handle + name + delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Default.DragHandle,
                "Drag block",
                tint = colors.textSecondary,
                modifier = dragHandleModifier.size(22.dp)
            )
            Text(
                block.name?.takeIf { it.isNotBlank() } ?: "Блок ${block.order}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onDeleteBlock, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.DeleteOutline, null, tint = Error, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(10.dp))

        // Stepper for setsCount
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onDecreaseSets() },
                contentAlignment = Alignment.Center
            ) {
                Text("−", fontSize = 22.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
            Text(
                roundsLabel(block.setsCount),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onIncreaseSets() },
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontSize = 22.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Reorderable exercise entries
        val localEntries = remember(sortedEntries) { mutableStateListOf(*sortedEntries.toTypedArray()) }
        ReorderableColumn(
            list = localEntries,
            onSettle = { from, to ->
                localEntries.add(to, localEntries.removeAt(from))
                onReorderEntries(localEntries.map { it.id })
            },
            modifier = Modifier.fillMaxWidth().wrapContentHeight()
        ) { idx, entry, entryDragging ->
            key(entry.id) {
                val entryElev by animateFloatAsState(if (entryDragging) 6f else 0f, label = "entryElev")
                Column(modifier = Modifier.graphicsLayer { shadowElevation = entryElev }) {
                    // Exercise row in edit mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.DragHandle,
                            "Drag",
                            tint = colors.textSecondary,
                            modifier = Modifier.draggableHandle().size(18.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.card),
                            contentAlignment = Alignment.Center
                        ) {
                            val imgUrl = exerciseImages[entry.exerciseId]
                            if (!imgUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current).data(imgUrl).crossfade(true).build(),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.ic_exercise_placeholder),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                exerciseNames[entry.exerciseId] ?: "...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                entryParams(entry),
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(entry.id) },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.card),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("−", fontSize = 18.sp, color = Error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Rest after entry (not after last)
                    if (idx < localEntries.size - 1) {
                        val isExp = editingRestEntryId == entry.id
                        RestRowEdit(
                            restSeconds = entry.restAfterCurrentEntrySeconds,
                            isExpanded = isExp,
                            onToggle = { onToggleRestEntry(entry.id) },
                            onIncrease = { onIncreaseRestEntry(entry) },
                            onDecrease = { onDecreaseRestEntry(entry) }
                        )
                    }
                }
            }
        }

        // "+ Упражнение" button
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onAddEntry() }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                stringResource(R.string.workout_add_exercise_btn),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }

        // Rest between rounds (editable)
        HorizontalDivider(color = colors.divider, thickness = 0.5.dp)
        val isRestBetweenExpanded = editingRestBlockId == block.id
        RestRowEdit(
            restSeconds = block.restBetweenSetsSeconds,
            isExpanded = isRestBetweenExpanded,
            label = stringResource(R.string.workout_rest_between_rounds),
            onToggle = { onToggleRestBlock(block.id) },
            onIncrease = onIncreaseRestBetween,
            onDecrease = onDecreaseRestBetween
        )
    }
}

// ── RestRowEdit ───────────────────────────────────────────────────────────────

@Composable
private fun RestRowEdit(
    restSeconds: Int,
    isExpanded: Boolean,
    label: String = "Отдых",
    onToggle: () -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit
) {
    val colors = LocalAppColors.current
    val accentColor = if (colors.isDark) Lime else LimeDark
    if (isExpanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onDecrease() },
                contentAlignment = Alignment.Center
            ) {
                Text("−", fontSize = 18.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Text(
                formatRest(restSeconds),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.widthIn(min = 60.dp),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onIncrease() },
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontSize = 18.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, null, tint = colors.textHint, modifier = Modifier.size(14.dp))
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Timer, null, tint = colors.textSecondary, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "$label ${formatRest(restSeconds)}",
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.Edit, null, tint = accentColor, modifier = Modifier.size(14.dp))
        }
    }
}

// ── RestAfterBlockRowEdit (between blocks) ────────────────────────────────────

@Composable
private fun RestAfterBlockRowEdit(
    restSeconds: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit
) {
    val colors = LocalAppColors.current
    val accentColor = if (colors.isDark) Lime else LimeDark
    if (isExpanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onDecrease() },
                contentAlignment = Alignment.Center
            ) {
                Text("−", fontSize = 18.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(16.dp))
            Text(
                formatRest(restSeconds),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.widthIn(min = 60.dp),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .clickable { onIncrease() },
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontSize = 18.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onToggle, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, null, tint = colors.textHint, modifier = Modifier.size(14.dp))
            }
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceVariant.copy(alpha = 0.6f))
                .clickable(onClick = onToggle)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Default.Timer, null, tint = colors.textSecondary, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                "${stringResource(R.string.workout_rest_next_block)} ${formatRest(restSeconds)}",
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            Icon(Icons.Default.Edit, null, tint = accentColor, modifier = Modifier.size(14.dp))
        }
    }
}

// ── Add block sheet ───────────────────────────────────────────────────────────

@Composable
private fun AddBlockSheetContent(
    onConfirm: (name: String?, setsCount: Int, restBetweenSets: Int, restAfterBlock: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf("") }
    var setsCount by remember { mutableStateOf("3") }
    var restBetweenSets by remember { mutableStateOf("90") }
    var restAfterBlock by remember { mutableStateOf("120") }

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Text(stringResource(R.string.detail_new_block), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.detail_block_config), fontSize = 13.sp, color = colors.textSecondary)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.detail_block_name), color = colors.textSecondary) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(value = setsCount, onValueChange = { setsCount = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.detail_sets_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
            OutlinedTextField(value = restBetweenSets, onValueChange = { restBetweenSets = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.detail_rest_set), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = restAfterBlock, onValueChange = { restAfterBlock = it.filter { c -> c.isDigit() } }, label = { Text(stringResource(R.string.detail_rest_block), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary), border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)) {
                Text(stringResource(R.string.common_cancel))
            }
            Button(
                onClick = { onConfirm(name.takeIf { it.isNotBlank() }, setsCount.toIntOrNull() ?: 3, restBetweenSets.toIntOrNull() ?: 90, restAfterBlock.toIntOrNull() ?: 120) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A))
            ) {
                Text(stringResource(R.string.detail_add_button), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Exercise picker ───────────────────────────────────────────────────────────

@Composable
private fun ExercisePickerContent(
    results: List<ExerciseDto>,
    isLoading: Boolean,
    onSearch: (String) -> Unit,
    onSelect: (ExerciseDto) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf("") }

    Column(modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).heightIn(max = 580.dp)) {
        Text(stringResource(R.string.detail_pick_exercise), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it; onSearch(it) },
            placeholder = { Text(stringResource(R.string.detail_search_exercises), color = colors.textSecondary, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp)) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { query = ""; onSearch("") }) {
                        Icon(Icons.Default.Close, null, tint = colors.textSecondary, modifier = Modifier.size(15.dp))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Lime.copy(alpha = 0.5f),
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = colors.surfaceVariant,
                unfocusedContainerColor = colors.surfaceVariant,
                focusedTextColor = colors.onBackground,
                unfocusedTextColor = colors.onBackground,
                cursorColor = Lime
            )
        )
        Spacer(Modifier.height(12.dp))
        when {
            isLoading -> Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            results.isEmpty() -> Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.SearchOff, null, tint = colors.textSecondary, modifier = Modifier.size(32.dp))
                    Text(stringResource(R.string.detail_no_exercises_found), color = colors.textSecondary, fontSize = 13.sp)
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceVariant)
                            .clickable { onSelect(ex) }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(colors.card)) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current).data(ex.gifUrl).crossfade(true).build(),
                                contentDescription = ex.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(ex.name, fontSize = 14.sp, color = colors.onBackground, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ex.bodyParts.joinToString(", "), fontSize = 11.sp, color = colors.textSecondary, maxLines = 1)
                        }
                        Box(
                            modifier = Modifier.size(30.dp).clip(CircleShape).background(Lime.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, null, tint = Lime, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

// ── Entry config (new entry) ──────────────────────────────────────────────────

@Composable
private fun EntryConfigContent(
    exercise: ExerciseDto,
    onConfirm: (exerciseTypeId: String, reps: Int?, durationSeconds: Int?, distanceMeters: Float?, weightKg: Float?, speedKmh: Float?, intensity: Int?, restSeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val types = exercise.exerciseTypes
    val allowsWeight = exercise.allowsWeight
    var selectedTypeIndex by remember { mutableIntStateOf(0) }
    var reps by remember { mutableStateOf("12") }
    var duration by remember { mutableStateOf("30") }
    var distance by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var pace by remember { mutableStateOf("120") }
    var rest by remember { mutableStateOf("60") }
    var intensityLvl by remember { mutableIntStateOf(2) }
    val selectedType = types.getOrNull(selectedTypeIndex)
    val category = selectedType?.measureCategory ?: ""

    EntryFields(
        title = exercise.name,
        subtitle = exercise.bodyParts.joinToString(", "),
        imageUrl = exercise.gifUrl,
        types = types,
        allowsWeight = allowsWeight,
        selectedTypeIndex = selectedTypeIndex,
        onTypeSelect = { selectedTypeIndex = it },
        reps = reps, onReps = { reps = it },
        duration = duration, onDuration = { duration = it },
        distance = distance, onDistance = { distance = it },
        weight = weight, onWeight = { weight = it },
        pace = pace, onPace = { pace = it },
        rest = rest, onRest = { rest = it },
        intensity = intensityLvl, onIntensity = { intensityLvl = it },
        confirmLabel = stringResource(R.string.detail_add_button),
        onConfirm = {
            if (selectedType == null) return@EntryFields
            val paceSecs = pace.toIntOrNull()?.coerceIn(60, 300) ?: 120
            val spdKmh = if (category == "DistanceBased") 1800f / paceSecs else null
            val intentVal = if (category == "DurationOnly") intensityLvl else null
            onConfirm(
                selectedType.id,
                if (category == "RepsBased") reps.toIntOrNull() ?: 12 else null,
                if (category != "RepsBased") duration.toIntOrNull() else null,
                if (category == "DistanceBased") distance.toFloatOrNull() else null,
                if (allowsWeight) weight.toFloatOrNull() else null,
                spdKmh,
                intentVal,
                rest.toIntOrNull() ?: 60
            )
        },
        onDismiss = onDismiss
    )
}

// ── Edit entry (existing entry) ───────────────────────────────────────────────

@Composable
private fun EditEntrySheetContent(
    entry: ExerciseEntryDto,
    exerciseDetails: ExerciseDetailsDto?,
    exerciseName: String,
    exerciseImageUrl: String?,
    onConfirm: (exerciseTypeId: String, reps: Int?, durationSeconds: Int?, distanceMeters: Float?, weightKg: Float?, speedKmh: Float?, intensity: Int?, restSeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val types = exerciseDetails?.exerciseTypes ?: emptyList()
    val allowsWeight = exerciseDetails?.allowsWeight ?: true
    val bodyParts = exerciseDetails?.bodyParts?.joinToString(", ") ?: ""
    val initialTypeIndex = types.indexOfFirst { it.id == entry.exerciseTypeId }.coerceAtLeast(0)
    var selectedTypeIndex by remember { mutableIntStateOf(initialTypeIndex) }
    var reps by remember { mutableStateOf(entry.reps?.toString() ?: "12") }
    var duration by remember { mutableStateOf(entry.durationSeconds?.toString() ?: "") }
    var distance by remember { mutableStateOf(entry.distanceMeters?.toString() ?: "") }
    var weight by remember { mutableStateOf(entry.weightKg?.toString() ?: "") }
    // Convert stored speedKmh → paceSecsPer500 for display; save back as speedKmh
    val loadedPace = if ((entry.speedKmh ?: 0f) > 0f) (1800f / entry.speedKmh!!).toInt().coerceIn(60, 300) else 120
    var pace by remember { mutableStateOf(loadedPace.toString()) }
    var rest by remember { mutableStateOf(entry.restAfterCurrentEntrySeconds.toString()) }
    var intensityLvl by remember { mutableIntStateOf(entry.intensity ?: 2) }
    val selectedType = types.getOrNull(selectedTypeIndex)
    val initialCardioMode = when {
        entry.distanceMeters != null && entry.speedKmh != null && entry.durationSeconds == null -> CardioMode.DISTANCE_SPEED
        entry.speedKmh != null && entry.durationSeconds != null -> CardioMode.TIME_SPEED
        else -> CardioMode.TIME_DISTANCE
    }

    EntryFields(
        title = exerciseName.ifBlank { stringResource(R.string.detail_edit_entry) },
        subtitle = bodyParts,
        imageUrl = exerciseImageUrl,
        types = types,
        allowsWeight = allowsWeight,
        selectedTypeIndex = selectedTypeIndex,
        onTypeSelect = { selectedTypeIndex = it },
        reps = reps, onReps = { reps = it },
        duration = duration, onDuration = { duration = it },
        distance = distance, onDistance = { distance = it },
        weight = weight, onWeight = { weight = it },
        pace = pace, onPace = { pace = it },
        rest = rest, onRest = { rest = it },
        intensity = intensityLvl, onIntensity = { intensityLvl = it },
        confirmLabel = stringResource(R.string.detail_save_button),
        onConfirm = {
            val category = selectedType?.measureCategory ?: ""
            val paceSecs = pace.toIntOrNull()?.coerceIn(60, 300) ?: 120
            val spdKmh = if (category == "DistanceBased") 1800f / paceSecs else null
            val intentVal = if (category == "DurationOnly") intensityLvl else null
            onConfirm(
                selectedType?.id ?: entry.exerciseTypeId,
                if (category == "RepsBased") reps.toIntOrNull() ?: 12 else null,
                if (category != "RepsBased") duration.toIntOrNull() else null,
                if (category == "DistanceBased") distance.toFloatOrNull() else null,
                if (allowsWeight) weight.toFloatOrNull() else null,
                spdKmh,
                intentVal,
                rest.toIntOrNull() ?: 60
            )
        },
        onDismiss = onDismiss,
        initialCardioMode = initialCardioMode
    )
}

// ── Shared entry fields ───────────────────────────────────────────────────────

// ── Cardio mode (two-of-three) ────────────────────────────────────────────────

private enum class CardioMode { TIME_DISTANCE, TIME_SPEED, DISTANCE_SPEED }

private fun formatPaceStr(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')} на 500 м"
}

/** Returns the computed 3rd value as a display string, or null if any input is missing/zero.
 *  `pace` is seconds-per-500m as a string. */
private fun computeCardioThird(mode: CardioMode, duration: String, distance: String, pace: String): String? =
    when (mode) {
        CardioMode.TIME_DISTANCE -> {
            val sec = duration.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val distMeters = (distance.toFloatOrNull()?.takeIf { it > 0 } ?: return null)
            val paceComputed = (sec.toFloat() * 500f / distMeters).toInt().coerceIn(60, 300)
            "Темп выходит: ${formatPaceStr(paceComputed)}"
        }
        CardioMode.TIME_SPEED -> {
            val sec = duration.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val paceSecs = pace.toIntOrNull()?.takeIf { it in 60..300 } ?: return null
            val km = sec.toFloat() / paceSecs * 500f / 1000f
            "Дистанция выходит: %.2f км".format(km)
        }
        CardioMode.DISTANCE_SPEED -> {
            val distMeters = (distance.toFloatOrNull()?.takeIf { it > 0 } ?: return null)
            val paceSecs = pace.toIntOrNull()?.takeIf { it in 60..300 } ?: return null
            val sec = (distMeters / 500f * paceSecs).toInt()
            "Время выходит: %d:%02d".format(sec / 60, sec % 60)
        }
    }

/** Returns a hint string for the missing value, or null when both values are present. */
private fun cardioHint(mode: CardioMode, duration: String, distance: String, pace: String): String? =
    when (mode) {
        CardioMode.TIME_DISTANCE -> when {
            duration.toIntOrNull().let { it == null || it <= 0 } -> "Укажи время"
            distance.toFloatOrNull().let { it == null || it <= 0 } -> "Укажи дистанцию"
            else -> null
        }
        CardioMode.TIME_SPEED -> when {
            duration.toIntOrNull().let { it == null || it <= 0 } -> "Укажи время"
            pace.toIntOrNull().let { it == null || it !in 60..300 } -> "Укажи темп"
            else -> null
        }
        CardioMode.DISTANCE_SPEED -> when {
            distance.toFloatOrNull().let { it == null || it <= 0 } -> "Укажи дистанцию"
            pace.toIntOrNull().let { it == null || it !in 60..300 } -> "Укажи темп"
            else -> null
        }
    }

@Composable
private fun EntryFields(
    title: String,
    subtitle: String,
    imageUrl: String?,
    types: List<ExerciseTypeDto>,
    allowsWeight: Boolean,
    selectedTypeIndex: Int,
    onTypeSelect: (Int) -> Unit,
    reps: String, onReps: (String) -> Unit,
    duration: String, onDuration: (String) -> Unit,
    distance: String, onDistance: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit,
    pace: String, onPace: (String) -> Unit,
    rest: String, onRest: (String) -> Unit,
    intensity: Int = 2,
    onIntensity: (Int) -> Unit = {},
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    initialCardioMode: CardioMode = CardioMode.TIME_DISTANCE
) {
    val colors = LocalAppColors.current
    val selectedType = types.getOrNull(selectedTypeIndex)
    val category = selectedType?.measureCategory ?: ""
    var cardioMode by remember(initialCardioMode) { mutableStateOf(initialCardioMode) }
    val intensityLevel = intensity
    val cardioCanSave = if (category == "DistanceBased") when (cardioMode) {
        CardioMode.TIME_DISTANCE -> duration.toIntOrNull().let { it != null && it > 0 } && distance.toFloatOrNull().let { it != null && it > 0 }
        CardioMode.TIME_SPEED    -> duration.toIntOrNull().let { it != null && it > 0 } && pace.toIntOrNull().let { it != null && it in 60..300 }
        CardioMode.DISTANCE_SPEED -> distance.toFloatOrNull().let { it != null && it > 0 } && pace.toIntOrNull().let { it != null && it in 60..300 }
    } else true

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant)) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(true).build(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
            }
        }
        if (types.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(3.dp)
            ) {
                types.forEachIndexed { index, type ->
                    val selected = selectedTypeIndex == index
                    val bgColor by animateColorAsState(if (selected) colors.card else Color.Transparent, tween(180), label = "type$index")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bgColor)
                            .clickable { onTypeSelect(index) }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            type.name,
                            color = if (selected) colors.onBackground else colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        when (category) {
            "RepsBased" -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = reps,
                    onValueChange = { onReps(it.filter { c -> c.isDigit() }) },
                    label = { Text(stringResource(R.string.detail_reps_label), color = colors.textSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = sheetFieldColors()
                )
                if (allowsWeight) OutlinedTextField(
                    value = weight,
                    onValueChange = { onWeight(it.filter { c -> c.isDigit() || c == '.' }) },
                    label = { Text(stringResource(R.string.detail_weight_label), color = colors.textSecondary) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = sheetFieldColors()
                )
            }
            "DurationOnly" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { onDuration(it.filter { c -> c.isDigit() }) },
                        label = { Text(stringResource(R.string.detail_duration_label), color = colors.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetFieldColors()
                    )
                    if (allowsWeight) OutlinedTextField(
                        value = weight,
                        onValueChange = { onWeight(it.filter { c -> c.isDigit() || c == '.' }) },
                        label = { Text(stringResource(R.string.detail_weight_label), color = colors.textSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetFieldColors()
                    )
                }
                // Intensity selector for DurationOnly cardio
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant)
                        .padding(3.dp)
                ) {
                    listOf(1 to "Легко", 2 to "Средне", 3 to "Тяжело").forEach { (level, label) ->
                        val selected = intensityLevel == level
                        val bgColor by animateColorAsState(if (selected) colors.card else Color.Transparent, tween(180), label = "int$level")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .clickable { onIntensity(level) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.onBackground else colors.textSecondary)
                        }
                    }
                }
            }
            "DistanceBased" -> {
                // Pair mode switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant)
                        .padding(3.dp)
                ) {
                    listOf(
                        CardioMode.TIME_DISTANCE to "Время + км",
                        CardioMode.TIME_SPEED    to "Время + темп",
                        CardioMode.DISTANCE_SPEED to "Км + темп"
                    ).forEach { (mode, label) ->
                        val selected = cardioMode == mode
                        val bgColor by animateColorAsState(if (selected) colors.card else Color.Transparent, tween(180), label = "cm${mode.name}")
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgColor)
                                .clickable {
                                    when (mode) {
                                        CardioMode.TIME_DISTANCE  -> onPace("120")
                                        CardioMode.TIME_SPEED     -> onDistance("")
                                        CardioMode.DISTANCE_SPEED -> onDuration("")
                                    }
                                    cardioMode = mode
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.onBackground else colors.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (cardioMode != CardioMode.DISTANCE_SPEED) {
                        OutlinedTextField(
                            value = duration,
                            onValueChange = { onDuration(it.filter { c -> c.isDigit() }) },
                            label = { Text("Время (сек)", color = colors.textSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = sheetFieldColors()
                        )
                    }
                    if (cardioMode != CardioMode.TIME_SPEED) {
                        OutlinedTextField(
                            value = distance,
                            onValueChange = { onDistance(it.filter { c -> c.isDigit() || c == '.' }) },
                            label = { Text("Дистанция (м)", color = colors.textSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = sheetFieldColors()
                        )
                    }
                    if (cardioMode != CardioMode.TIME_DISTANCE) {
                        OutlinedTextField(
                            value = pace,
                            onValueChange = { onPace(it.filter { c -> c.isDigit() }) },
                            label = { Text("Темп, 500 м (сек)", color = colors.textSecondary) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = sheetFieldColors()
                        )
                    }
                }
                val computedText = computeCardioThird(cardioMode, duration, distance, pace)
                val hintText = if (computedText == null) cardioHint(cardioMode, duration, distance, pace) else null
                if (computedText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(computedText, fontSize = 13.sp, color = colors.textSecondary)
                } else if (hintText != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(hintText, fontSize = 13.sp, color = Error)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = rest,
            onValueChange = { onRest(it.filter { c -> c.isDigit() }) },
            label = { Text(stringResource(R.string.detail_rest_label), color = colors.textSecondary) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = sheetFieldColors()
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)
            ) { Text(stringResource(R.string.common_cancel)) }
            Button(
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A)),
                enabled = (selectedType != null || types.isEmpty()) && cardioCanSave
            ) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Edit set sheet ────────────────────────────────────────────────────────────

private val trainingTypeOptions = listOf("FullBody", "Push", "Pull", "Strength", "Hypertrophy", "Cardio", "Mobility")
private val bodyPartFocusOptions = listOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core")

@Composable
private fun EditSetSheetContent(
    set: TrainingSetDto,
    onConfirm: (name: String, desc: String?, imageUrl: String?, accessType: String, trainingType: String?, bodyPartFocus: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf(set.name) }
    var description by remember { mutableStateOf(set.description ?: "") }
    var imageUrl by remember { mutableStateOf(set.imageUrl ?: "") }
    var selectedType by remember { mutableStateOf(set.trainingType) }
    var selectedFocus by remember { mutableStateOf(set.bodyPartFocus) }
    var isPublic by remember { mutableStateOf(set.setAccessType == "Public") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Lime.copy(alpha = 0.6f),
        unfocusedBorderColor = colors.surfaceVariant,
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedTextColor = colors.onBackground,
        unfocusedTextColor = colors.onBackground,
        cursorColor = Lime
    )

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Text(stringResource(R.string.detail_edit_workout), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.sets_name_label), color = colors.textHint) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(stringResource(R.string.sets_description_label), color = colors.textHint) }, maxLines = 3, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text(stringResource(R.string.sets_image_url_label), color = colors.textHint) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = fieldColors)
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.sets_training_type_label), fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(trainingTypeOptions, key = { it }) { type ->
                val sel = selectedType == type
                val bg by animateColorAsState(if (sel) Lime else colors.surfaceVariant, tween(160), label = "")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .clickable { selectedType = if (sel) null else type }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(type, fontSize = 12.sp, color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.sets_body_focus_label), fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(bodyPartFocusOptions, key = { it }) { focus ->
                val sel = selectedFocus == focus
                val bg by animateColorAsState(if (sel) Lime else colors.surfaceVariant, tween(160), label = "")
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .clickable { selectedFocus = if (sel) null else focus }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(focus, fontSize = 12.sp, color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.sets_make_public), fontSize = 14.sp, color = colors.onBackground, modifier = Modifier.weight(1f))
            Switch(
                checked = isPublic,
                onCheckedChange = { isPublic = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF1A1A1A),
                    checkedTrackColor = Lime,
                    uncheckedThumbColor = colors.textHint,
                    uncheckedTrackColor = colors.surfaceVariant
                )
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)
            ) { Text(stringResource(R.string.common_cancel)) }
            Button(
                onClick = {
                    if (name.isNotBlank()) onConfirm(
                        name,
                        description.takeIf { it.isNotBlank() },
                        imageUrl.takeIf { it.isNotBlank() },
                        if (isPublic) "Public" else "Private",
                        selectedType,
                        selectedFocus
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A))
            ) { Text(stringResource(R.string.detail_save_button), fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun SheetHandle() {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .size(width = 40.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(colors.surfaceVariant)
    )
}

@Composable
private fun sheetFieldColors(): TextFieldColors {
    val colors = LocalAppColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Lime.copy(alpha = 0.5f),
        unfocusedBorderColor = colors.surfaceVariant,
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedTextColor = colors.onBackground,
        unfocusedTextColor = colors.onBackground,
        cursorColor = Lime
    )
}

// ── WorkoutLoadCard ───────────────────────────────────────────────────────────

private fun muscleLoadColor(load: Int): Color = when {
    load >= 70 -> Color(0xFFF23A2E)
    load >= 40 -> Color(0xFFFF8A2A)
    else       -> Color(0xFFFFD84A)
}

@Composable
private fun WorkoutLoadCard(
    status: String,
    result: WorkoutLoadDto?,
    onRetry: () -> Unit,
    onExpand: () -> Unit,
    colors: AppColors,
    modifier: Modifier = Modifier
) {
    val cardAlpha = if (status == "stale") 0.4f else 1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .graphicsLayer { alpha = cardAlpha }
            .then(if (status == "done") Modifier.clickable { onExpand() } else Modifier)
            .padding(16.dp)
    ) {
        when (status) {
            "calculating", "stale", "slow" -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.textHint,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        when (status) {
                            "stale" -> "Обновляем"
                            "slow"  -> "Считаем дольше обычного. Покажем, когда будет готово"
                            else    -> "Считаем нагрузку"
                        },
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                }
            }

            "failed" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Не удалось посчитать нагрузку",
                        fontSize = 14.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRetry) {
                        Text("Повторить", fontSize = 13.sp, color = Lime)
                    }
                }
            }

            "done" -> {
                val r = result ?: return@Box
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                stringResource(R.string.workout_muscles_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = colors.onBackground
                            )
                            if (r.approximate) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFFD84A).copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        "Приблизительно",
                                        fontSize = 11.sp,
                                        color = Color(0xFFFFD84A),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            tint = colors.textHint,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    if (!r.summary.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            r.summary,
                            fontSize = 13.sp,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (r.muscles.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        // Show top muscles sorted by load, with colored load bar
                        r.muscles
                            .sortedByDescending { it.load }
                            .take(5)
                            .forEach { muscle ->
                                val barColor = muscleLoadColor(muscle.load)
                                val muscleNameRu = muscleToGroupRu(muscle.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        muscleNameRu,
                                        fontSize = 13.sp,
                                        color = colors.textSecondary,
                                        modifier = Modifier.width(120.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(colors.surfaceVariant)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(muscle.load / 100f)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(barColor)
                                        )
                                    }
                                    Text(
                                        "${muscle.load}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = barColor,
                                        modifier = Modifier.width(28.dp),
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                    }
                }
            }
        }
    }
}
