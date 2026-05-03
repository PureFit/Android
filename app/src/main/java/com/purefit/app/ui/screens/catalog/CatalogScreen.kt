package com.purefit.app.ui.screens.catalog

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.ui.theme.*

@Composable
fun CatalogScreen() {
    val context = LocalContext.current
    val viewModel: CatalogViewModel = viewModel(factory = CatalogViewModel.Factory(context))
    val catalog by viewModel.catalog.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val selectedExerciseId by viewModel.selectedExerciseId.collectAsState()

    // Keep last non-null id so the screen stays visible during exit animation
    var lastSelectedId by remember { mutableStateOf<String?>(null) }
    if (selectedExerciseId != null) lastSelectedId = selectedExerciseId

    val gridState = rememberLazyGridState()

    // Load more when near end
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
            .background(Black)
    ) {
        // Header
        Text(
            text = "Exercise Catalog",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)
        )

        // Filter chips row
        FilterChipsRow(filters = filters, viewModel = viewModel)

        Spacer(Modifier.height(8.dp))

        // Exercise grid
        when {
            catalog.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Lime)
                }
            }
            catalog.exercises.isEmpty() && !catalog.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No exercises found", color = TextSecondary)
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
                        ExerciseCard(exercise = exercise, onClick = { viewModel.selectExercise(exercise.id) })
                    }
                    if (catalog.isLoadingMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(80.dp),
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

    } // end Column

    AnimatedVisibility(
        visible = selectedExerciseId != null,
        enter = slideInVertically(animationSpec = tween(360)) { it },
        exit  = slideOutVertically(animationSpec = tween(300)) { it }
    ) {
        lastSelectedId?.let { id ->
            ExerciseDetailScreen(
                exerciseId = id,
                onBack = { viewModel.selectExercise(null) }
            )
        }
    }

    } // end Box
}

@Composable
private fun FilterChipsRow(filters: FilterState, viewModel: CatalogViewModel) {
    val hasActiveFilter = filters.selectedBodyPart != null ||
            filters.selectedMuscle != null ||
            filters.selectedType != null

    Column {
        // Body parts row
        if (filters.bodyParts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasActiveFilter) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.clearFilters() },
                        label = { Text("Clear", fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = Error
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Error.copy(alpha = 0.1f),
                            labelColor = Error,
                            iconColor = Error
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = false,
                            borderColor = Error.copy(alpha = 0.3f),
                            selectedBorderColor = Error
                        )
                    )
                }
                filters.bodyParts.forEach { bp ->
                    val selected = filters.selectedBodyPart == bp.name
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.selectBodyPart(if (selected) null else bp.name)
                        },
                        label = {
                            Text(
                                bp.name.replaceFirstChar { it.uppercase() },
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SurfaceVariant,
                            labelColor = TextSecondary,
                            selectedContainerColor = Lime.copy(alpha = 0.15f),
                            selectedLabelColor = Lime
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SurfaceVariant,
                            selectedBorderColor = Lime.copy(alpha = 0.5f)
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Type row
        if (filters.types.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.types.forEach { type ->
                    val selected = filters.selectedType == type
                    FilterChip(
                        selected = selected,
                        onClick = {
                            viewModel.selectType(if (selected) null else type)
                        },
                        label = {
                            Text(
                                type.replaceFirstChar { it.uppercase() },
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SurfaceVariant,
                            labelColor = TextSecondary,
                            selectedContainerColor = Lime.copy(alpha = 0.15f),
                            selectedLabelColor = Lime
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SurfaceVariant,
                            selectedBorderColor = Lime.copy(alpha = 0.5f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseCard(exercise: ExerciseDto, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Card)
            .clickable(onClick = onClick)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(exercise.imageUrl)
                .crossfade(true)
                .build(),
            contentDescription = exercise.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
        )
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = exercise.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = White,
                maxLines = 2,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                ExerciseTypeBadge(exercise.exerciseType)
                if (exercise.bodyParts.isNotEmpty()) {
                    ExerciseBodyPartBadge(exercise.bodyParts.first())
                }
            }
        }
    }
}

@Composable
private fun ExerciseTypeBadge(type: String) {
    Text(
        text = type.replaceFirstChar { it.uppercase() },
        fontSize = 10.sp,
        color = Lime,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Lime.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun ExerciseBodyPartBadge(bodyPart: String) {
    Text(
        text = bodyPart.replaceFirstChar { it.uppercase() },
        fontSize = 10.sp,
        color = TextSecondary,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(SurfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
