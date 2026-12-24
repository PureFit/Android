package com.purefit.app.ui.screens.sets

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.*
import com.purefit.app.ui.screens.catalog.ExerciseDetailSheet
import com.purefit.app.ui.screens.catalog.MuscleSvgMap
import com.purefit.app.ui.theme.*
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableColumn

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
    val exerciseDetailsMap by viewModel.exerciseDetailsMap.collectAsState()
    val musclesByExercise by viewModel.musclesByExercise.collectAsState()
    val bodyPartsByExercise by viewModel.bodyPartsByExercise.collectAsState()
    val firstExerciseImageUrl by viewModel.firstExerciseImageUrl.collectAsState()
    val muscleSvg by viewModel.muscleSvg.collectAsState()
    val muscleSvgLoading by viewModel.muscleSvgLoading.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()
    val hasActiveSession by viewModel.hasActiveSession.collectAsState()

    LaunchedEffect(setId) { viewModel.loadSet(setId) }
    LaunchedEffect(sessionRefreshTrigger) {
        if (sessionRefreshTrigger > 0L) viewModel.checkActiveSession(setId)
    }

    var showAddBlockSheet by remember { mutableStateOf(false) }
    var showEditSetSheet by remember { mutableStateOf(false) }
    var addEntryForBlock by remember { mutableStateOf<SetBlockDto?>(null) }
    var pickerExercise by remember { mutableStateOf<ExerciseDto?>(null) }
    var selectedExerciseId by remember { mutableStateOf<String?>(null) }
    var editBlock by remember { mutableStateOf<SetBlockDto?>(null) }
    var editEntry by remember { mutableStateOf<Pair<SetBlockDto, ExerciseEntryDto>?>(null) }

    val editSetSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val addBlockSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pickerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val configSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editBlockSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editEntrySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    val colors = LocalAppColors.current

    // ── Root box — back button fixed on top ───────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        when {
            isLoading && set == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Lime)
                }
            }
            set == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Error, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(40.dp))
                        Text(stringResource(R.string.detail_failed_load), color = colors.textSecondary, fontSize = 14.sp)
                    }
                }
            }
            else -> {
                val s = set!!
                val isOwner = !readOnly &&
                    s.createdByUserId != null && s.createdByUserId.isNotBlank() &&
                    currentUserId != null && s.createdByUserId == currentUserId
                val effectiveImageUrl = s.imageUrl?.takeIf { it.isNotBlank() } ?: firstExerciseImageUrl
                val hasImage = !effectiveImageUrl.isNullOrBlank()
                val sortedBlocks = s.setBlocks.sortedBy { it.order }
                // Lime is near-invisible on light backgrounds — use LimeDark in light theme
                val accentColor = if (colors.isDark) Lime else LimeDark

                // Keyed on full list content — detects reps/weight changes, not just ID changes
                val localBlocks = remember { mutableStateListOf<SetBlockDto>() }
                LaunchedEffect(sortedBlocks) {
                    localBlocks.clear()
                    localBlocks.addAll(sortedBlocks)
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    // ── Hero ─────────────────────────────────────────────────
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (hasImage) 260.dp else 160.dp)
                    ) {
                        if (hasImage) {
                            AsyncImage(
                                model = ImageRequest.Builder(context).data(effectiveImageUrl).crossfade(true).build(),
                                contentDescription = s.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(listOf(colors.surfaceVariant, colors.background)))
                            )
                        }
                        // Gradient overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            colors.background.copy(alpha = 0.6f),
                                            colors.background
                                        )
                                    )
                                )
                        )
                        // Title / badges at bottom
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                s.trainingType?.let { HeroBadge(it, Lime.copy(0.20f), if (colors.isDark) Lime else LimeDark) }
                                s.bodyPartFocus?.let { HeroBadge(it, colors.onBackground.copy(0.12f), colors.onBackground.copy(0.7f)) }
                                HeroBadge(
                                    label = if (s.setAccessType == "Public") stringResource(R.string.detail_public) else stringResource(R.string.detail_private),
                                    bg = colors.onBackground.copy(0.08f),
                                    textColor = colors.onBackground.copy(0.5f)
                                )
                            }
                            Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(s.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, modifier = Modifier.weight(1f))
                            if (isOwner) {
                                IconButton(
                                    onClick = { showEditSetSheet = true },
                                    modifier = Modifier.size(34.dp).clip(CircleShape).background(colors.surface.copy(alpha = 0.75f))
                                ) {
                                    Icon(Icons.Default.Edit, null, tint = colors.onBackground, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                            if (hasImage && !s.description.isNullOrBlank()) {
                                Text(s.description, fontSize = 13.sp, color = colors.onBackground.copy(0.65f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // ── Stats ─────────────────────────────────────────────────
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(top = 4.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val totalExercises = s.setBlocks.sumOf { it.exerciseEntries.size }
                        StatCard("${s.setBlocks.size}", stringResource(R.string.detail_blocks_stat), modifier = Modifier.weight(1f))
                        StatCard("$totalExercises", stringResource(R.string.detail_exercises_stat), modifier = Modifier.weight(1f))
                        StatCard("${s.totalSessionsCount}", stringResource(R.string.detail_sessions_stat), modifier = Modifier.weight(1f))
                        StatCard("${s.uniqueUsersCount}", stringResource(R.string.detail_users_stat), modifier = Modifier.weight(1f))
                    }

                    // ── Likes / Dislikes ───────────────────────────────────────
                    if (s.setAccessType == "Public") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val likeActive = s.userVote == "Like"
                            val dislikeActive = s.userVote == "Dislike"
                            // Like button
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (likeActive) accentColor.copy(alpha = 0.18f) else colors.surfaceVariant)
                                    .clickable { viewModel.voteSet(s.id, true) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.ThumbUp,
                                    contentDescription = null,
                                    tint = if (likeActive) accentColor else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "${s.likesCount}",
                                    fontSize = 13.sp,
                                    fontWeight = if (likeActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (likeActive) accentColor else colors.textSecondary
                                )
                            }
                            // Dislike button
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (dislikeActive) colors.onBackground.copy(alpha = 0.12f) else colors.surfaceVariant)
                                    .clickable { viewModel.voteSet(s.id, false) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.ThumbDown,
                                    contentDescription = null,
                                    tint = if (dislikeActive) colors.onBackground else colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "${s.dislikesCount}",
                                    fontSize = 13.sp,
                                    fontWeight = if (dislikeActive) FontWeight.Bold else FontWeight.Normal,
                                    color = if (dislikeActive) colors.onBackground else colors.textSecondary
                                )
                            }
                        }
                    }

                    // ── Creator ───────────────────────────────────────────────
                    if (!s.createdByUsername.isNullOrBlank() && s.createdByUserId != null && onViewProfile != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant)
                                .clickable { onViewProfile(s.createdByUserId) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(CircleShape).background(accentColor.copy(0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!s.createdByAvatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = coil.request.ImageRequest.Builder(context).data(s.createdByAvatarUrl).crossfade(true).build(),
                                        contentDescription = s.createdByUsername,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Text(
                                        s.createdByUsername.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                        fontSize = 16.sp,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.detail_created_by), fontSize = 10.sp, color = colors.textSecondary)
                                Text(s.createdByUsername, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                            }
                            Icon(Icons.Default.ChevronRight, null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }

                    // ── Start / Continue Workout ──────────────────────────────
                    Button(
                        onClick = { onStartWorkout?.invoke(setId, planTrainingId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 16.dp)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Lime,
                            contentColor = Color(0xFF1A1A1A)
                        )
                    ) {
                        Icon(
                            if (hasActiveSession) Icons.Default.PlayCircle else Icons.Default.PlayArrow,
                            null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasActiveSession) stringResource(R.string.detail_continue_workout) else stringResource(R.string.detail_start_workout),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // ── Muscle sections ───────────────────────────────────────
                    if (!s.musclePercentages.isNullOrEmpty() || muscleSvgLoading || muscleSvg != null) {
                        var statsExpanded by remember { mutableStateOf(false) }
                        var vizExpanded by remember { mutableStateOf(false) }
                        var highlightedSvgId by remember { mutableStateOf<String?>(null) }
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!s.musclePercentages.isNullOrEmpty()) {
                                CollapsibleSection(stringResource(R.string.detail_muscle_load), Icons.Default.BarChart, statsExpanded, { statsExpanded = !statsExpanded }) {
                                    MusclePercentagesSection(s.musclePercentages, highlightedSvgId) { svgId ->
                                        highlightedSvgId = if (highlightedSvgId == svgId) null else svgId
                                        if (!vizExpanded) vizExpanded = true
                                    }
                                }
                            }
                            CollapsibleSection(stringResource(R.string.detail_body_map), Icons.Default.Accessibility, vizExpanded, { vizExpanded = !vizExpanded }) {
                                MuscleSvgSectionInSet(muscleSvg, muscleSvgLoading, highlightedSvgId)
                            }
                        }
                    }

                    // ── Blocks ─────────────────────────────────────────────────
                    if (localBlocks.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.FitnessCenter, null, tint = colors.textSecondary, modifier = Modifier.size(36.dp))
                                Text(stringResource(R.string.detail_no_blocks), color = colors.textSecondary, fontSize = 14.sp)
                                if (isOwner) Text(stringResource(R.string.detail_add_block_hint), color = colors.textHint, fontSize = 12.sp)
                            }
                        }
                    } else if (isOwner) {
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
                                    BlockCard(
                                        block = block,
                                        exerciseNames = exerciseNames,
                                        exerciseImages = exerciseImages,
                                        musclesByExercise = musclesByExercise,
                                        bodyPartsByExercise = bodyPartsByExercise,
                                        isOwner = true,
                                        dragHandleModifier = Modifier.draggableHandle(),
                                        onExerciseInfoClick = { exId -> selectedExerciseId = exId },
                                        onEditEntry = { entry -> editEntry = Pair(block, entry) },
                                        onAddEntry = { addEntryForBlock = block; viewModel.searchExercises("") },
                                        onEditBlock = { editBlock = block },
                                        onDeleteBlock = { viewModel.deleteBlock(s.id, block.id) },
                                        onDeleteEntry = { entryId -> viewModel.deleteEntry(s.id, block.id, entryId) },
                                        onReorderEntries = { ids -> viewModel.reorderEntries(s.id, block.id, ids) }
                                    )
                                    if (index < localBlocks.size - 1 && block.restAfterBlockSeconds > 0) {
                                        RestSeparator(block.restAfterBlockSeconds)
                                    }
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            localBlocks.forEachIndexed { index, block ->
                                BlockCard(
                                    block = block,
                                    exerciseNames = exerciseNames,
                                    exerciseImages = exerciseImages,
                                    musclesByExercise = musclesByExercise,
                                    bodyPartsByExercise = bodyPartsByExercise,
                                    isOwner = false,
                                    dragHandleModifier = Modifier,
                                    onExerciseInfoClick = { exId -> selectedExerciseId = exId },
                                    onEditEntry = {}, onAddEntry = {}, onEditBlock = {},
                                    onDeleteBlock = {}, onDeleteEntry = {}, onReorderEntries = {}
                                )
                                if (index < localBlocks.size - 1 && block.restAfterBlockSeconds > 0) {
                                    RestSeparator(block.restAfterBlockSeconds)
                                }
                            }
                        }
                    }

                    // ── Add block ──────────────────────────────────────────────
                    if (isOwner) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.surfaceVariant)
                                .clickable { showAddBlockSheet = true }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Add, null, tint = accentColor, modifier = Modifier.size(18.dp))
                                Text(stringResource(R.string.detail_add_block), color = accentColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }

        // Fixed back button — always on top, never scrolls away
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surface.copy(alpha = 0.75f))
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = colors.onBackground, modifier = Modifier.size(22.dp))
        }
    }

    // ── Sheets ────────────────────────────────────────────────────────────────

    selectedExerciseId?.let { exId ->
        ExerciseDetailSheet(exerciseId = exId, onDismiss = { selectedExerciseId = null })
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
                onConfirm = { _, reps, duration, distance, weight, speed, rest ->
                    set?.let { s ->
                        viewModel.updateEntry(s.id, block.id, entry.id, reps, duration, distance, weight, speed, rest) {
                            scope.launch { editEntrySheetState.hide() }.invokeOnCompletion { editEntry = null }
                        }
                    }
                },
                onDismiss = { scope.launch { editEntrySheetState.hide() }.invokeOnCompletion { editEntry = null } }
            )
        }
    }

    if (showEditSetSheet) {
        val s = set
        if (s != null) {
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
                    set?.let {
                        viewModel.addBlock(it.id, name, setsCount, restBetweenSets, restAfterBlock) {
                            scope.launch { addBlockSheetState.hide() }.invokeOnCompletion { showAddBlockSheet = false }
                        }
                    }
                },
                onDismiss = { scope.launch { addBlockSheetState.hide() }.invokeOnCompletion { showAddBlockSheet = false } }
            )
        }
    }

    editBlock?.let { block ->
        ModalBottomSheet(
            onDismissRequest = { editBlock = null },
            sheetState = editBlockSheetState,
            containerColor = LocalAppColors.current.surface,
            dragHandle = { SheetHandle() }
        ) {
            EditBlockSheetContent(
                block = block,
                onConfirm = { name, setsCount, restBetweenSets, restAfterBlock ->
                    set?.let {
                        viewModel.updateBlock(it.id, block.id, name, setsCount, restBetweenSets, restAfterBlock) {
                            scope.launch { editBlockSheetState.hide() }.invokeOnCompletion { editBlock = null }
                        }
                    }
                },
                onDismiss = { scope.launch { editBlockSheetState.hide() }.invokeOnCompletion { editBlock = null } }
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
                onConfirm = { exerciseTypeId, reps, duration, distance, weight, speed, rest ->
                    set?.let {
                        viewModel.addEntry(it.id, block.id, exercise.id, exerciseTypeId, reps, duration, distance, weight, speed, rest) {
                            scope.launch { configSheetState.hide() }.invokeOnCompletion {
                                pickerExercise = null
                                addEntryForBlock = null
                            }
                        }
                    }
                },
                onDismiss = { scope.launch { configSheetState.hide() }.invokeOnCompletion { pickerExercise = null } }
            )
        }
    }
}

// ── Stat card ─────────────────────────────────────────────────────────────────

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Text(label, fontSize = 11.sp, color = colors.textSecondary)
    }
}

// ── Collapsible section ───────────────────────────────────────────────────────

@Composable
private fun CollapsibleSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    val sectionAccent = if (colors.isDark) Lime else LimeDark
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.card)) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = sectionAccent, modifier = Modifier.size(18.dp))
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground, modifier = Modifier.weight(1f))
            val rotation by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "chevron")
            Icon(Icons.Default.KeyboardArrowDown, null, tint = colors.textSecondary, modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = rotation })
        }
        AnimatedVisibility(visible = expanded, enter = fadeIn(tween(200)) + expandVertically(tween(200)), exit = fadeOut(tween(150)) + shrinkVertically(tween(150))) {
            Column(modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 14.dp)) { content() }
        }
    }
}

// ── SVG body map ──────────────────────────────────────────────────────────────

@Composable
private fun MuscleSvgSectionInSet(svgContent: String?, isLoading: Boolean, highlightedSvgId: String?) {
    val webViewRef = remember { mutableStateOf<android.webkit.WebView?>(null) }
    LaunchedEffect(highlightedSvgId) {
        val wv = webViewRef.value ?: return@LaunchedEffect
        wv.evaluateJavascript(if (highlightedSvgId != null) "highlightMuscle('$highlightedSvgId');" else "highlightMuscle(null);", null)
    }
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> CircularProgressIndicator(color = Lime, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            svgContent != null -> AndroidView(
                factory = { ctx ->
                    android.webkit.WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        isHorizontalScrollBarEnabled = false
                        isVerticalScrollBarEnabled = false
                    }.also { webViewRef.value = it }
                },
                update = { wv ->
                    val dark = svgContent.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                    val html = """<!DOCTYPE html><html><head>
                        <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                        <style>* { -webkit-user-select:none; user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}
                        .muscle-hl,.muscle-hl *{fill:#ccf518!important;} .muscle-hl{filter:drop-shadow(0 0 5px #ccf51888);}</style>
                        <script>function highlightMuscle(id){var p=document.querySelector('.muscle-hl');if(p)p.classList.remove('muscle-hl');if(id){var e=document.getElementById(id);if(e)e.classList.add('muscle-hl');}}</script>
                        </head><body>$dark</body></html>"""
                    wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                },
                modifier = Modifier.fillMaxSize()
            )
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Accessibility, null, tint = colors.textSecondary, modifier = Modifier.size(32.dp))
                Text("No visualization", fontSize = 12.sp, color = colors.textSecondary)
            }
        }
    }
}

// ── Muscle percentages ────────────────────────────────────────────────────────

@Composable
private fun MusclePercentagesSection(
    musclePercentages: Map<String, Float>,
    selectedSvgId: String?,
    onMuscleClick: (String?) -> Unit
) {
    val colors = LocalAppColors.current
    val accent = if (colors.isDark) Lime else LimeDark
    val sorted = musclePercentages.entries.sortedByDescending { it.value }.take(6)
    val max = sorted.firstOrNull()?.value?.takeIf { it > 0f } ?: 1f
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sorted.forEach { (muscle, pct) ->
            val svgId = MuscleSvgMap.getSvgId(muscle)
            val isSelected = svgId != null && svgId == selectedSvgId
            val barFraction = (pct / max).coerceIn(0f, 1f)
            val animatedFraction by animateFloatAsState(barFraction, tween(600), label = "bar_$muscle")
            val rowBg by animateColorAsState(if (isSelected) accent.copy(alpha = 0.08f) else Color.Transparent, tween(200), label = "rowBg")
            val textColor by animateColorAsState(if (isSelected) accent else colors.textSecondary, tween(200), label = "textColor")
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(rowBg)
                    .clickable(enabled = svgId != null) { onMuscleClick(svgId) }.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(muscle.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = textColor, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${pct.toInt()}%", fontSize = 12.sp, color = if (isSelected) accent else accent.copy(alpha = 0.7f), fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium)
                }
                Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                    Box(modifier = Modifier.fillMaxWidth(animatedFraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(
                        Brush.horizontalGradient(if (isSelected) listOf(accent, accent.copy(alpha = 0.8f)) else listOf(accent.copy(alpha = 0.6f), accent.copy(alpha = 0.3f)))
                    ))
                }
            }
        }
    }
}

// ── Rest separator between blocks ─────────────────────────────────────────────

@Composable
private fun RestSeparator(seconds: Int) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, colors.surfaceVariant))))
        Row(
            modifier = Modifier.padding(horizontal = 10.dp).clip(RoundedCornerShape(20.dp)).background(colors.surfaceVariant).padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Default.Timer, null, tint = colors.textSecondary, modifier = Modifier.size(12.dp))
            Text("${formatRest(seconds)} rest", fontSize = 11.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
        }
        Box(modifier = Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(colors.surfaceVariant, Color.Transparent))))
    }
}

// ── Block card ────────────────────────────────────────────────────────────────

@Composable
private fun BlockCard(
    block: SetBlockDto,
    exerciseNames: Map<String, String>,
    exerciseImages: Map<String, String>,
    musclesByExercise: Map<String, List<String>>,
    bodyPartsByExercise: Map<String, List<String>>,
    isOwner: Boolean,
    dragHandleModifier: Modifier,
    onExerciseInfoClick: (String) -> Unit,
    onEditEntry: (ExerciseEntryDto) -> Unit,
    onAddEntry: () -> Unit,
    onEditBlock: () -> Unit,
    onDeleteBlock: () -> Unit,
    onDeleteEntry: (String) -> Unit,
    onReorderEntries: (List<String>) -> Unit
) {
    val colors = LocalAppColors.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 4.dp)
            .border(1.dp, colors.onBackground.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
    ) {
        // ── Block header — solid surfaceVariant, no gradient ──────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceVariant)
                .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isOwner) {
                Icon(Icons.Default.DragHandle, "Drag", tint = colors.textSecondary, modifier = dragHandleModifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
            }
            // Order badge — solid Lime, always readable dark text
            Box(
                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Lime),
                contentAlignment = Alignment.Center
            ) {
                Text("${block.order}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1A1A))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    block.name?.takeIf { it.isNotBlank() } ?: "Block ${block.order}",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onBackground,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Sets chip — Lime with dark text
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Lime.copy(alpha = 0.85f)).padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("${block.setsCount} sets", fontSize = 10.sp, color = Color(0xFF1A1A1A), fontWeight = FontWeight.Bold)
                    }
                    // Rest chip — card bg with secondary text
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(colors.card).padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text("${formatRest(block.restBetweenSetsSeconds)} / set", fontSize = 10.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (isOwner) {
                IconButton(onClick = onEditBlock, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.DeleteOutline, null, tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                }
            }
        }

        HorizontalDivider(color = colors.surfaceVariant, thickness = 1.dp)

        // ── Exercise entries ───────────────────────────────────────────────────
        if (block.exerciseEntries.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.detail_no_exercises), fontSize = 13.sp, color = colors.textSecondary)
            }
        } else {
            val sortedEntries = block.exerciseEntries.sortedBy { it.order }
            if (isOwner) {
                val localEntries = remember(sortedEntries) { mutableStateListOf(*sortedEntries.toTypedArray()) }
                ReorderableColumn(
                    list = localEntries,
                    onSettle = { from, to ->
                        localEntries.add(to, localEntries.removeAt(from))
                        onReorderEntries(localEntries.map { it.id })
                    },
                    modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) { _, entry, entryDragging ->
                    key(entry.id) {
                        ExerciseMiniCard(
                            entry = entry,
                            name = exerciseNames[entry.exerciseId] ?: "Loading…",
                            imageUrl = exerciseImages[entry.exerciseId],
                            muscles = musclesByExercise[entry.exerciseId] ?: emptyList(),
                            bodyParts = bodyPartsByExercise[entry.exerciseId] ?: emptyList(),
                            restSeconds = entry.restAfterCurrentEntrySeconds,
                            isOwner = true,
                            isDragging = entryDragging,
                            dragHandleModifier = Modifier.draggableHandle(),
                            onEditEntry = { onEditEntry(entry) },
                            onInfoClick = { onExerciseInfoClick(entry.exerciseId) },
                            onDelete = { onDeleteEntry(entry.id) }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sortedEntries.forEach { entry ->
                        ExerciseMiniCard(
                            entry = entry,
                            name = exerciseNames[entry.exerciseId] ?: "Loading…",
                            imageUrl = exerciseImages[entry.exerciseId],
                            muscles = musclesByExercise[entry.exerciseId] ?: emptyList(),
                            bodyParts = bodyPartsByExercise[entry.exerciseId] ?: emptyList(),
                            restSeconds = entry.restAfterCurrentEntrySeconds,
                            isOwner = false,
                            isDragging = false,
                            dragHandleModifier = Modifier,
                            onEditEntry = {},
                            onInfoClick = { onExerciseInfoClick(entry.exerciseId) },
                            onDelete = {}
                        )
                    }
                }
            }
        }

        // ── Add exercise button ────────────────────────────────────────────────
        if (isOwner) {
            val addAccent = if (colors.isDark) Lime else LimeDark
            HorizontalDivider(color = colors.surfaceVariant, thickness = 1.dp)
            Box(modifier = Modifier.fillMaxWidth().clickable(onClick = onAddEntry).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.Add, null, tint = addAccent, modifier = Modifier.size(14.dp))
                    Text(stringResource(R.string.detail_add_exercise), color = addAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showDeleteConfirm) {
        val dc = LocalAppColors.current
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = dc.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.detail_delete_confirm), color = dc.onBackground, fontWeight = FontWeight.SemiBold) },
            text = { Text(stringResource(R.string.detail_delete_confirm_message), color = dc.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { onDeleteBlock(); showDeleteConfirm = false }, colors = ButtonDefaults.textButtonColors(contentColor = Error)) {
                    Text(stringResource(R.string.detail_delete_button), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = dc.textSecondary) }
            }
        )
    }
}

// ── Exercise mini card ────────────────────────────────────────────────────────

@Composable
private fun ExerciseMiniCard(
    entry: ExerciseEntryDto,
    name: String,
    imageUrl: String?,
    muscles: List<String>,
    bodyParts: List<String>,
    restSeconds: Int,
    isOwner: Boolean,
    isDragging: Boolean,
    dragHandleModifier: Modifier,
    onEditEntry: () -> Unit,
    onInfoClick: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAppColors.current
    val elevation by animateFloatAsState(if (isDragging) 6f else 0f, label = "entryElev")

    Column(modifier = Modifier.graphicsLayer { shadowElevation = elevation }) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceVariant)
                .clickable(onClick = onEditEntry)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isOwner) {
                Icon(Icons.Default.DragHandle, "Drag", tint = colors.textSecondary, modifier = dragHandleModifier.size(18.dp))
            }
            // Thumbnail
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(colors.card), contentAlignment = Alignment.Center) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(true).build(),
                        contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(painter = painterResource(R.drawable.ic_exercise_placeholder), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            // Info column
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, fontSize = 13.sp, color = colors.onBackground, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parts = buildList {
                    if (entry.intervals.isNotEmpty()) {
                        add("${entry.intervals.size} intervals")
                    } else {
                        entry.reps?.let { add("$it reps") }
                        entry.durationSeconds?.let { add(formatRest(it)) }
                        entry.distanceMeters?.let { add("${it.toInt()}m") }
                    }
                    entry.weightKg?.let { add("${it.toInt()}kg") }
                    entry.speedKmh?.let { add("${it}km/h") }
                }
                Text(parts.joinToString(" · ").ifEmpty { "—" }, fontSize = 11.sp, color = colors.textSecondary)
                if (entry.intervals.isNotEmpty()) {
                    entry.intervals.forEachIndexed { i, interval ->
                        val iParts = buildList {
                            interval.reps?.let { add("$it reps") }
                            interval.durationSeconds?.let { add(formatRest(it)) }
                            interval.distanceMeters?.let { add("${it.toInt()}m") }
                            interval.weightKg?.let { add("${it.toInt()}kg") }
                            interval.speedKmh?.let { add("${it}km/h") }
                        }
                        Text("${i + 1}. ${iParts.joinToString(" · ")}", fontSize = 10.sp, color = colors.textSecondary)
                    }
                }
                // Tags — max 2, bodyParts first
                val tags = (bodyParts + muscles).distinct().take(2)
                if (tags.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        tags.forEach { tag ->
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(4.dp)).background(colors.card).padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(tag.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 9.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
            // Info icon
            IconButton(onClick = onInfoClick, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Outlined.Info, "Info", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
            if (isOwner) {
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                }
            }
        }
        // Rest indicator
        if (restSeconds > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (isOwner) 76.dp else 58.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.width(1.dp).height(14.dp).background(colors.textSecondary.copy(alpha = 0.3f)))
                Icon(Icons.Default.Timer, null, tint = colors.textSecondary, modifier = Modifier.size(10.dp))
                Text("${formatRest(restSeconds)} rest", fontSize = 10.sp, color = colors.textSecondary)
            }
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
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary), border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)) { Text("Cancel") }
            Button(onClick = { onConfirm(name.takeIf { it.isNotBlank() }, setsCount.toIntOrNull() ?: 3, restBetweenSets.toIntOrNull() ?: 90, restAfterBlock.toIntOrNull() ?: 120) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A))) {
                Text(stringResource(R.string.detail_add_button), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Edit block sheet ──────────────────────────────────────────────────────────

@Composable
private fun EditBlockSheetContent(
    block: SetBlockDto,
    onConfirm: (name: String?, setsCount: Int, restBetweenSets: Int, restAfterBlock: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var name by remember { mutableStateOf(block.name ?: "") }
    var setsCount by remember { mutableStateOf(block.setsCount.toString()) }
    var restBetweenSets by remember { mutableStateOf(block.restBetweenSetsSeconds.toString()) }
    var restAfterBlock by remember { mutableStateOf(block.restAfterBlockSeconds.toString()) }

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Text(stringResource(R.string.detail_edit_block), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.detail_adjust_block), fontSize = 13.sp, color = colors.textSecondary)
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
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary), border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)) { Text("Cancel") }
            Button(onClick = { onConfirm(name.takeIf { it.isNotBlank() }, setsCount.toIntOrNull() ?: block.setsCount, restBetweenSets.toIntOrNull() ?: block.restBetweenSetsSeconds, restAfterBlock.toIntOrNull() ?: block.restAfterBlockSeconds) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A))) {
                Text(stringResource(R.string.detail_save_button), fontWeight = FontWeight.SemiBold)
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
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.surfaceVariant).clickable { onSelect(ex) }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(colors.card)) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current).data(ex.gifUrl).crossfade(true).build(),
                                contentDescription = ex.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(ex.name, fontSize = 14.sp, color = colors.onBackground, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(ex.bodyParts.joinToString(", "), fontSize = 11.sp, color = colors.textSecondary, maxLines = 1)
                        }
                        Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(Lime.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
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
    onConfirm: (exerciseTypeId: String, reps: Int?, durationSeconds: Int?, distanceMeters: Float?, weightKg: Float?, speedKmh: Float?, restSeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val types = exercise.exerciseTypes
    val allowsWeight = exercise.allowsWeight
    var selectedTypeIndex by remember { mutableIntStateOf(0) }
    var reps by remember { mutableStateOf("12") }
    var duration by remember { mutableStateOf("30") }
    var distance by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf("") }
    var rest by remember { mutableStateOf("60") }
    val selectedType = types.getOrNull(selectedTypeIndex)
    val category = selectedType?.measureCategory ?: ""

    EntryFields(
        title = exercise.name, subtitle = exercise.bodyParts.joinToString(", "), imageUrl = exercise.gifUrl,
        types = types, allowsWeight = allowsWeight, selectedTypeIndex = selectedTypeIndex,
        onTypeSelect = { selectedTypeIndex = it },
        reps = reps, onReps = { reps = it },
        duration = duration, onDuration = { duration = it },
        distance = distance, onDistance = { distance = it },
        weight = weight, onWeight = { weight = it },
        speed = speed, onSpeed = { speed = it },
        rest = rest, onRest = { rest = it },
        confirmLabel = stringResource(R.string.detail_add_button),
        onConfirm = {
            if (selectedType == null) return@EntryFields
            onConfirm(
                selectedType.id,
                if (category == "RepsBased") reps.toIntOrNull() ?: 12 else null,
                if (category != "RepsBased") duration.toIntOrNull() else null,
                if (category == "DistanceBased") distance.toFloatOrNull() else null,
                if (allowsWeight) weight.toFloatOrNull() else null,
                if (category == "DistanceBased") speed.toFloatOrNull() else null,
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
    onConfirm: (exerciseTypeId: String, reps: Int?, durationSeconds: Int?, distanceMeters: Float?, weightKg: Float?, speedKmh: Float?, restSeconds: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val types = exerciseDetails?.exerciseTypes ?: emptyList()
    val allowsWeight = exerciseDetails?.allowsWeight ?: true
    val bodyParts = exerciseDetails?.bodyParts?.joinToString(", ") ?: ""
    val initialTypeIndex = types.indexOfFirst { it.id == entry.exerciseTypeId }.coerceAtLeast(0)
    var selectedTypeIndex by remember { mutableIntStateOf(initialTypeIndex) }
    var reps by remember { mutableStateOf(entry.reps?.toString() ?: "12") }
    var duration by remember { mutableStateOf(entry.durationSeconds?.toString() ?: "30") }
    var distance by remember { mutableStateOf(entry.distanceMeters?.toString() ?: "") }
    var weight by remember { mutableStateOf(entry.weightKg?.toString() ?: "") }
    var speed by remember { mutableStateOf(entry.speedKmh?.toString() ?: "") }
    var rest by remember { mutableStateOf(entry.restAfterCurrentEntrySeconds.toString()) }
    val selectedType = types.getOrNull(selectedTypeIndex)

    EntryFields(
        title = exerciseName.ifBlank { stringResource(R.string.detail_edit_entry) }, subtitle = bodyParts, imageUrl = exerciseImageUrl,
        types = types, allowsWeight = allowsWeight, selectedTypeIndex = selectedTypeIndex,
        onTypeSelect = { selectedTypeIndex = it },
        reps = reps, onReps = { reps = it },
        duration = duration, onDuration = { duration = it },
        distance = distance, onDistance = { distance = it },
        weight = weight, onWeight = { weight = it },
        speed = speed, onSpeed = { speed = it },
        rest = rest, onRest = { rest = it },
        confirmLabel = stringResource(R.string.detail_save_button),
        onConfirm = {
            val category = selectedType?.measureCategory ?: ""
            onConfirm(
                selectedType?.id ?: entry.exerciseTypeId,
                if (category == "RepsBased") reps.toIntOrNull() ?: 12 else null,
                if (category != "RepsBased") duration.toIntOrNull() else null,
                if (category == "DistanceBased") distance.toFloatOrNull() else null,
                if (allowsWeight) weight.toFloatOrNull() else null,
                if (category == "DistanceBased") speed.toFloatOrNull() else null,
                rest.toIntOrNull() ?: 60
            )
        },
        onDismiss = onDismiss
    )
}

// ── Shared entry fields ───────────────────────────────────────────────────────

@Composable
private fun EntryFields(
    title: String, subtitle: String, imageUrl: String?,
    types: List<ExerciseTypeDto>, allowsWeight: Boolean,
    selectedTypeIndex: Int, onTypeSelect: (Int) -> Unit,
    reps: String, onReps: (String) -> Unit,
    duration: String, onDuration: (String) -> Unit,
    distance: String, onDistance: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit,
    speed: String, onSpeed: (String) -> Unit,
    rest: String, onRest: (String) -> Unit,
    confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    val selectedType = types.getOrNull(selectedTypeIndex)
    val category = selectedType?.measureCategory ?: ""

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 16.dp)) {
            Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant)) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(true).build(),
                    contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 12.sp, color = colors.textSecondary)
            }
        }
        if (types.size > 1) {
            Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant).padding(3.dp)) {
                types.forEachIndexed { index, type ->
                    val selected = selectedTypeIndex == index
                    val bgColor by animateColorAsState(if (selected) colors.card else Color.Transparent, tween(180), label = "type$index")
                    Box(modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(bgColor).clickable { onTypeSelect(index) }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(type.name, color = if (selected) colors.onBackground else colors.textSecondary, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        when (category) {
            "RepsBased" -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = reps, onValueChange = { onReps(it.filter { c -> c.isDigit() }) }, label = { Text(stringResource(R.string.detail_reps_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
                if (allowsWeight) OutlinedTextField(value = weight, onValueChange = { onWeight(it.filter { c -> c.isDigit() || c == '.' }) }, label = { Text(stringResource(R.string.detail_weight_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
            }
            "DurationOnly" -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = duration, onValueChange = { onDuration(it.filter { c -> c.isDigit() }) }, label = { Text(stringResource(R.string.detail_duration_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
                if (allowsWeight) OutlinedTextField(value = weight, onValueChange = { onWeight(it.filter { c -> c.isDigit() || c == '.' }) }, label = { Text(stringResource(R.string.detail_weight_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
            }
            "DistanceBased" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = distance, onValueChange = { onDistance(it.filter { c -> c.isDigit() || c == '.' }) }, label = { Text(stringResource(R.string.detail_distance_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
                    OutlinedTextField(value = duration, onValueChange = { onDuration(it.filter { c -> c.isDigit() }) }, label = { Text(stringResource(R.string.detail_duration_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(value = speed, onValueChange = { onSpeed(it.filter { c -> c.isDigit() || c == '.' }) }, label = { Text(stringResource(R.string.detail_speed_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = rest, onValueChange = { onRest(it.filter { c -> c.isDigit() }) }, label = { Text(stringResource(R.string.detail_rest_label), color = colors.textSecondary) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = sheetFieldColors())
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary), border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)) { Text("Cancel") }
            Button(onClick = onConfirm, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A)), enabled = selectedType != null || types.isEmpty()) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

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
        focusedBorderColor = Lime.copy(alpha = 0.6f), unfocusedBorderColor = colors.surfaceVariant,
        focusedContainerColor = colors.card, unfocusedContainerColor = colors.card,
        focusedTextColor = colors.onBackground, unfocusedTextColor = colors.onBackground, cursorColor = Lime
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
                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).clickable { selectedType = if (sel) null else type }.padding(horizontal = 12.dp, vertical = 6.dp)) {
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
                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg).clickable { selectedFocus = if (sel) null else focus }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(focus, fontSize = 12.sp, color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.sets_make_public), fontSize = 14.sp, color = colors.onBackground, modifier = Modifier.weight(1f))
            Switch(checked = isPublic, onCheckedChange = { isPublic = it }, colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1A1A), checkedTrackColor = Lime, uncheckedThumbColor = colors.textHint, uncheckedTrackColor = colors.surfaceVariant))
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary), border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)) { Text("Cancel") }
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name, description.takeIf { it.isNotBlank() }, imageUrl.takeIf { it.isNotBlank() }, if (isPublic) "Public" else "Private", selectedType, selectedFocus) },
                enabled = name.isNotBlank(), modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF1A1A1A))
            ) { Text(stringResource(R.string.detail_save_button), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun HeroBadge(label: String, bg: Color, textColor: Color) {
    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(label, fontSize = 10.sp, color = textColor, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SheetHandle() {
    val colors = LocalAppColors.current
    Box(modifier = Modifier.padding(vertical = 12.dp).size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant))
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

private fun formatRest(seconds: Int): String = when {
    seconds >= 60 -> "${seconds / 60}m${if (seconds % 60 > 0) " ${seconds % 60}s" else ""}"
    else -> "${seconds}s"
}
