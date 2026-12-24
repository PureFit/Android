package com.purefit.app.ui.screens.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.Error
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogScreen(
    onStartWorkout: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onViewProfile: (userId: String) -> Unit = {},
    onSetChanged: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: CatalogViewModel = viewModel(factory = CatalogViewModel.Factory(context))
    val catalog by viewModel.catalog.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val selectedExerciseId by viewModel.selectedExerciseId.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()

    var lastSelectedId by remember { mutableStateOf<String?>(null) }
    if (selectedExerciseId != null) lastSelectedId = selectedExerciseId

    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var addToSetExercise by remember { mutableStateOf<com.purefit.app.data.api.models.ExerciseDto?>(null) }
    var openSetId by remember { mutableStateOf<String?>(null) }

    val gridState = rememberLazyGridState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = gridState.layoutInfo.totalItemsCount
            lastVisible >= total - 4 && catalog.hasNextPage && !catalog.isLoadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            // ── Header: tab switcher ──────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .padding(3.dp)
            ) {
                CatalogTab.entries.forEach { tab ->
                    val selected = selectedTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) colors.card else Color.Transparent)
                            .clickable { viewModel.selectTab(tab) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when (tab) {
                                CatalogTab.EXERCISES -> stringResource(R.string.catalog_tab_exercises)
                                CatalogTab.SETS -> stringResource(R.string.catalog_tab_sets)
                            },
                            color = if (selected) colors.onBackground else colors.textHint,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            when (selectedTab) {
                CatalogTab.EXERCISES -> {
                    // ── Search + Filter row ───────────────────────────────────
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = filters.searchQuery,
                            onValueChange = { viewModel.onSearchQueryChange(it) },
                            placeholder = { Text(stringResource(R.string.catalog_search), color = colors.textHint, fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
                            },
                            trailingIcon = {
                                if (filters.searchQuery.isNotBlank()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(16.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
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

                        Box {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (filters.activeCount > 0) Lime.copy(alpha = 0.15f) else colors.card)
                                    .clickable { showFilterSheet = true },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Tune,
                                    contentDescription = stringResource(R.string.catalog_filters),
                                    tint = if (filters.activeCount > 0) Lime else colors.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (filters.activeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Lime),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = filters.activeCount.toString(),
                                        color = colors.background,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // ── Active filter chips ───────────────────────────────────
                    ActiveFilterChips(filters = filters, viewModel = viewModel, colors = colors)

                    Spacer(Modifier.height(8.dp))

                    // ── Exercise grid ─────────────────────────────────────────
                    when {
                        catalog.isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Lime)
                            }
                        }
                        catalog.exercises.isEmpty() && !catalog.isLoading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.SearchOff, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(12.dp))
                                    Text(stringResource(R.string.catalog_no_exercises), color = colors.textHint, fontSize = 15.sp)
                                }
                            }
                        }
                        else -> {
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(2),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(catalog.exercises, key = { it.id }) { exercise ->
                                    ExerciseCard(
                                        exercise = exercise,
                                        colors = colors,
                                        onClick = { viewModel.selectExercise(exercise.id) },
                                        onAddToSet = { addToSetExercise = exercise }
                                    )
                                }
                                if (catalog.isLoadingMore) {
                                    item {
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(80.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(color = Lime, modifier = Modifier.size(24.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                CatalogTab.SETS -> {
                    com.purefit.app.ui.screens.sets.SetsScreen(onStartWorkout = onStartWorkout, onViewProfile = onViewProfile, onSetChanged = onSetChanged)
                }
            }
        }

        // ── Add to Set sheet ──────────────────────────────────────────────────
        addToSetExercise?.let { ex ->
            com.purefit.app.ui.components.AddToSetSheet(
                exerciseId = ex.id,
                exerciseName = ex.name,
                exerciseGifUrl = ex.gifUrl,
                exerciseTypes = ex.exerciseTypes,
                allowsWeight = ex.allowsWeight,
                onDismiss = { addToSetExercise = null },
                onGoToSet = { setId -> addToSetExercise = null; openSetId = setId }
            )
        }

        // ── Filter bottom sheet ───────────────────────────────────────────────
        if (showFilterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showFilterSheet = false },
                sheetState = sheetState,
                containerColor = colors.surface,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .size(width = 40.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.surfaceVariant)
                    )
                }
            ) {
                FilterSheetContent(
                    filters = filters,
                    viewModel = viewModel,
                    colors = colors,
                    onDone = {
                        scope.launch { sheetState.hide() }
                            .invokeOnCompletion { showFilterSheet = false }
                    }
                )
            }
        }

        // ── Training set detail overlay ───────────────────────────────────────
        BackHandler(enabled = openSetId != null) {
            openSetId = null
        }
        AnimatedVisibility(
            visible = openSetId != null,
            enter = slideInVertically(animationSpec = tween(360)) { it },
            exit  = slideOutVertically(animationSpec = tween(300)) { it }
        ) {
            openSetId?.let { setId ->
                com.purefit.app.ui.screens.sets.TrainingSetDetailScreen(
                    setId = setId,
                    onBack = { openSetId = null },
                    onStartWorkout = onStartWorkout
                )
            }
        }

        // ── Exercise detail overlay ───────────────────────────────────────────
        BackHandler(enabled = selectedExerciseId != null) {
            viewModel.selectExercise(null)
        }

        AnimatedVisibility(
            visible = selectedExerciseId != null,
            enter = slideInVertically(animationSpec = tween(360)) { it },
            exit  = slideOutVertically(animationSpec = tween(300)) { it }
        ) {
            lastSelectedId?.let { id ->
                ExerciseDetailScreen(
                    exerciseId = id,
                    onBack = { viewModel.selectExercise(null) },
                    onExerciseSelect = { viewModel.selectExercise(it) }
                )
            }
        }
    }
}

// ── Active filter chips ───────────────────────────────────────────────────────

@Composable
private fun ActiveFilterChips(filters: FilterState, viewModel: CatalogViewModel, colors: AppColors) {
    val bp = filters.selectedBodyPart
    val mu = filters.selectedMuscle
    val eq = filters.selectedEquipment
    val ca = filters.selectedCategory
    if (bp == null && mu == null && eq == null && ca == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (bp != null) ActiveChip(stringResource(R.string.catalog_chip_body, bp)) { viewModel.selectBodyPart(null) }
        if (mu != null) ActiveChip(stringResource(R.string.catalog_chip_muscle, mu)) { viewModel.selectMuscle(null) }
        if (eq != null) ActiveChip(stringResource(R.string.catalog_chip_equipment, eq)) { viewModel.selectEquipment(null) }
        if (ca != null) ActiveChip(stringResource(R.string.catalog_chip_category, ca)) { viewModel.selectCategory(null) }
    }
}

@Composable
private fun ActiveChip(label: String, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Lime.copy(alpha = 0.12f))
            .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(Lime.copy(alpha = 0.2f))
                .clickable { onRemove() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = null, tint = Lime, modifier = Modifier.size(10.dp))
        }
    }
}

// ── Filter sheet content ──────────────────────────────────────────────────────

@Composable
private fun FilterSheetContent(
    filters: FilterState,
    viewModel: CatalogViewModel,
    colors: AppColors,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.catalog_filters), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            if (filters.activeCount > 0) {
                TextButton(onClick = { viewModel.clearFilters() }) {
                    Text(stringResource(R.string.catalog_clear_all), color = Error, fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        FilterSection(title = stringResource(R.string.catalog_filter_body), colors = colors) {
            FilterChipGroup(
                items = filters.bodyParts.map { it.name },
                selected = filters.selectedBodyPart,
                colors = colors,
                onSelect = { viewModel.selectBodyPart(if (filters.selectedBodyPart == it) null else it) }
            )
        }

        FilterSection(title = stringResource(R.string.catalog_filter_category), colors = colors) {
            FilterChipGroup(
                items = filters.categories,
                selected = filters.selectedCategory,
                colors = colors,
                onSelect = { viewModel.selectCategory(if (filters.selectedCategory == it) null else it) }
            )
        }

        FilterSection(title = stringResource(R.string.catalog_filter_muscle), colors = colors) {
            FilterChipGroup(
                items = filters.muscles.map { it.name },
                selected = filters.selectedMuscle,
                colors = colors,
                onSelect = { viewModel.selectMuscle(if (filters.selectedMuscle == it) null else it) }
            )
        }

        FilterSection(title = stringResource(R.string.catalog_filter_equipment), colors = colors) {
            FilterChipGroup(
                items = filters.equipments.map { it.name },
                selected = filters.selectedEquipment,
                colors = colors,
                onSelect = { viewModel.selectEquipment(if (filters.selectedEquipment == it) null else it) }
            )
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Lime)
        ) {
            Text(
                text = if (filters.activeCount > 0) "${stringResource(R.string.catalog_show_results)} ${stringResource(R.string.catalog_active_count, filters.activeCount)}" else stringResource(R.string.catalog_show_results),
                color = colors.background,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
private fun FilterSection(title: String, colors: AppColors, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(title, color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipGroup(
    items: List<String>,
    selected: String?,
    colors: AppColors,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSelected = selected?.equals(item, ignoreCase = true) == true
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) Lime.copy(alpha = 0.2f) else colors.surfaceVariant)
                    .clickable { onSelect(item) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = item.replaceFirstChar { it.uppercase() },
                    color = if (isSelected) Lime else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

// ── Exercise card ─────────────────────────────────────────────────────────────

@Composable
private fun ExerciseCard(
    exercise: ExerciseDto,
    colors: AppColors,
    onClick: () -> Unit,
    onAddToSet: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .clickable(onClick = onClick)
    ) {
        Box {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(exercise.gifUrl?.takeIf { it.isNotBlank() })
                    .crossfade(true)
                    .build(),
                contentDescription = exercise.name,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(R.drawable.ic_exercise_placeholder),
                error = painterResource(R.drawable.ic_exercise_placeholder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            )
            // Add to Set button
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .clip(androidx.compose.foundation.shape.CircleShape)
                    .background(Lime)
                    .clickable(onClick = onAddToSet),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Add to workout",
                    tint = colors.background,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = exercise.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 2,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ExerciseTypeBadge(exercise.category, small = true)
                if (exercise.bodyParts.isNotEmpty()) {
                    ExerciseBodyPartBadge(exercise.bodyParts.first(), colors)
                }
            }
        }
    }
}

@Composable
private fun ExerciseBodyPartBadge(bodyPart: String, colors: AppColors) {
    Text(
        text = bodyPart.replaceFirstChar { it.uppercase() },
        fontSize = 10.sp,
        color = colors.textSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(colors.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
