package com.purefit.app.ui.screens.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailSheet(
    exerciseId: String,
    viewModel: CatalogViewModel,
    onDismiss: () -> Unit
) {
    var detail by remember { mutableStateOf<ExerciseDetailsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val repository = remember {
        com.purefit.app.data.repository.ExerciseRepository(
            com.purefit.app.data.local.TokenDataStore(context)
        )
    }

    LaunchedEffect(exerciseId) {
        loading = true
        detail = repository.getExerciseById(exerciseId)
        loading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        if (loading || detail == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                contentAlignment = Alignment.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(color = Lime)
                } else {
                    Text("Exercise not found", color = TextSecondary)
                }
            }
        } else {
            val ex = detail!!
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // Image header
                item {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(ex.imageUrl480p ?: ex.imageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = ex.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .background(Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = White)
                        }
                    }
                }

                // Title + type
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 16.dp)
                    ) {
                        Text(
                            text = ex.name,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = White
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TypeChip(ex.exerciseType)
                            ex.bodyParts.forEach { BodyPartChip(it) }
                        }
                    }
                }

                // Overview
                if (ex.overview.isNotBlank()) {
                    item {
                        SectionBlock(title = "Overview") {
                            Text(
                                text = ex.overview,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }

                // Target muscles + equipment
                item {
                    SectionBlock(title = "Muscles & Equipment") {
                        if (ex.targetMuscles.isNotEmpty()) {
                            LabelRow("Primary", ex.targetMuscles)
                        }
                        if (ex.secondaryMuscles.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LabelRow("Secondary", ex.secondaryMuscles)
                        }
                        if (ex.equipments.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LabelRow("Equipment", ex.equipments)
                        }
                    }
                }

                // Instructions
                if (ex.instructions.isNotEmpty()) {
                    item {
                        SectionBlock(title = "Instructions") {
                            ex.instructions.forEachIndexed { i, step ->
                                Row(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Lime),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${i + 1}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Black
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = step,
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Tips
                if (ex.exerciseTips.isNotEmpty()) {
                    item {
                        SectionBlock(title = "Tips") {
                            ex.exerciseTips.forEach { tip ->
                                Row(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text("•", color = Lime, fontSize = 16.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tip,
                                        color = TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 20.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionBlock(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp)
    ) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = White
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun LabelRow(label: String, items: List<String>) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "$label: ",
            color = TextHint,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.width(76.dp)
        )
        Column {
            items.forEach { item ->
                Text(
                    text = item.replaceFirstChar { it.uppercase() },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun TypeChip(type: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Lime.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = type.replaceFirstChar { it.uppercase() },
            color = Lime,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun BodyPartChip(bodyPart: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceVariant)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = bodyPart.replaceFirstChar { it.uppercase() },
            color = TextSecondary,
            fontSize = 12.sp
        )
    }
}
