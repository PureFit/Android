package com.purefit.app.ui.screens.sets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.ui.screens.catalog.ExerciseDetailScreen
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.Error
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExercisePickerScreen(
    onBack: () -> Unit,
    onConfirm: (List<ExerciseDto>) -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: ExercisePickerViewModel = viewModel(
        factory = ExercisePickerViewModel.Factory(context)
    )

    val catalog by viewModel.catalog.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()

    var showFilterSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var detailExerciseId by remember { mutableStateOf<String?>(null) }
    var lastDetailId by remember { mutableStateOf<String?>(null) }
    if (detailExerciseId != null) lastDetailId = detailExerciseId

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

    Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {

        Column(modifier = Modifier.fillMaxSize()) {

            // ── Top bar ───────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = null,
                        tint = colors.onBackground
                    )
                }
                Text(
                    "Выбрать упражнения",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }

            // ── Search + Filter row ───────────────────────────────────────────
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
                    placeholder = {
                        Text("Поиск упражнений", color = colors.textHint, fontSize = 14.sp)
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.textHint,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (filters.searchQuery.isNotBlank()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = null,
                                    tint = colors.textHint,
                                    modifier = Modifier.size(16.dp)
                                )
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
                            contentDescription = "Фильтры",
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

            // ── Muscle quick chips ────────────────────────────────────────────
            if (filters.bodyParts.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                ) {
                    item {
                        val isAll = filters.selectedBodyPart == null
                        PickerChip(label = "Все", selected = isAll) {
                            viewModel.selectBodyPart(null)
                        }
                    }
                    items(filters.bodyParts, key = { it.id }) { bp ->
                        val label = bp.nameRu?.takeIf { it.isNotBlank() }
                            ?: bp.name.replaceFirstChar { it.uppercase() }
                        val isSelected = filters.selectedBodyPart?.equals(bp.name, ignoreCase = true) == true
                        PickerChip(label = label, selected = isSelected) {
                            viewModel.selectBodyPart(if (isSelected) null else bp.name)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // ── Exercise grid ─────────────────────────────────────────────────
            Box(modifier = Modifier.weight(1f)) {
                when {
                    catalog.isLoading -> {
                        // Shimmer placeholders
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (selectedIds.isNotEmpty()) 120.dp else 8.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(10) {
                                ShimmerExerciseCard(colors = colors)
                            }
                        }
                    }

                    catalog.error != null && catalog.exercises.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.WifiOff,
                                contentDescription = null,
                                tint = colors.textHint,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Нет соединения с сервером",
                                color = colors.textHint,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceVariant)
                                    .clickable { viewModel.loadExercises(reset = true) }
                                    .padding(horizontal = 24.dp, vertical = 10.dp)
                            ) {
                                Text("Повторить", color = colors.onBackground, fontSize = 14.sp)
                            }
                        }
                    }

                    catalog.exercises.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "Упражнения не найдены",
                                color = colors.textHint,
                                fontSize = 15.sp
                            )
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = if (selectedIds.isNotEmpty()) 120.dp else 8.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(catalog.exercises, key = { it.id }) { exercise ->
                                val selectionIndex = selectedIds[exercise.id]
                                PickerExerciseCard(
                                    exercise = exercise,
                                    selectionIndex = selectionIndex,
                                    colors = colors,
                                    onClick = { viewModel.toggleSelection(exercise) },
                                    onLongPress = { detailExerciseId = exercise.id }
                                )
                            }
                            if (catalog.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(80.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = Lime,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Bottom selection panel ────────────────────────────────────
                if (selectedIds.isNotEmpty()) {
                    SelectionPanel(
                        selectedIds = selectedIds,
                        allExercises = catalog.exercises,
                        colors = colors,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        onRemove = { viewModel.removeSelection(it) },
                        onConfirm = { onConfirm(viewModel.getSelectedExercises()) }
                    )
                }
            }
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
                PickerFilterSheetContent(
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

        // ── Exercise detail overlay ───────────────────────────────────────────
        BackHandler(enabled = detailExerciseId != null) {
            detailExerciseId = null
        }
        AnimatedVisibility(
            visible = detailExerciseId != null,
            enter = slideInVertically(tween(360)) { it },
            exit = slideOutVertically(tween(300)) { it }
        ) {
            lastDetailId?.let { id ->
                ExerciseDetailScreen(
                    exerciseId = id,
                    onBack = { detailExerciseId = null },
                    onExerciseSelect = { detailExerciseId = it }
                )
            }
        }
    }
}

// ── Picker exercise card ──────────────────────────────────────────────────────

@Composable
private fun PickerExerciseCard(
    exercise: ExerciseDto,
    selectionIndex: Int?,
    colors: AppColors,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val isSelected = selectionIndex != null
    // Gradient theme uses deep purple (#241F40 solid); dark theme uses original dark (#2B2F27)
    val darkBottom = if (colors.background == Color(0xFF0F0B26)) Color(0xFF241F40) else Color(0xFF2B2F27)
    val displayName = exercise.nameRu ?: exercise.name
    val bodyPartLabel = (exercise.bodyPartsRu.firstOrNull()?.takeIf { it.isNotBlank() }
        ?: exercise.bodyParts.firstOrNull())
        ?.replaceFirstChar { it.uppercase() }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .then(
                if (isSelected) Modifier.border(3.dp, Lime, RoundedCornerShape(22.dp))
                else Modifier
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongPress() }
                )
            }
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(Color.White)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(exercise.gifUrl?.takeIf { it.isNotBlank() })
                        .crossfade(120)
                        .memoryCacheKey(exercise.gifUrl)
                        .diskCacheKey(exercise.gifUrl)
                        .build(),
                    contentDescription = displayName,
                    contentScale = ContentScale.Fit,
                    error = painterResource(R.drawable.ic_exercise_placeholder),
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(darkBottom)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = displayName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF2F4EC),
                    maxLines = 2,
                    lineHeight = 17.sp
                )
                if (bodyPartLabel != null) {
                    Text(text = bodyPartLabel, fontSize = 12.sp, color = Lime)
                }
            }
        }

        // Selection badge
        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Lime),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = selectionIndex.toString(),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF12160A)
                )
            }
        }
    }
}

// ── Selection bottom panel ────────────────────────────────────────────────────

@Composable
private fun SelectionPanel(
    selectedIds: LinkedHashMap<String, Int>,
    allExercises: List<ExerciseDto>,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onRemove: (String) -> Unit,
    onConfirm: () -> Unit
) {
    val count = selectedIds.size
    // Build ordered list for thumbnails
    val orderedExercises = selectedIds.entries
        .sortedBy { it.value }
        .mapNotNull { (id, _) -> allExercises.firstOrNull { it.id == id } }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, colors.background.copy(alpha = 0.97f))
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Thumbnails row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            items(orderedExercises, key = { it.id }) { exercise ->
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onRemove(exercise.id) }
                ) {
                    if (!exercise.gifUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(exercise.gifUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                (exercise.nameRu ?: exercise.name).firstOrNull()
                                    ?.uppercaseChar()?.toString() ?: "?",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        }
                    }
                    // Remove "×" badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(colors.background.copy(alpha = 0.85f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "×",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                    }
                }
            }
        }

        // Confirm button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Lime)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onConfirm
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Разложить $count по блокам",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = Color(0xFF12160A)
            )
        }
    }
}

// ── Shimmer placeholder card ──────────────────────────────────────────────────

@Composable
private fun ShimmerExerciseCard(colors: AppColors) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(colors.card)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(colors.surfaceVariant)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceVariant)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.5f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colors.surfaceVariant)
            )
        }
    }
}

// ── Filter sheet ──────────────────────────────────────────────────────────────

@Composable
private fun PickerChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val selectedColor = Color(0xFFF0F0E8)
    val selectedTextColor = Color(0xFF12160A)
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (selected) selectedColor else colors.surfaceVariant)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) selectedTextColor else colors.textSecondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerFilterSheetContent(
    filters: PickerFilterState,
    viewModel: ExercisePickerViewModel,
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
            Text(
                "Фильтры",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
            if (filters.activeCount > 0) {
                TextButton(onClick = { viewModel.clearFilters() }) {
                    Text("Сбросить всё", color = Error, fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        PickerFilterSection(title = "Группа мышц", colors = colors) {
            PickerFilterChipGroup(
                items = filters.bodyParts.map { it.nameRu?.takeIf { n -> n.isNotBlank() } ?: it.name },
                rawItems = filters.bodyParts.map { it.name },
                selected = filters.selectedBodyPart,
                colors = colors,
                onSelect = { raw -> viewModel.selectBodyPart(if (filters.selectedBodyPart == raw) null else raw) }
            )
        }

        PickerFilterSection(title = "Категория", colors = colors) {
            PickerFilterChipGroup(
                items = filters.categories,
                rawItems = filters.categories,
                selected = filters.selectedCategory,
                colors = colors,
                onSelect = { raw -> viewModel.selectCategory(if (filters.selectedCategory == raw) null else raw) }
            )
        }

        PickerFilterSection(title = "Снаряжение", colors = colors) {
            PickerFilterChipGroup(
                items = filters.equipments.map { it.nameRu?.takeIf { n -> n.isNotBlank() } ?: it.name },
                rawItems = filters.equipments.map { it.name },
                selected = filters.selectedEquipment,
                colors = colors,
                onSelect = { raw -> viewModel.selectEquipment(if (filters.selectedEquipment == raw) null else raw) }
            )
        }

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Lime)
        ) {
            val label = if (filters.activeCount > 0)
                "Показать упражнения (${filters.activeCount})" else "Показать упражнения"
            Text(label, color = Color(0xFF12160A), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

@Composable
private fun PickerFilterSection(title: String, colors: AppColors, content: @Composable () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Text(title, color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerFilterChipGroup(
    items: List<String>,
    rawItems: List<String>,
    selected: String?,
    colors: AppColors,
    onSelect: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEachIndexed { i, label ->
            val raw = rawItems.getOrElse(i) { label }
            val isSelected = selected?.equals(raw, ignoreCase = true) == true
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) Lime.copy(alpha = 0.2f) else colors.surfaceVariant)
                    .clickable { onSelect(raw) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = label.replaceFirstChar { it.uppercase() },
                    color = if (isSelected) Lime else colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}
