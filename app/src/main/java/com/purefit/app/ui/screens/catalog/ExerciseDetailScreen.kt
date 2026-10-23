package com.purefit.app.ui.screens.catalog

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.ui.theme.*

@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onExerciseSelect: (String) -> Unit = {}
) {
    val colors = LocalAppColors.current
    BackHandler(onBack = onBack)

    var detail by remember { mutableStateOf<ExerciseDetailsDto?>(null) }
    var loading by remember { mutableStateOf(true) }
    var muscleSvg by remember { mutableStateOf<String?>(null) }
    var svgLoading by remember { mutableStateOf(false) }
    var relatedExercises by remember { mutableStateOf<List<ExerciseDto>>(emptyList()) }
    // name.lowercase() -> imageUrl from backend
    var equipmentImageMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    // Interactive muscle highlight
    var selectedMuscle by remember { mutableStateOf<String?>(null) }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    var showAddToSet by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val repository = remember { ExerciseRepository(TokenDataStore(context)) }

    LaunchedEffect(exerciseId) {
        loading = true
        detail = repository.getExerciseById(exerciseId)
        loading = false

        detail?.let { ex ->
            svgLoading = true
            muscleSvg = repository.getMuscleSvg(ex.primaryMuscles, ex.secondaryMuscles)
            svgLoading = false

            relatedExercises = ex.relatedExercises
        }
    }

    LaunchedEffect(Unit) {
        equipmentImageMap = repository.getEquipments()
            .associate { it.name.lowercase().trim() to it.imageUrl }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        when {
            loading -> {
                CircularProgressIndicator(color = Lime, modifier = Modifier.align(Alignment.Center))
            }
            detail == null -> {
                Text("Exercise not found", color = com.purefit.app.ui.theme.Error, modifier = Modifier.align(Alignment.Center))
            }
            else -> {
                val ex = detail!!
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item { HeroSection(ex = ex, onBack = onBack) }
                    item { TitleSection(ex = ex, equipmentImageMap = equipmentImageMap) }
                    item {
                        MuscleSvgSection(
                            svgContent = muscleSvg,
                            isLoading = svgLoading,
                            onWebViewReady = { webViewRef.value = it }
                        )
                    }
                    item {
                        MuscleListSection(
                            targetMuscles = ex.primaryMuscles,
                            synergistMuscles = ex.secondaryMuscles,
                            selectedMuscle = selectedMuscle,
                            onMuscleSelect = { muscle ->
                                val next = if (selectedMuscle == muscle) null else muscle
                                selectedMuscle = next
                                val svgId = next?.let { MuscleSvgMap.getSvgId(it) }
                                val js = if (svgId != null) "highlightMuscle('$svgId')" else "clearHighlight()"
                                webViewRef.value?.post {
                                    webViewRef.value?.evaluateJavascript(js, null)
                                }
                            }
                        )
                    }
                    if (ex.overview.isNotBlank()) {
                        item {
                            val detailColors = LocalAppColors.current
                            DetailSection(title = stringResource(R.string.exercise_overview)) {
                                Text(
                                    text = ex.overview,
                                    color = detailColors.textSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    lineHeight = 22.sp
                                )
                            }
                        }
                    }
                    if (ex.instructions.isNotEmpty()) {
                        item { InstructionsSection(steps = ex.instructions) }
                    }
                    if (ex.tips.isNotEmpty()) {
                        item { TipsSection(tips = ex.tips) }
                    }
                    if (ex.variations.isNotEmpty()) {
                        item { VariationsSection(variations = ex.variations) }
                    }
                    if (relatedExercises.isNotEmpty()) {
                        item { RelatedSection(exercises = relatedExercises, onSelect = onExerciseSelect) }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }

                // ── Add to Set FAB ────────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Lime)
                        .clickable { showAddToSet = true }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Add to workout",
                        tint = colors.background,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        stringResource(R.string.exercise_add_to_workout),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.background
                    )
                }
            }
        }
    }

    // ── Add to Set sheet ──────────────────────────────────────────────────────
    if (showAddToSet) {
        detail?.let { ex ->
            com.purefit.app.ui.components.AddToSetSheet(
                exerciseId = ex.id,
                exerciseName = ex.name,
                exerciseGifUrl = ex.gifUrl,
                exerciseTypes = ex.exerciseTypes,
                allowsWeight = ex.allowsWeight,
                onDismiss = { showAddToSet = false }
            )
        }
    }
}

// ── Hero (video / image) ──────────────────────────────────────────────────────

@Composable
private fun HeroSection(ex: ExerciseDetailsDto, onBack: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(ex.gifUrl)
                .build(),
            contentDescription = ex.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0f   to colors.background.copy(alpha = 0.55f),
                            0.4f to Color.Transparent,
                            1f   to colors.background.copy(alpha = 0.85f)
                        )
                    )
                )
        )
    }
}

// ── Title + type badge with icon ──────────────────────────────────────────────

@Composable
private fun TitleSection(ex: ExerciseDetailsDto, equipmentImageMap: Map<String, String>) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 16.dp, bottom = 4.dp)
    ) {
        Text(
            text = ex.name,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExerciseTypeBadge(ex.category)
            ex.bodyParts.take(2).forEach { DetailBodyPartBadge(it) }
        }
        if (ex.equipments.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.exercise_equipment), color = colors.textHint, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ex.equipments.forEach { eq ->
                    EquipmentChip(
                        name = eq,
                        imageUrl = equipmentImageMap[eq.lowercase().trim()]
                    )
                }
            }
        }
    }
}

// ── SVG Muscle Map ────────────────────────────────────────────────────────────

@Composable
private fun MuscleSvgSection(
    svgContent: String?,
    isLoading: Boolean,
    onWebViewReady: (WebView) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp)
    ) {
        SectionTitle(stringResource(R.string.exercise_muscle_map))
        Spacer(Modifier.height(12.dp))

        val colors = LocalAppColors.current
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.card),
            contentAlignment = Alignment.Center
        ) {
            when {
                isLoading -> CircularProgressIndicator(
                    color = Lime,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 2.dp
                )
                svgContent != null -> {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.builtInZoomControls = false
                                settings.displayZoomControls = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                isHorizontalScrollBarEnabled = false
                                isVerticalScrollBarEnabled = false
                            }.also { onWebViewReady(it) }
                        },
                        update = { webView ->
                            val darkSvg = svgContent.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                            val html = """
                                <!DOCTYPE html><html>
                                <head>
                                  <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                  <style>
                                    html, body { margin: 0; padding: 0; background: transparent; }
                                    svg { width: 100%; height: auto; display: block; }
                                    @keyframes muscle-pulse {
                                      0%, 100% { opacity: 1; }
                                      50%       { opacity: 0.25; }
                                    }
                                    .muscle-active {
                                      animation: muscle-pulse 0.9s ease-in-out infinite;
                                    }
                                  </style>
                                </head>
                                <body>
                                  $darkSvg
                                  <script>
                                    var _active = null;
                                    function highlightMuscle(id) {
                                      if (_active) _active.classList.remove('muscle-active');
                                      _active = document.getElementById(id);
                                      if (_active) _active.classList.add('muscle-active');
                                    }
                                    function clearHighlight() {
                                      if (_active) { _active.classList.remove('muscle-active'); _active = null; }
                                    }
                                  </script>
                                </body></html>
                            """.trimIndent()
                            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> Text("Muscle map unavailable", color = colors.textHint, fontSize = 13.sp)
            }
        }

        if (!isLoading && svgContent != null) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LegendDot(color = Color(0xFFFF4444), label = stringResource(R.string.exercise_primary))
                LegendDot(color = Color(0xFFFFA726), label = stringResource(R.string.exercise_secondary))
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val colors = LocalAppColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, color = colors.textHint, fontSize = 12.sp)
    }
}

// ── Interactive Muscle List ───────────────────────────────────────────────────

@Composable
private fun MuscleListSection(
    targetMuscles: List<String>,
    synergistMuscles: List<String>,
    selectedMuscle: String?,
    onMuscleSelect: (String) -> Unit
) {
    val hasMuscles = targetMuscles.isNotEmpty() || synergistMuscles.isNotEmpty()
    if (!hasMuscles) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionTitle(stringResource(R.string.exercise_muscles))
            Text(
                stringResource(R.string.exercise_tap_highlight),
                color = TextHint,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Spacer(Modifier.height(12.dp))

        if (targetMuscles.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.exercise_primary),
                    color = Color(0xFFFF4444),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                targetMuscles.forEach { muscle ->
                    MuscleChip(
                        name = muscle,
                        activeColor = Color(0xFFFF4444),
                        isSelected = selectedMuscle == muscle,
                        onClick = { onMuscleSelect(muscle) }
                    )
                }
            }
        }

        if (synergistMuscles.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.exercise_secondary),
                    color = Color(0xFFFFA726),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                synergistMuscles.forEach { muscle ->
                    MuscleChip(
                        name = muscle,
                        activeColor = Color(0xFFFFA726),
                        isSelected = selectedMuscle == muscle,
                        onClick = { onMuscleSelect(muscle) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MuscleChip(
    name: String,
    activeColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val mapped = MuscleSvgMap.getSvgId(name) != null
    val bgColor = if (isSelected) activeColor.copy(alpha = 0.2f) else colors.surfaceVariant
    val borderColor = if (isSelected) activeColor else Color.Transparent
    val textColor = if (isSelected) activeColor else if (mapped) colors.textSecondary else colors.textHint

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(20.dp))
            .clickable(enabled = mapped, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(activeColor)
            )
        }
        Text(
            text = name.replaceFirstChar { it.uppercase() },
            color = textColor,
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

// ── Instructions ──────────────────────────────────────────────────────────────

@Composable
private fun InstructionsSection(steps: List<String>) {
    val colors = LocalAppColors.current
    DetailSection(title = stringResource(R.string.exercise_instructions)) {
        steps.forEachIndexed { index, step ->
            Row(
                modifier = Modifier.padding(vertical = 6.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Lime),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.background
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = step,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            if (index < steps.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 40.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp
                )
            }
        }
    }
}

// ── Tips ──────────────────────────────────────────────────────────────────────

@Composable
private fun TipsSection(tips: List<String>) {
    val colors = LocalAppColors.current
    DetailSection(title = stringResource(R.string.exercise_tips)) {
        tips.forEach { tip ->
            Row(
                modifier = Modifier.padding(vertical = 5.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Lime)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = tip,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 21.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

// ── Variations ────────────────────────────────────────────────────────────────

@Composable
private fun VariationsSection(variations: List<String>) {
    val colors = LocalAppColors.current
    DetailSection(title = stringResource(R.string.exercise_variations)) {
        variations.forEachIndexed { index, name ->
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Lime)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = name.replaceFirstChar { it.uppercase() },
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            if (index < variations.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 18.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.5f),
                    thickness = 0.5.dp
                )
            }
        }
    }
}

// ── Related exercises ─────────────────────────────────────────────────────────

@Composable
private fun RelatedSection(exercises: List<ExerciseDto>, onSelect: (String) -> Unit) {
    val colors = LocalAppColors.current
    DetailSection(title = stringResource(R.string.exercise_related)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(exercises) { ex ->
                Column(
                    modifier = Modifier
                        .width(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceVariant)
                        .clickable { onSelect(ex.id) }
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(ex.gifUrl?.takeIf { it.isNotBlank() })
                            .crossfade(true)
                            .build(),
                        contentDescription = ex.name,
                        contentScale = ContentScale.Crop,
                        placeholder = painterResource(R.drawable.ic_exercise_placeholder),
                        error = painterResource(R.drawable.ic_exercise_placeholder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(90.dp)
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                    )
                    Text(
                        text = ex.name,
                        fontSize = 11.sp,
                        color = colors.onBackground,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

@Composable
private fun EquipmentChip(name: String, imageUrl: String?) {
    val colors = LocalAppColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(100.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = name,
                    tint = colors.textHint,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Text(
            text = name.replaceFirstChar { it.uppercase() },
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            lineHeight = 14.sp,
            modifier = Modifier.width(100.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun DetailBodyPartBadge(bodyPart: String) {
    val colors = LocalAppColors.current
    Text(
        text = bodyPart.replaceFirstChar { it.uppercase() },
        color = colors.textSecondary,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.background.copy(alpha = 0.5f))
            .clickable(onClick = onBack),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            tint = colors.onBackground,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp)
    ) {
        SectionTitle(title)
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Text(
        text = title,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = colors.onBackground,
        modifier = modifier
    )
}
