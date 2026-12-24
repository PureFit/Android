package com.purefit.app.ui.screens.sets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import com.purefit.app.R
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.MediaRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

private data class PlanSessionResult(
    val session: TrainingSessionDto,
    val musclePercentages: Map<String, Float>?,
    val muscleSvg: String?
)

private val trainingTypes = listOf("FullBody", "Push", "Pull", "Strength", "Hypertrophy", "Cardio", "Mobility")
private val bodyPartFocuses = listOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetsScreen(
    onStartWorkout: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onViewProfile: (userId: String) -> Unit = {},
    onSetChanged: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: SetsViewModel = viewModel(factory = SetsViewModel.Factory(context))

    val tab by viewModel.tab.collectAsState()
    val state by viewModel.state.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedTrainingType by viewModel.selectedTrainingType.collectAsState()
    val selectedBodyPartFocus by viewModel.selectedBodyPartFocus.collectAsState()
    val selectedSetId by viewModel.selectedSetId.collectAsState()
    val exerciseImages by viewModel.exerciseImages.collectAsState()
    val planItems by viewModel.planItems.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()

    var lastSelectedId by remember { mutableStateOf<String?>(null) }
    if (selectedSetId != null) lastSelectedId = selectedSetId

    var showCreateSheet by remember { mutableStateOf(false) }
    val createSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    // Plan tab — session result sheet for completed trainings
    var planSessionResult by remember { mutableStateOf<PlanSessionResult?>(null) }
    val planResultSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokenDataStore = remember { TokenDataStore(context) }

    if (planSessionResult != null) {
        ModalBottomSheet(
            onDismissRequest = { planSessionResult = null },
            sheetState = planResultSheetState,
            containerColor = LocalAppColors.current.surface
        ) {
            PlanSessionResultSheet(data = planSessionResult!!, onDismiss = { planSessionResult = null })
        }
    }

    var showFilters by remember { mutableStateOf(false) }
    val hasActiveFilter = selectedTrainingType != null || selectedBodyPartFocus != null

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            last >= total - 3 && state.hasMore && !state.isLoading
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) viewModel.loadMore() }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── FIXED HEADER ──────────────────────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp)
            ) {
                // Row 1: title + tab pill + add
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.sets_title), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant)
                            .padding(2.dp)
                    ) {
                        SetsTab.entries.forEach { t ->
                            val selected = tab == t
                            val bg by animateColorAsState(
                                if (selected) colors.card else Color.Transparent, tween(180), label = ""
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(bg)
                                    .clickable { viewModel.selectTab(t) }
                                    .padding(vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    when (t) { SetsTab.BROWSE -> stringResource(R.string.sets_tab_all); SetsTab.MINE -> stringResource(R.string.sets_tab_mine); SetsTab.PLAN -> stringResource(R.string.sets_tab_plan) },
                                    fontSize = 12.sp,
                                    color = if (selected) colors.onBackground else colors.textSecondary,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    if (tab != SetsTab.PLAN) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Lime)
                                .clickable { showCreateSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = colors.background, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Row 2: search + filter icon
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChange(it) },
                        placeholder = { Text(stringResource(R.string.sets_search_placeholder), color = colors.textHint, fontSize = 13.sp) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(16.dp))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(14.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Lime.copy(alpha = 0.4f),
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = colors.surfaceVariant,
                            unfocusedContainerColor = colors.surfaceVariant,
                            focusedTextColor = colors.onBackground,
                            unfocusedTextColor = colors.onBackground,
                            cursorColor = Lime
                        )
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (hasActiveFilter) Lime.copy(0.15f) else colors.surfaceVariant)
                            .clickable { showFilters = !showFilters },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            tint = if (hasActiveFilter) Lime else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showFilters,
                    enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(160))
                ) {
                    Column(modifier = Modifier.padding(top = 8.dp)) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            items(trainingTypes, key = { it }) { type ->
                                val sel = selectedTrainingType == type
                                val bg by animateColorAsState(if (sel) Lime else colors.surfaceVariant, tween(160), label = "")
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(bg)
                                        .clickable { viewModel.selectTrainingType(if (sel) null else type) }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(type, fontSize = 11.sp, color = if (sel) colors.background else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(bodyPartFocuses, key = { it }) { focus ->
                                val sel = selectedBodyPartFocus == focus
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(colors.surfaceVariant)
                                        .clickable { viewModel.selectBodyPartFocus(if (sel) null else focus) }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Text(focus, fontSize = 11.sp, color = if (sel) Lime else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            // ── SCROLLABLE LIST ───────────────────────────────────────────────────
            val isPlanTab = tab == SetsTab.PLAN
            val isBrowseTab = tab == SetsTab.BROWSE
            val browseEmpty = isBrowseTab && state.sets.isEmpty() && state.baseSets.isEmpty()
            val isListEmpty = when {
                isPlanTab -> planItems.isEmpty()
                isBrowseTab -> browseEmpty
                else -> state.sets.isEmpty()
            }
            when {
                state.isLoading && isListEmpty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Lime)
                    }
                }
                isListEmpty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(40.dp))
                            Text(stringResource(R.string.sets_no_workouts), color = colors.textHint, fontSize = 14.sp)
                            if (tab == SetsTab.MINE) Text(stringResource(R.string.sets_tap_create), color = colors.textHint, fontSize = 12.sp)
                            if (tab == SetsTab.PLAN) Text(stringResource(R.string.sets_no_plan), color = colors.textHint, fontSize = 12.sp)
                        }
                    }
                }
                isPlanTab -> {
                    val incomplete = planItems.filter { !it.isCompleted }.sortedBy { it.startPlannedDate }
                    val completed = planItems.filter { it.isCompleted }.sortedBy { it.startPlannedDate }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (incomplete.isNotEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.sets_current_section),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                            itemsIndexed(incomplete, key = { _, it -> it.set.id }) { index, item ->
                                val effectiveImageUrl = item.set.imageUrl?.takeIf { it.isNotBlank() } ?: exerciseImages[item.set.id]
                                SetCard(
                                    set = item.set,
                                    effectiveImageUrl = effectiveImageUrl,
                                    index = index,
                                    colors = colors,
                                    onClick = { viewModel.openSet(item.set.id) },
                                    plannedDate = item.startPlannedDate,
                                    showLikes = true,
                                    onViewProfile = onViewProfile
                                )
                            }
                        }
                        if (completed.isNotEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.sets_completed_section),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textSecondary,
                                    modifier = Modifier
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .then(if (incomplete.isNotEmpty()) Modifier.padding(top = 4.dp) else Modifier)
                                )
                            }
                            itemsIndexed(completed, key = { _, it -> it.set.id + "_done" }) { index, item ->
                                val effectiveImageUrl = item.set.imageUrl?.takeIf { it.isNotBlank() } ?: exerciseImages[item.set.id]
                                SetCard(
                                    set = item.set,
                                    effectiveImageUrl = effectiveImageUrl,
                                    index = index,
                                    colors = colors,
                                    onClick = {
                                        val sessionId = item.completedSessionId
                                        if (sessionId != null) {
                                            scope.launch {
                                                val session = SessionRepository(tokenDataStore).getSessionById(sessionId)
                                                if (session != null) {
                                                    val musclePercentages = item.set.musclePercentages?.takeIf { it.isNotEmpty() }
                                                    val svg = if (!musclePercentages.isNullOrEmpty()) {
                                                        ExerciseRepository(tokenDataStore).getMuscleSvgByPercentages(musclePercentages)
                                                    } else null
                                                    planSessionResult = PlanSessionResult(session, musclePercentages, svg)
                                                }
                                            }
                                        }
                                    },
                                    isCompleted = true,
                                    plannedDate = item.startPlannedDate,
                                    showLikes = true,
                                    onViewProfile = onViewProfile
                                )
                            }
                        }
                    }
                }
                isBrowseTab -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Popular public sets section
                        if (state.sets.isNotEmpty()) {
                            item {
                                SectionHeader(stringResource(R.string.sets_popular_section), colors)
                            }
                            itemsIndexed(state.sets, key = { _, s -> s.id }) { index, set ->
                                val effectiveImageUrl = set.imageUrl?.takeIf { it.isNotBlank() } ?: exerciseImages[set.id]
                                SetCard(
                                    set = set,
                                    effectiveImageUrl = effectiveImageUrl,
                                    index = index,
                                    colors = colors,
                                    onClick = { viewModel.openSet(set.id) },
                                    showLikes = true,
                                    isOwnSet = set.createdByUserId != null && set.createdByUserId == currentUserId,
                                    onViewProfile = onViewProfile
                                )
                            }
                        }
                        // Base app sets section
                        if (state.baseSets.isNotEmpty()) {
                            item {
                                SectionHeader(stringResource(R.string.sets_base_section), colors, topSpacing = state.sets.isNotEmpty())
                            }
                            itemsIndexed(state.baseSets, key = { _, s -> "base_${s.id}" }) { index, set ->
                                val effectiveImageUrl = set.imageUrl?.takeIf { it.isNotBlank() } ?: exerciseImages[set.id]
                                SetCard(
                                    set = set,
                                    effectiveImageUrl = effectiveImageUrl,
                                    index = index,
                                    colors = colors,
                                    onClick = { viewModel.openSet(set.id) },
                                    onViewProfile = onViewProfile
                                )
                            }
                        }
                        if (state.isLoading) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Lime, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(state.sets, key = { _, s -> s.id }) { index, set ->
                            val effectiveImageUrl = set.imageUrl?.takeIf { it.isNotBlank() }
                                ?: exerciseImages[set.id]
                            SetCard(
                                set = set,
                                effectiveImageUrl = effectiveImageUrl,
                                index = index,
                                colors = colors,
                                onClick = { viewModel.openSet(set.id) },
                                showLikes = true,
                                onViewProfile = onViewProfile
                            )
                        }
                        if (state.isLoading) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Lime, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // ── Create sheet ─────────────────────────────────────────────────────────
        if (showCreateSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCreateSheet = false },
                sheetState = createSheetState,
                containerColor = colors.surface,
                dragHandle = {
                    Box(modifier = Modifier.padding(vertical = 12.dp).size(width = 40.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant))
                }
            ) {
                CreateSetSheetContent(
                    colors = colors,
                    onConfirm = { name, desc, imageUrl, type, focus, isPublic ->
                        viewModel.createSet(name, desc, imageUrl, type, focus, isPublic)
                        onSetChanged()
                        scope.launch { createSheetState.hide() }.invokeOnCompletion { showCreateSheet = false }
                    },
                    onDismiss = {
                        scope.launch { createSheetState.hide() }.invokeOnCompletion { showCreateSheet = false }
                    }
                )
            }
        }

        // ── Detail overlay ───────────────────────────────────────────────────────
        AnimatedVisibility(
            visible = selectedSetId != null,
            enter = slideInVertically(animationSpec = tween(360)) { it },
            exit = slideOutVertically(animationSpec = tween(300)) { it }
        ) {
            lastSelectedId?.let { id ->
                TrainingSetDetailScreen(
                    setId = id,
                    onBack = { viewModel.closeSet(); viewModel.refreshAfterEdit() },
                    onStartWorkout = onStartWorkout,
                    onViewProfile = onViewProfile
                )
            }
        }
    }
}

// ── Set card ──────────────────────────────────────────────────────────────────

private fun formatPlanDate(isoDate: String): String {
    return try {
        val ldt = java.time.LocalDateTime.parse(isoDate)
        val formatter = java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)
        ldt.format(formatter)
    } catch (e: Exception) {
        isoDate.take(10)
    }
}

@Composable
private fun SetCard(
    set: TrainingSetDto,
    effectiveImageUrl: String?,
    index: Int,
    colors: AppColors,
    onClick: () -> Unit,
    isCompleted: Boolean = false,
    plannedDate: String? = null,
    showLikes: Boolean = false,
    isOwnSet: Boolean = false,
    onViewProfile: (userId: String) -> Unit = {}
) {
    val blockCount = set.setBlocks.size
    val exerciseCount = set.setBlocks.sumOf { it.exerciseEntries.size }
    val hasImage = !effectiveImageUrl.isNullOrBlank()
    val accent = if (colors.isDark) Lime else com.purefit.app.ui.theme.LimeDark

    val alpha by animateFloatAsState(
        targetValue = if (isCompleted) 0.5f else 1f,
        animationSpec = tween(durationMillis = 280, delayMillis = (index.coerceAtMost(6) * 40)),
        label = "cardAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(if (isOwnSet) Modifier.border(2.dp, Lime.copy(alpha = 0.55f), RoundedCornerShape(18.dp)) else Modifier)
            .background(if (isCompleted) colors.card.copy(alpha = 0.7f) else colors.card)
            .clickable(onClick = onClick)
            .graphicsLayer { this.alpha = alpha }
    ) {
        if (hasImage) {
            Box(modifier = Modifier.fillMaxWidth().height(190.dp)) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(effectiveImageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = set.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.background.copy(0.55f), colors.background.copy(0.92f))
                        )
                    )
                )
                // date + completed badge (top-right)
                if (plannedDate != null) {
                    Row(
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isCompleted) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Lime, modifier = Modifier.size(13.dp))
                        }
                        Text(
                            formatPlanDate(plannedDate),
                            fontSize = 10.sp,
                            color = if (isCompleted) Lime else colors.onBackground.copy(0.7f),
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(colors.background.copy(0.55f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        set.trainingType?.let { TypePill(it, Lime.copy(0.18f), Lime) }
                        set.bodyPartFocus?.let { TypePill(it, colors.background.copy(0.4f), colors.onBackground.copy(0.6f)) }
                    }
                    Text(set.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                    if (!set.description.isNullOrBlank()) {
                        Text(set.description, fontSize = 11.sp, color = colors.onBackground.copy(0.6f), maxLines = 1)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$blockCount ${stringResource(R.string.sets_blocks_label)} · $exerciseCount ${stringResource(R.string.sets_exercises_label)}", fontSize = 10.sp, color = colors.onBackground.copy(0.5f))
                            if (set.setAccessType == "Public") {
                                Text("·", fontSize = 10.sp, color = colors.onBackground.copy(0.4f))
                                Text("${set.totalSessionsCount} ${stringResource(R.string.sets_sessions_label)}", fontSize = 10.sp, color = Lime.copy(0.8f))
                            }
                        }
                        if (showLikes && set.likesCount + set.dislikesCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Default.ThumbUp, null, tint = Lime.copy(0.9f), modifier = Modifier.size(11.dp))
                                    Text("${set.likesCount}", fontSize = 10.sp, color = Lime.copy(0.9f), fontWeight = FontWeight.Medium)
                                }
                                if (set.dislikesCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Default.ThumbDown, null, tint = colors.onBackground.copy(0.4f), modifier = Modifier.size(11.dp))
                                        Text("${set.dislikesCount}", fontSize = 10.sp, color = colors.onBackground.copy(0.4f))
                                    }
                                }
                            }
                        }
                    }
                    if (!set.createdByUsername.isNullOrBlank() && set.createdByUserId != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.clickable { onViewProfile(set.createdByUserId) }
                        ) {
                            CreatorAvatar(set.createdByUsername, set.createdByAvatarUrl, size = 16)
                            Text(set.createdByUsername, fontSize = 10.sp, color = colors.onBackground.copy(0.65f))
                        }
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(set.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                        if (!set.description.isNullOrBlank()) {
                            Text(set.description, fontSize = 11.sp, color = colors.textSecondary, maxLines = 2)
                        }
                    }
                    if (plannedDate != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCompleted) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Lime, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                formatPlanDate(plannedDate),
                                fontSize = 10.sp,
                                color = if (isCompleted) Lime else colors.textSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        Icon(
                            if (set.setAccessType == "Public") Icons.Default.Public else Icons.Default.Lock,
                            contentDescription = null,
                            tint = colors.textHint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    set.trainingType?.let { TypePill(it, Lime.copy(0.12f), Lime) }
                    set.bodyPartFocus?.let { TypePill(it, colors.surfaceVariant, colors.textSecondary) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("$blockCount ${stringResource(R.string.sets_blocks_label)} · $exerciseCount ${stringResource(R.string.sets_exercises_label)}", fontSize = 11.sp, color = colors.textHint)
                        if (set.setAccessType == "Public") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Group, contentDescription = null, tint = Lime, modifier = Modifier.size(12.dp))
                                Text("${set.uniqueUsersCount} ${stringResource(R.string.sets_users_label)} · ${set.totalSessionsCount} ${stringResource(R.string.sets_sessions_label)}", fontSize = 10.sp, color = Lime.copy(0.8f))
                            }
                        }
                    }
                    if (showLikes && set.likesCount + set.dislikesCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Default.ThumbUp, null, tint = Lime.copy(0.9f), modifier = Modifier.size(12.dp))
                                Text("${set.likesCount}", fontSize = 11.sp, color = Lime.copy(0.9f), fontWeight = FontWeight.Medium)
                            }
                            if (set.dislikesCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Icon(Icons.Default.ThumbDown, null, tint = colors.textHint, modifier = Modifier.size(12.dp))
                                    Text("${set.dislikesCount}", fontSize = 11.sp, color = colors.textHint)
                                }
                            }
                        }
                    }
                }
                if (!set.createdByUsername.isNullOrBlank() && set.createdByUserId != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.clickable { onViewProfile(set.createdByUserId) }
                    ) {
                        CreatorAvatar(set.createdByUsername, set.createdByAvatarUrl, size = 16)
                        Text(set.createdByUsername, fontSize = 10.sp, color = colors.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorAvatar(username: String, avatarUrl: String?, size: Int) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.size(size.dp).clip(CircleShape).background(Lime.copy(0.25f)),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(avatarUrl).crossfade(true).build(),
                contentDescription = username,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                username.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                fontSize = (size * 0.5).sp,
                color = Lime,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, colors: AppColors, topSpacing: Boolean = false) {
    Column {
        if (topSpacing) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.surfaceVariant,
                thickness = 1.dp
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun TypePill(label: String, bg: Color, textColor: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(label, fontSize = 10.sp, color = textColor, fontWeight = FontWeight.Medium)
    }
}

// ── Create set sheet ──────────────────────────────────────────────────────────

@Composable
private fun CreateSetSheetContent(
    colors: AppColors,
    onConfirm: (name: String, desc: String?, imageUrl: String?, trainingType: String?, bodyPartFocus: String?, isPublic: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var uploadedImageUrl by remember { mutableStateOf<String?>(null) }
    var isUploading by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf<String?>(null) }
    var selectedFocus by remember { mutableStateOf<String?>(null) }
    var isPublic by remember { mutableStateOf(false) }

    val mediaRepository = remember { MediaRepository(TokenDataStore(context)) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            isUploading = true
            scope.launch {
                uploadedImageUrl = mediaRepository.uploadImage(context, uri)
                isUploading = false
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Lime.copy(alpha = 0.6f), unfocusedBorderColor = colors.surfaceVariant,
        focusedContainerColor = colors.card, unfocusedContainerColor = colors.card,
        focusedTextColor = colors.onBackground, unfocusedTextColor = colors.onBackground, cursorColor = Lime
    )

    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Text(stringResource(R.string.sets_new_workout_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text(stringResource(R.string.sets_name_label), color = colors.textHint) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp), colors = fieldColors
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = description, onValueChange = { description = it },
            label = { Text(stringResource(R.string.sets_description_label), color = colors.textHint) },
            maxLines = 3, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp), colors = fieldColors
        )
        Spacer(Modifier.height(10.dp))

        // Image picker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (uploadedImageUrl != null) 160.dp else 56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.card)
                .border(1.dp, colors.surfaceVariant, RoundedCornerShape(12.dp))
                .clickable(enabled = !isUploading) { imagePicker.launch("image/*") },
            contentAlignment = Alignment.Center
        ) {
            if (uploadedImageUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context).data(uploadedImageUrl).crossfade(true).build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                )
                // change overlay
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            } else if (isUploading) {
                CircularProgressIndicator(color = Lime, modifier = Modifier.size(24.dp))
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.sets_add_image), color = colors.textHint, fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.sets_training_type_label), fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(trainingTypes, key = { it }) { type ->
                val sel = selectedType == type
                val bg by animateColorAsState(if (sel) Lime else colors.surfaceVariant, tween(160), label = "")
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(bg)
                        .clickable { selectedType = if (sel) null else type }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(type, fontSize = 12.sp, color = if (sel) colors.background else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.sets_body_focus_label), fontSize = 12.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(bodyPartFocuses, key = { it }) { focus ->
                val sel = selectedFocus == focus
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(colors.surfaceVariant)
                        .clickable { selectedFocus = if (sel) null else focus }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(focus, fontSize = 12.sp, color = if (sel) Lime else colors.textSecondary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.sets_make_public), fontSize = 14.sp, color = colors.onBackground, modifier = Modifier.weight(1f))
            Switch(
                checked = isPublic, onCheckedChange = { isPublic = it },
                colors = SwitchDefaults.colors(checkedThumbColor = colors.background, checkedTrackColor = Lime, uncheckedThumbColor = colors.textHint, uncheckedTrackColor = colors.surfaceVariant)
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)
            ) { Text(stringResource(R.string.sets_cancel_button)) }
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name, description.takeIf { it.isNotBlank() }, uploadedImageUrl, selectedType, selectedFocus, isPublic) },
                enabled = name.isNotBlank() && !isUploading, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = colors.background, disabledContainerColor = colors.surfaceVariant, disabledContentColor = colors.textHint)
            ) { Text(stringResource(R.string.sets_create_button), fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ── Plan session result sheet ─────────────────────────────────────────────────

@Composable
private fun PlanSessionResultSheet(data: PlanSessionResult, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    val session = data.session
    val accent = Lime

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Lime, modifier = Modifier.size(52.dp))

        Text(
            session.trainingSetName,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Text(
            "${stringResource(R.string.sets_completed_label)} · ${session.start.take(10)}",
            fontSize = 13.sp,
            color = colors.textSecondary
        )

        if (session.durationMinutes != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = Lime, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("${session.durationMinutes} ${stringResource(R.string.sets_session_result_duration)}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }
        }

        if (!data.musclePercentages.isNullOrEmpty()) {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.sets_session_result_muscle_load), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)

                if (data.muscleSvg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card),
                        contentAlignment = Alignment.Center
                    ) {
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
                                val svgHtml = data.muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                                val html = """<!DOCTYPE html><html><head>
                                    <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                    <style>* { -webkit-user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}</style>
                                    </head><body>$svgHtml</body></html>"""
                                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                val sorted = data.musclePercentages.entries.sortedByDescending { it.value }.take(5)
                val maxPct = sorted.firstOrNull()?.value?.takeIf { it > 0f } ?: 1f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sorted.forEach { (muscle, pct) ->
                        val fraction by animateFloatAsState((pct / maxPct).coerceIn(0f, 1f), tween(500), label = "bar")
                        var pulsing by remember { mutableStateOf(false) }
                        val scale by animateFloatAsState(
                            targetValue = if (pulsing) 1.06f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                            finishedListener = { if (pulsing) pulsing = false },
                            label = "pulse_$muscle"
                        )
                        Column(
                            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale).clickable { pulsing = true },
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(muscle.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pct.toInt()}%", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Medium)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                                Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.4f)))))
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = colors.background)
        ) {
            Text(stringResource(R.string.sets_session_result_close), fontWeight = FontWeight.Bold)
        }
    }
}
