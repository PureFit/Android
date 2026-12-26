package com.purefit.app.ui.screens.sets

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.ui.components.ExerciseGifCycler
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.NumWorkoutTitleSmall
import com.purefit.app.ui.theme.SofiaSansFamily
import kotlinx.coroutines.launch

private data class PlanSessionResult(
    val session: TrainingSessionDto,
    val musclePercentages: Map<String, Float>?,
    val muscleSvg: String?
)

private val CardSelectedColor = Color(0xFFF0F0E8)
private val CardSelectedTextColor = Color(0xFF12160A)

private fun planDayLabel(isoDate: String): String {
    return try {
        val ldt = java.time.LocalDateTime.parse(isoDate)
        val today = java.time.LocalDate.now()
        if (ldt.toLocalDate() == today) "Today's plan"
        else {
            val names = mapOf(
                java.time.DayOfWeek.MONDAY    to "Monday",
                java.time.DayOfWeek.TUESDAY   to "Tuesday",
                java.time.DayOfWeek.WEDNESDAY to "Wednesday",
                java.time.DayOfWeek.THURSDAY  to "Thursday",
                java.time.DayOfWeek.FRIDAY    to "Friday",
                java.time.DayOfWeek.SATURDAY  to "Saturday",
                java.time.DayOfWeek.SUNDAY    to "Sunday"
            )
            "${names[ldt.dayOfWeek] ?: ""} plan"
        }
    } catch (_: Exception) { "" }
}

private fun planDoneDayLabel(isoDate: String): String {
    return try {
        val ldt = java.time.LocalDateTime.parse(isoDate)
        val names = mapOf(
            java.time.DayOfWeek.MONDAY    to "Monday",
            java.time.DayOfWeek.TUESDAY   to "Tuesday",
            java.time.DayOfWeek.WEDNESDAY to "Wednesday",
            java.time.DayOfWeek.THURSDAY  to "Thursday",
            java.time.DayOfWeek.FRIDAY    to "Friday",
            java.time.DayOfWeek.SATURDAY  to "Saturday",
            java.time.DayOfWeek.SUNDAY    to "Sunday"
        )
        "Done on ${names[ldt.dayOfWeek] ?: ""}"
    } catch (_: Exception) { "" }
}

private fun estimateDurationMinutes(set: TrainingSetDto): Int {
    val seconds = set.setBlocks.sumOf { block ->
        val activeTime = block.exerciseEntries.size * block.setsCount * 45
        val restBetween = block.restBetweenSetsSeconds * (block.setsCount - 1).coerceAtLeast(0)
        activeTime + restBetween + block.restAfterBlockSeconds
    }
    return (seconds / 60).coerceAtLeast(1)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetsScreen(
    onStartWorkout: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onViewProfile: (userId: String) -> Unit = {},
    onSetChanged: () -> Unit = {},
    onOpenSet: (setId: String) -> Unit = {},
    setDetailRefreshTrigger: Int = 0
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: SetsViewModel = viewModel(factory = SetsViewModel.Factory(context))

    val tab by viewModel.tab.collectAsState()
    val state by viewModel.state.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val exerciseImages by viewModel.exerciseImages.collectAsState()
    val planItems by viewModel.planItems.collectAsState()
    val currentUserId by viewModel.currentUserId.collectAsState()

    LaunchedEffect(setDetailRefreshTrigger) {
        if (setDetailRefreshTrigger > 0) viewModel.refreshAfterEdit()
    }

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

    // Chips state: 0=All, 1=From plan, 2=Mine, 3=Friends
    var selectedChip by remember { mutableIntStateOf(0) }
    LaunchedEffect(tab) {
        selectedChip = when (tab) {
            SetsTab.PLAN -> 1
            SetsTab.MINE -> 2
            SetsTab.BROWSE -> if (selectedChip in listOf(0, 3)) selectedChip else 0
        }
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            last >= total - 3 && state.hasMore && !state.isLoading
        }
    }
    LaunchedEffect(shouldLoadMore) { if (shouldLoadMore) viewModel.loadMore() }

    Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
        Column(modifier = Modifier.fillMaxSize()) {

            // ── Search ────────────────────────────────────────────────────────────
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChange(it) },
                placeholder = {
                    Text("Name or author", color = Color(0xFFA5AB99), fontSize = 14.sp)
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Lime.copy(alpha = 0.5f),
                    unfocusedBorderColor = colors.surfaceVariant,
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedTextColor = colors.onBackground,
                    unfocusedTextColor = colors.onBackground,
                    cursorColor = Lime
                )
            )

            // ── Filter chips: All / From plan / Mine / Friends ───────────────────────
            val chipLabels = listOf("All", "From plan", "Mine", "Friends")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(chipLabels.size) { index ->
                    val isSelected = selectedChip == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (isSelected) CardSelectedColor else colors.surfaceVariant)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                selectedChip = index
                                viewModel.selectTab(
                                    when (index) {
                                        1 -> SetsTab.PLAN
                                        2 -> SetsTab.MINE
                                        else -> SetsTab.BROWSE
                                    }
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            chipLabels[index],
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) CardSelectedTextColor else colors.textSecondary
                        )
                    }
                }
            }

            // ── List ──────────────────────────────────────────────────────────────
            val isPlanTab = tab == SetsTab.PLAN
            val isListEmpty = when {
                isPlanTab -> planItems.isEmpty()
                else -> state.sets.isEmpty() && state.baseSets.isEmpty()
            }

            when {
                state.isLoading && isListEmpty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Lime)
                    }
                }
                isListEmpty -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(40.dp))
                            Text(stringResource(R.string.sets_no_workouts), color = colors.textHint, fontSize = 14.sp)
                            if (tab == SetsTab.MINE) Text(stringResource(R.string.sets_tap_create), color = colors.textHint, fontSize = 12.sp)
                            if (tab == SetsTab.PLAN) Text(stringResource(R.string.sets_no_plan), color = colors.textHint, fontSize = 12.sp)
                        }
                    }
                }
                isPlanTab -> {
                    val incomplete = planItems.filter { !it.isCompleted }.sortedBy { it.startPlannedDate }
                    val completed  = planItems.filter { it.isCompleted }.sortedBy { it.startPlannedDate }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(incomplete, key = { _, it -> it.set.id }) { index, item ->
                            SetCard(
                                set           = item.set,
                                gifImages     = exerciseImages[item.set.id] ?: emptyList(),
                                index         = index,
                                colors        = colors,
                                label         = planDayLabel(item.startPlannedDate),
                                onClick       = { viewModel.openSet(item.set.id) },
                                onViewProfile = onViewProfile
                            )
                        }
                        itemsIndexed(completed, key = { _, it -> it.set.id + "_done" }) { index, item ->
                            SetCard(
                                set           = item.set,
                                gifImages     = exerciseImages[item.set.id] ?: emptyList(),
                                index         = index,
                                colors        = colors,
                                label         = planDoneDayLabel(item.startPlannedDate),
                                isCompleted   = true,
                                onClick           = {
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
                                onViewProfile = onViewProfile
                            )
                        }
                    }
                }
                else -> {
                    val allSets = state.sets + state.baseSets
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(allSets, key = { _, s -> s.id }) { index, set ->
                            val label = when {
                                tab == SetsTab.MINE -> "Mine"
                                set.createdByUsername != null && set.createdByUserId != currentUserId ->
                                    set.createdByUsername
                                else -> "Mine"
                            }
                            SetCard(
                                set                    = set,
                                gifImages              = exerciseImages[set.id] ?: emptyList(),
                                index                  = index,
                                colors                 = colors,
                                label                  = label,
                                onClick                = { onOpenSet(set.id) },
                                onViewProfile          = onViewProfile,
                                showStats              = tab == SetsTab.BROWSE,
                                showEmptyExerciseHint  = tab == SetsTab.MINE && set.setBlocks.sumOf { it.exerciseEntries.size } == 0,
                                onVote                 = if (tab == SetsTab.BROWSE) {
                                    { isLike -> viewModel.voteSet(set.id, isLike) }
                                } else null
                            )
                        }
                        if (state.isLoading && state.hasMore) {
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

    }
}

/** Soft gradient for workout cards: 112°, green → white → purple */
private val SetCardGradient: Brush
    @Composable get() {
        // 112° measured from Y-axis clockwise ≈ 22° from X-axis
        // Approximated as top-left → bottom-right with slight rotation
        val rad = Math.toRadians(112.0)
        val dx = kotlin.math.sin(rad).toFloat()
        val dy = kotlin.math.cos(rad).toFloat()
        return Brush.linearGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFDDF58A),
                0.30f to Color(0xFFF3FBD3),
                0.50f to Color(0xFFFFFFFF),
                0.70f to Color(0xFFEDE3FF),
                1.00f to Color(0xFFC3A6FF)
            ),
            start = Offset.Zero,
            end   = Offset(dx * 1000f, dy * 1000f)
        )
    }

// ── Set card ──────────────────────────────────────────────────────────────────

@Composable
private fun SetCard(
    set: TrainingSetDto,
    index: Int,
    colors: AppColors,
    label: String,
    gifImages: List<String>,
    onClick: () -> Unit,
    isCompleted: Boolean = false,
    showStats: Boolean = false,
    showEmptyExerciseHint: Boolean = false,
    onVote: ((isLike: Boolean) -> Unit)? = null,
    onViewProfile: (userId: String) -> Unit = {}
) {
    val exerciseCount = set.setBlocks.sumOf { it.exerciseEntries.size }
    val hasCustomImage = !set.imageUrl.isNullOrBlank()

    val alpha by animateFloatAsState(
        targetValue    = if (isCompleted) 0.5f else 1f,
        animationSpec  = tween(durationMillis = 280, delayMillis = (index.coerceAtMost(6) * 40)),
        label          = "cardAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 10.dp)
            .graphicsLayer { this.alpha = alpha }
    ) {
        if (hasCustomImage) {
            // ── Вид Б: обложка автора на всю карточку ────────────────────────
            CoverCard(
                set           = set,
                index         = index,
                gifImages     = gifImages,
                exerciseCount = exerciseCount,
                showStats     = showStats,
                onVote        = onVote,
                onViewProfile = onViewProfile,
                onClick       = onClick
            )
        } else {
            // ── Вид А: белая карточка с гифкой справа ────────────────────────
            WhiteCard(
                set                   = set,
                index                 = index,
                label                 = label,
                gifImages             = gifImages,
                exerciseCount         = exerciseCount,
                showStats             = showStats,
                showEmptyExerciseHint = showEmptyExerciseHint,
                onVote                = onVote,
                onViewProfile         = onViewProfile,
                onClick               = onClick,
                colors                = colors
            )
        }
    }
}

@Composable
private fun WhiteCard(
    set: TrainingSetDto,
    index: Int,
    label: String,
    gifImages: List<String>,
    exerciseCount: Int,
    showStats: Boolean,
    showEmptyExerciseHint: Boolean,
    onVote: ((isLike: Boolean) -> Unit)?,
    onViewProfile: (userId: String) -> Unit,
    onClick: () -> Unit,
    colors: AppColors
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue   = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 800f),
        label         = "cardPress"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .height(150.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(SetCardGradient)
            .clickable(
                interactionSource = interactionSource,
                indication        = null,
                onClick           = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left column: title up to 178 dp wide
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 178.dp)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (label.isNotBlank()) {
                    Text(label, fontSize = 13.sp, color = Color(0xFF565D4B))
                }
                // Auto-shrink title: 31 sp down to 25 sp
                var titleFontSize by remember { mutableStateOf(31.sp) }
                Text(
                    text      = set.name,
                    style     = NumWorkoutTitleSmall.copy(fontSize = titleFontSize, lineHeight = titleFontSize * 0.9),
                    color     = Color(0xFF12160A),
                    maxLines  = 3,
                    overflow  = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (result.hasVisualOverflow && titleFontSize > 25.sp) {
                            titleFontSize = 25.sp
                        }
                    }
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text     = cardSubtitle(set, exerciseCount, hasPlannedDate = label.contains("plan")),
                    fontSize = 14.sp,
                    color    = Color(0xFF565D4B)
                )
                if (showStats) {
                    Spacer(Modifier.height(2.dp))
                    CardFooterRow(
                        set           = set,
                        showStats     = true,
                        colors        = colors,
                        onViewProfile = onViewProfile,
                        onVote        = onVote,
                        darkMode      = false
                    )
                }
            }

            // Right: exercise image 150 x 134
            when {
                showEmptyExerciseHint -> {
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .height(134.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x1AF5F5F3)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.FitnessCenter, null, tint = Color(0xFFB0B8A8), modifier = Modifier.size(28.dp))
                            Text(
                                "Add\nexercises",
                                fontSize  = 11.sp,
                                color     = Color(0xFF8A9A80),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                gifImages.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .width(150.dp)
                            .height(134.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x1AF5F5F3)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.FitnessCenter, null, tint = Color(0xFFB0B8A8), modifier = Modifier.size(32.dp))
                    }
                }
                gifImages.size == 1 -> {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(gifImages[0])
                            .crossfade(true)
                            .build(),
                        contentDescription = set.name,
                        contentScale       = ContentScale.Fit,
                        modifier           = Modifier
                            .width(150.dp)
                            .height(134.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                else -> {
                    ExerciseGifCycler(
                        images       = gifImages,
                        modifier     = Modifier
                            .width(150.dp)
                            .height(134.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        startDelayMs = index.toLong() * 300L,
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverCard(
    set: TrainingSetDto,
    index: Int,
    gifImages: List<String>,
    exerciseCount: Int,
    showStats: Boolean,
    onVote: ((isLike: Boolean) -> Unit)?,
    onViewProfile: (userId: String) -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(208.dp)
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onClick)
    ) {
        // Cover photo
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(set.imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = set.name,
            contentScale       = ContentScale.Crop,
            modifier           = Modifier.fillMaxSize()
        )
        // Gradient: dark top → transparent middle → dark bottom
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f   to Color.Black.copy(alpha = 0.45f),
                        0.4f to Color.Transparent,
                        1f   to Color.Black.copy(alpha = 0.88f)
                    )
                )
            )
        )

        // Top row: author + exercise thumbnails
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!set.createdByUsername.isNullOrBlank()) {
                Row(
                    modifier = Modifier.clickable(
                        enabled           = set.createdByUserId != null,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null
                    ) { set.createdByUserId?.let { onViewProfile(it) } },
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CreatorAvatar(username = set.createdByUsername, avatarUrl = set.createdByAvatarUrl, size = 22)
                    Text(
                        set.createdByUsername,
                        fontSize = 12.sp,
                        color    = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            // Up to 3 exercise thumbnails + "+N"
            if (gifImages.isNotEmpty()) {
                val visibleImages = gifImages.take(3)
                val extra = (gifImages.size - 3).coerceAtLeast(0)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    visibleImages.forEach { imageUrl ->
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.15f))
                        ) {
                            AsyncImage(
                                model            = ImageRequest.Builder(LocalContext.current).data(imageUrl).crossfade(false).build(),
                                contentDescription = null,
                                contentScale     = ContentScale.Crop,
                                modifier         = Modifier.fillMaxSize()
                            )
                        }
                    }
                    if (extra > 0) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+$extra", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }

        // Bottom: name + subtitle + stats
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text       = set.name,
                fontFamily = SofiaSansFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize   = 42.sp,
                lineHeight = (42 * 0.9f).sp,
                color      = Color.White,
                maxLines   = 2,
                overflow   = TextOverflow.Ellipsis
            )
            val subtitle = buildCoverSubtitle(set, exerciseCount)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 13.sp, color = Color.White.copy(alpha = 0.8f))
            }
            if (showStats) {
                Spacer(Modifier.height(2.dp))
                CoverStatsRow(set = set, onVote = onVote)
            }
        }
    }
}

@Composable
private fun CoverStatsRow(set: TrainingSetDto, onVote: ((Boolean) -> Unit)?) {
    Row(
        modifier          = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onVote != null) {
            val isLiked    = set.userVote == "Like"
            val isDisliked = set.userVote == "Dislike"
            Row(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null
                ) { onVote(true) },
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                    null,
                    tint     = if (isLiked) Lime else Color.White.copy(0.7f),
                    modifier = Modifier.size(14.dp)
                )
                if (set.likesCount > 0) Text(formatCount(set.likesCount), fontSize = 12.sp, color = if (isLiked) Lime else Color.White.copy(0.7f))
            }
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication        = null
                ) { onVote(false) },
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    if (isDisliked) Icons.Default.ThumbDown else Icons.Outlined.ThumbDown,
                    null,
                    tint     = if (isDisliked) Color(0xFFFF7A3D) else Color.White.copy(0.7f),
                    modifier = Modifier.size(14.dp)
                )
                if (set.dislikesCount > 0) Text(formatCount(set.dislikesCount), fontSize = 12.sp, color = if (isDisliked) Color(0xFFFF7A3D) else Color.White.copy(0.7f))
            }
        }
        Spacer(Modifier.weight(1f))
        if (set.uniqueUsersCount > 0) {
            Text("${formatCount(set.uniqueUsersCount)} completed", fontSize = 12.sp, color = Color.White.copy(0.7f))
        }
    }
}

private fun buildCoverSubtitle(set: TrainingSetDto, exerciseCount: Int): String {
    val parts = listOfNotNull(
        dominantBodyPart(set),
        "${estimateDurationMinutes(set)} min",
        if (exerciseCount > 0) "$exerciseCount ${exerciseCountLabel(exerciseCount)}" else null
    )
    return parts.joinToString(" · ")
}

private fun dominantBodyPart(set: TrainingSetDto): String? {
    val bodyParts = set.bodyPartPercentages?.takeIf { it.isNotEmpty() }
    if (bodyParts != null) {
        val dominant = bodyParts.maxByOrNull { it.value }?.key ?: return null
        return translateBodyPart(dominant)
    }
    return set.bodyPartFocus?.takeIf { it.isNotBlank() }?.let { translateBodyPart(it) }
}

private fun translateBodyPart(key: String): String = when (key.lowercase()) {
    "chest"                       -> "Chest"
    "back"                        -> "Back"
    "legs", "leg"                 -> "Legs"
    "shoulders", "shoulder"       -> "Shoulders"
    "arms", "arm"                 -> "Arms"
    "core", "abs"                 -> "Core"
    "cardio"                      -> "Cardio"
    "fullbody", "full body", "full_body" -> "Full body"
    "glutes"                      -> "Glutes"
    "calves"                      -> "Calves"
    else                          -> key
}

private fun formatCount(n: Int): String = when {
    n >= 10_000 -> "${n / 1000}k"
    n >= 1_000  -> "${n / 1000}.${(n % 1000) / 100}k"
    else        -> n.toString()
}

private fun translateTrainingType(type: String): String = when (type) {
    "Strength"    -> "Strength"
    "Hypertrophy" -> "Hypertrophy"
    "Cardio"      -> "Cardio"
    "Mobility"    -> "Mobility"
    else          -> type
}

@Composable
private fun CardFooterRow(
    set: TrainingSetDto,
    showStats: Boolean,
    colors: AppColors,
    darkMode: Boolean,
    onViewProfile: (userId: String) -> Unit,
    onVote: ((isLike: Boolean) -> Unit)?
) {
    val textColor = if (darkMode) colors.onBackground.copy(0.65f) else colors.textSecondary

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ── Author ──────────────────────────────────────────────────────────
        if (!set.createdByUsername.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .clickable(
                        enabled           = set.createdByUserId != null,
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null
                    ) { set.createdByUserId?.let { onViewProfile(it) } },
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CreatorAvatar(
                    username  = set.createdByUsername,
                    avatarUrl = set.createdByAvatarUrl,
                    size      = 20
                )
                Text(
                    set.createdByUsername,
                    fontSize = 12.sp,
                    color    = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // ── Stats ────────────────────────────────────────────────────────────
        if (showStats) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // People who did it
                if (set.uniqueUsersCount > 0) {
                    Row(
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint     = textColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            formatCount(set.uniqueUsersCount),
                            fontSize = 12.sp,
                            color    = textColor
                        )
                    }
                }

                // Like button
                if (onVote != null) {
                    val isLiked = set.userVote == "Like"
                    Row(
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication        = null
                        ) { onVote(true) },
                        verticalAlignment     = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            if (isLiked) Icons.Default.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = null,
                            tint     = if (isLiked) Lime else textColor,
                            modifier = Modifier.size(14.dp)
                        )
                        if (set.likesCount > 0) {
                            Text(
                                formatCount(set.likesCount),
                                fontSize = 12.sp,
                                color    = if (isLiked) Lime else textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun cardSubtitle(set: TrainingSetDto, exerciseCount: Int, hasPlannedDate: Boolean): String {
    val durationPart = if (hasPlannedDate && exerciseCount > 0) {
        "${estimateDurationMinutes(set)} min"
    } else null
    val focusPart = set.bodyPartFocus?.takeIf { it.isNotBlank() }
    val countPart = if (exerciseCount > 0) {
        "$exerciseCount ${exerciseCountLabel(exerciseCount)}"
    } else null

    return listOfNotNull(durationPart ?: focusPart, countPart).joinToString(", ")
}

private fun exerciseCountLabel(count: Int): String = when {
    count == 1 -> "exercise"
    else -> "exercises"
}

// ── Helpers ───────────────────────────────────────────────────────────────────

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
private fun TypePill(label: String, bg: Color, textColor: Color) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(label, fontSize = 10.sp, color = textColor, fontWeight = FontWeight.Medium)
    }
}

// ── Plan session result sheet ─────────────────────────────────────────────────

@Composable
private fun PlanSessionResultSheet(data: PlanSessionResult, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    val session = data.session
    var showMuscleMap by remember { mutableStateOf(false) }

    if (showMuscleMap && !data.musclePercentages.isNullOrEmpty()) {
        com.purefit.app.ui.components.MuscleMapSheet(
            data = com.purefit.app.ui.components.MuscleMapData.Load(
                percentages = data.musclePercentages,
                subtitle = session.trainingSetName,
                svg = data.muscleSvg
            ),
            onDismiss = { showMuscleMap = false }
        )
    }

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
                            .background(colors.card)
                            .clickable { showMuscleMap = true },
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(muscle.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pct.toInt()}%", fontSize = 12.sp, color = Lime, fontWeight = FontWeight.Medium)
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                                Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Brush.horizontalGradient(listOf(Lime, Lime.copy(alpha = 0.4f)))))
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
