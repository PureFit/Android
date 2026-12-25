package com.purefit.app.ui.screens.catalog

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.purefit.app.R
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailSheet(
    exerciseId: String,
    onDismiss: () -> Unit
) {
    var detail by remember { mutableStateOf<ExerciseDetailsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var muscleSvg by remember { mutableStateOf<String?>(null) }
    var muscleSvgLoading by remember { mutableStateOf(false) }
    var showMuscleMap by remember { mutableStateOf(false) }

    val currentDetail = detail
    if (showMuscleMap && currentDetail != null && muscleSvg != null) {
        val percentages = buildMap<String, Float> {
            currentDetail.primaryMuscles.forEach { put(it, 100f) }
            currentDetail.secondaryMuscles.forEach { putIfAbsent(it, 50f) }
        }
        com.purefit.app.ui.components.MuscleMapSheet(
            data = com.purefit.app.ui.components.MuscleMapData.Load(
                percentages = percentages,
                subtitle = currentDetail.nameRu ?: currentDetail.name,
                svg = muscleSvg
            ),
            onDismiss = { showMuscleMap = false }
        )
    }
    val context = LocalContext.current
    val repository = remember {
        com.purefit.app.data.repository.ExerciseRepository(
            com.purefit.app.data.local.TokenDataStore(context)
        )
    }

    LaunchedEffect(exerciseId) {
        loading = true
        val ex = repository.getExerciseById(exerciseId)
        detail = ex
        loading = false
        if (ex != null && (ex.primaryMuscles.isNotEmpty() || ex.secondaryMuscles.isNotEmpty())) {
            muscleSvgLoading = true
            muscleSvg = repository.getMuscleSvg(ex.primaryMuscles, ex.secondaryMuscles)
            muscleSvgLoading = false
        }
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
                                .data(ex.gifUrl)
                                                .build(),
                            contentDescription = ex.name,
                            contentScale = ContentScale.Fit,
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
                            TypeChip(ex.category)
                            ex.bodyParts.forEach { BodyPartChip(it) }
                        }
                    }
                }

                // Overview
                if (ex.overview.isNotBlank()) {
                    item {
                        SectionBlock(title = stringResource(R.string.exercise_overview)) {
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
                        if (ex.primaryMuscles.isNotEmpty()) {
                            LabelRow(stringResource(R.string.exercise_primary), ex.primaryMuscles)
                        }
                        if (ex.secondaryMuscles.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LabelRow(stringResource(R.string.exercise_secondary), ex.secondaryMuscles)
                        }
                        if (ex.equipments.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            LabelRow(stringResource(R.string.exercise_equipment), ex.equipments)
                        }
                    }
                }

                // Muscle percentage bars
                if (ex.primaryMuscles.isNotEmpty()) {
                    item {
                        SectionBlock(title = "Muscle Load") {
                            ExerciseMusclePercentages(ex.primaryMuscles, ex.secondaryMuscles)
                        }
                    }
                }

                // SVG body map
                if (muscleSvgLoading || muscleSvg != null) {
                    item {
                        SectionBlock(title = "Body Map") {
                            ExerciseMuscleSvg(muscleSvg, muscleSvgLoading, onExpand = { showMuscleMap = true })
                        }
                    }
                }

                // Instructions
                if (ex.instructions.isNotEmpty()) {
                    item {
                        SectionBlock(title = stringResource(R.string.exercise_instructions)) {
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
                if (ex.tips.isNotEmpty()) {
                    item {
                        SectionBlock(title = "Tips") {
                            ex.tips.forEach { tip ->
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

@Composable
private fun ExerciseMusclePercentages(
    primaryMuscles: List<String>,
    secondaryMuscles: List<String>
) {
    // Synthetic percentages: primary muscles share 70%, secondary share 30%
    val hasBoth = primaryMuscles.isNotEmpty() && secondaryMuscles.isNotEmpty()
    val entries: List<Pair<String, Float>> = buildList {
        val primaryPct = if (hasBoth) 70f else 100f
        primaryMuscles.forEach { add(it to primaryPct / primaryMuscles.size) }
        if (secondaryMuscles.isNotEmpty()) {
            val secondaryPct = 30f
            secondaryMuscles.forEach { add(it to secondaryPct / secondaryMuscles.size) }
        }
    }.sortedByDescending { it.second }

    val max = entries.firstOrNull()?.second?.takeIf { it > 0f } ?: 1f

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        entries.forEach { (muscle, pct) ->
            val isPrimary = primaryMuscles.contains(muscle)
            val fraction = (pct / max).coerceIn(0f, 1f)
            val animatedFraction by animateFloatAsState(fraction, tween(600), label = "bar_$muscle")
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        muscle.lowercase().replaceFirstChar { it.uppercase() },
                        fontSize = 12.sp, color = TextSecondary,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${pct.toInt()}%",
                        fontSize = 12.sp,
                        color = if (isPrimary) Lime else Lime.copy(alpha = 0.55f),
                        fontWeight = if (isPrimary) FontWeight.Bold else FontWeight.Normal
                    )
                }
                Box(
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                        .clip(RoundedCornerShape(2.dp)).background(SurfaceVariant)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(animatedFraction).fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (isPrimary) listOf(Lime, Lime.copy(alpha = 0.8f))
                                    else listOf(Lime.copy(alpha = 0.45f), Lime.copy(alpha = 0.2f))
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseMuscleSvg(svgContent: String?, isLoading: Boolean, onExpand: (() -> Unit)? = null) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxWidth().height(260.dp)
            .clip(RoundedCornerShape(12.dp)).background(SurfaceVariant)
            .then(if (svgContent != null && onExpand != null) Modifier.clickable { onExpand() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoading -> CircularProgressIndicator(color = Lime, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            svgContent != null -> {
                AndroidView(
                    factory = { ctx ->
                        android.webkit.WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = true
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isHorizontalScrollBarEnabled = false
                            isVerticalScrollBarEnabled = false
                        }
                    },
                    update = { wv ->
                        val html = """<!DOCTYPE html><html><head>
                        <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                        <style>* { -webkit-user-select:none; user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}</style>
                        </head><body>${svgContent.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")}</body></html>"""
                        wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                    },
                    modifier = Modifier.fillMaxSize()
                )
                if (onExpand != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(colors.cardButton),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            tint = colors.onBackground,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            else -> Unit
        }
    }
}
