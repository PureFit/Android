package com.purefit.app.ui.screens.catalog

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.R
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.api.models.ExerciseRecordDto
import com.purefit.app.data.api.models.ExerciseRecordSummaryDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRecordRepository
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.ui.theme.*

private val HERO_HEIGHT = 300.dp

// ─────────────────────────────────────────────────────────────────
// Date helpers
// ─────────────────────────────────────────────────────────────────

private val MONTH_GENITIVE = listOf(
    "", "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
)

private val MONTH_NOMINATIVE = listOf(
    "", "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

private fun formatRecordDate(isoDate: String): String {
    val parts = isoDate.substringBefore('T').split('-')
    if (parts.size < 3) return ""
    val day = parts[2].trimStart('0').ifEmpty { "0" }
    val monthNum = parts[1].toIntOrNull() ?: return ""
    return "$day ${MONTH_GENITIVE.getOrElse(monthNum) { "" }}"
}

private fun monthNameCapitalized(isoDate: String): String {
    val parts = isoDate.substringBefore('T').split('-')
    val monthNum = parts.getOrNull(1)?.toIntOrNull() ?: return ""
    return MONTH_NOMINATIVE.getOrElse(monthNum) { "" }
}

private fun monthsBetween(isoDate1: String, isoDate2: String): Int {
    val p1 = isoDate1.substringBefore('T').split('-')
    val p2 = isoDate2.substringBefore('T').split('-')
    val y1 = p1.getOrNull(0)?.toIntOrNull() ?: return 0
    val m1 = p1.getOrNull(1)?.toIntOrNull() ?: return 0
    val y2 = p2.getOrNull(0)?.toIntOrNull() ?: return 0
    val m2 = p2.getOrNull(1)?.toIntOrNull() ?: return 0
    return (y2 - y1) * 12 + (m2 - m1)
}

// ─────────────────────────────────────────────────────────────────
// Public entry point
// ─────────────────────────────────────────────────────────────────

@Composable
fun ExerciseDetailScreen(
    exerciseId: String,
    onBack: () -> Unit,
    onExerciseSelect: (String) -> Unit = {}
) {
    val colors = LocalAppColors.current
    BackHandler(onBack = onBack)

    var detail       by remember { mutableStateOf<ExerciseDetailsDto?>(null) }
    var loading      by remember { mutableStateOf(true) }
    var muscleSvg    by remember { mutableStateOf<String?>(null) }
    var svgLoading   by remember { mutableStateOf(false) }
    var relatedExercises   by remember { mutableStateOf<List<ExerciseDto>>(emptyList()) }
    var showAddToSet       by remember { mutableStateOf(false) }

    val context          = LocalContext.current
    val repository       = remember { ExerciseRepository(TokenDataStore(context)) }
    val recordRepository = remember { ExerciseRecordRepository(TokenDataStore(context)) }
    var lastRecord       by remember { mutableStateOf<ExerciseRecordSummaryDto?>(null) }
    var progressHistory  by remember { mutableStateOf<List<ExerciseRecordDto>>(emptyList()) }

    LaunchedEffect(exerciseId) {
        loading = true
        detail  = repository.getExerciseById(exerciseId)
        loading = false
        detail?.let { ex ->
            svgLoading = true
            muscleSvg  = repository.getMuscleSvg(ex.primaryMuscles, ex.secondaryMuscles)
            svgLoading = false
            relatedExercises = ex.relatedExercises
        }
    }

    LaunchedEffect(exerciseId) {
        lastRecord      = recordRepository.getSummary(exerciseId)
        progressHistory = recordRepository.getHistory(exerciseId)
    }

    when {
        loading    -> LoadingScreen(colors)
        detail == null -> ErrorScreen(colors)
        else -> ExerciseDetailContent(
            ex               = detail!!,
            muscleSvg        = muscleSvg,
            svgLoading       = svgLoading,
            relatedExercises = relatedExercises,
            lastRecord       = lastRecord,
            progressHistory  = progressHistory,
            onBack           = onBack,
            onExerciseSelect = onExerciseSelect,
            onAddToWorkout   = { showAddToSet = true }
        )
    }

    if (showAddToSet) {
        detail?.let { ex ->
            com.purefit.app.ui.components.AddToSetSheet(
                exerciseId    = ex.id,
                exerciseName  = (ex.nameRu ?: ex.name).replaceFirstChar { it.uppercase() },
                exerciseGifUrl = ex.gifUrl,
                exerciseTypes  = ex.exerciseTypes,
                allowsWeight   = ex.allowsWeight,
                onDismiss      = { showAddToSet = false }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Content
// ─────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseDetailContent(
    ex: ExerciseDetailsDto,
    muscleSvg: String?,
    svgLoading: Boolean,
    relatedExercises: List<ExerciseDto>,
    lastRecord: ExerciseRecordSummaryDto?,
    progressHistory: List<ExerciseRecordDto>,
    onBack: () -> Unit,
    onExerciseSelect: (String) -> Unit,
    onAddToWorkout: () -> Unit
) {
    val colors    = LocalAppColors.current
    val listState = rememberLazyListState()
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = { AddToWorkoutBar(onClick = onAddToWorkout) },
        containerColor = colors.screenBackground
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + Dimens.base)
            ) {
                item(key = "hero") {
                    ExerciseHeroCard(gifUrl = ex.gifUrl)
                }

                item(key = "title") {
                    ExerciseTitleSection(ex = ex)
                }

                stickyHeader(key = "tabs") {
                    ExerciseTabRow(
                        selectedTab = selectedTab,
                        onTabSelect = { selectedTab = it },
                        colors      = colors
                    )
                }

                item(key = "content") {
                    AnimatedContent(
                        targetState  = selectedTab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (slideInHorizontally(tween(Motion.BASE)) { it * dir } + fadeIn(tween(Motion.BASE)))
                                .togetherWith(
                                    slideOutHorizontally(tween(Motion.BASE)) { -it * dir } + fadeOut(tween(Motion.BASE))
                                ).using(SizeTransform(clip = false))
                        },
                        label = "tabContent"
                    ) { tab ->
                        when (tab) {
                            0 -> TechniqueTabContent(
                                ex               = ex,
                                lastRecord       = lastRecord,
                                relatedExercises = relatedExercises,
                                onExerciseSelect = onExerciseSelect
                            )
                            1 -> MusclesTabContent(
                                muscleSvg  = muscleSvg,
                                svgLoading = svgLoading,
                                ex         = ex
                            )
                            else -> ProgressTabContent(history = progressHistory)
                        }
                    }
                }
            }

            // Floating nav buttons over hero
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FloatingNavButton(icon = Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
                FloatingNavButton(icon = Icons.Default.FavoriteBorder, onClick = {})
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Floating nav button
// ─────────────────────────────────────────────────────────────────

@Composable
private fun FloatingNavButton(icon: ImageVector, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(20.dp))
    }
}

// ─────────────────────────────────────────────────────────────────
// Hero card — edge-to-edge, only bottom corners rounded
// ─────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseHeroCard(gifUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(HERO_HEIGHT)
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(gifUrl)
                .build(),
            contentDescription = null,
            contentScale       = ContentScale.Fit,
            modifier           = Modifier.fillMaxSize()
        )
    }
}

// ─────────────────────────────────────────────────────────────────
// Title section
// ─────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseTitleSection(ex: ExerciseDetailsDto) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH)
            .padding(top = Dimens.md, bottom = Dimens.base)
    ) {
        Text(
            text  = (ex.nameRu ?: ex.name).replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground
        )
        Spacer(Modifier.height(Dimens.sm))
        val bodyPartsList = ex.bodyPartsRu.ifEmpty { ex.bodyParts }
        val equipmentsList = ex.equipmentsRu.ifEmpty { ex.equipments }
        val subtitle = "${ex.category} · ${bodyPartsList.joinToString(", ")} · ${equipmentsList.joinToString(", ")}"
        Text(
            text     = subtitle,
            fontSize = 14.sp,
            color    = colors.textSecondary
        )
    }
}

// ─────────────────────────────────────────────────────────────────
// Tab row — white pill for selected, no outer container
// ─────────────────────────────────────────────────────────────────

@Composable
private fun ExerciseTabRow(
    selectedTab: Int,
    onTabSelect: (Int) -> Unit,
    colors: AppColors
) {
    val tabs = listOf("Техника", "Мышцы", "Прогресс")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.screenBackground)
            .padding(horizontal = Dimens.screenH, vertical = Dimens.sm)
    ) {
        tabs.forEachIndexed { index, label ->
            val selected = selectedTab == index
            val bg by animateColorAsState(
                targetValue   = if (selected) Color.White else Color.Transparent,
                animationSpec = tween(Motion.FAST),
                label         = "tab$index"
            )
            val textColor by animateColorAsState(
                targetValue   = if (selected) Color(0xFF12160A) else colors.textSecondary,
                animationSpec = tween(Motion.FAST),
                label         = "tabText$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(Radius.full))
                    .background(bg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null
                    ) { onTabSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text       = label,
                    fontSize   = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color      = textColor
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Technique tab
// ─────────────────────────────────────────────────────────────────

private fun parseStepTitle(text: String): Pair<String, String> {
    val dotIdx = text.indexOf(". ")
    val splitAt = if (dotIdx in 1..80) dotIdx else text.length
    return if (splitAt < text.length) {
        text.substring(0, splitAt + 1).trim() to text.substring(splitAt + 1).trim()
    } else {
        text to ""
    }
}

@Composable
private fun TechniqueTabContent(
    ex: ExerciseDetailsDto,
    lastRecord: ExerciseRecordSummaryDto?,
    relatedExercises: List<ExerciseDto>,
    onExerciseSelect: (String) -> Unit
) {
    val colors = LocalAppColors.current

    val overview       = ex.overview.trim()
    val firstStep      = ex.instructions.firstOrNull()?.trim() ?: ""
    val showOverview   = overview.isNotBlank() &&
        !overview.equals(firstStep, ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.base)
    ) {
        if (showOverview) {
            Text(
                text     = overview,
                style    = MaterialTheme.typography.bodyLarge,
                color    = colors.textSecondary,
                modifier = Modifier
                    .padding(horizontal = Dimens.screenH)
                    .padding(bottom = Dimens.base),
                lineHeight = 24.sp
            )
        }

        if (ex.instructions.isNotEmpty()) {
            SectionLabel(
                text     = stringResource(R.string.exercise_instructions),
                modifier = Modifier.padding(horizontal = Dimens.screenH)
            )
            Spacer(Modifier.height(Dimens.sm))

            val stepListState    = rememberLazyListState()
            val stepFlingBehavior = rememberSnapFlingBehavior(lazyListState = stepListState)
            val currentStep      by remember { derivedStateOf { stepListState.firstVisibleItemIndex } }

            LazyRow(
                state             = stepListState,
                flingBehavior     = stepFlingBehavior,
                contentPadding    = PaddingValues(horizontal = Dimens.screenH),
                horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
                modifier          = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(ex.instructions) { index, step ->
                    val (title, body) = parseStepTitle(step)
                    StepCard(
                        stepNumber = index + 1,
                        totalSteps = ex.instructions.size,
                        title      = title,
                        text       = body,
                        modifier   = Modifier.fillParentMaxWidth(0.88f)
                    )
                }
            }

            Spacer(Modifier.height(Dimens.sm))
            StepDotsIndicator(
                count    = ex.instructions.size,
                current  = currentStep,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // "В прошлый раз" row — directly below dots
            val record = lastRecord?.allTimeBest ?: lastRecord?.todayBest
            if (record != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimens.screenH),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "В прошлый раз",
                        fontSize = 14.sp,
                        color = colors.textSecondary
                    )
                    val weightPart = record.achievedWeightKg?.let { "${it.toInt()} кг" }
                    val repsPart   = record.achievedReps?.let { "× $it" }
                    val datePart   = formatRecordDate(record.date)
                    val displayText = buildString {
                        if (weightPart != null) append(weightPart)
                        if (repsPart != null) { if (isNotEmpty()) append(" "); append(repsPart) }
                        if (datePart.isNotBlank()) { if (isNotEmpty()) append(", "); append(datePart) }
                    }
                    Text(
                        text       = displayText.ifBlank { "—" },
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color      = colors.onBackground
                    )
                }
            }
        }

        if (ex.tips.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.xl))
            SectionLabel(
                text     = stringResource(R.string.exercise_tips),
                modifier = Modifier.padding(horizontal = Dimens.screenH)
            )
            Spacer(Modifier.height(Dimens.sm))
            Column(
                modifier = Modifier
                    .padding(horizontal = Dimens.screenH)
                    .clip(RoundedCornerShape(Radius.lg))
                    .background(colors.card)
                    .padding(Dimens.base),
                verticalArrangement = Arrangement.spacedBy(Dimens.md)
            ) {
                ex.tips.forEach { tip ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Lime)
                        )
                        Spacer(Modifier.width(Dimens.sm))
                        Text(
                            text       = tip,
                            style      = MaterialTheme.typography.bodyMedium,
                            color      = colors.textSecondary,
                            lineHeight = 20.sp,
                            modifier   = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (ex.variations.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.xl))
            SectionLabel(
                text     = stringResource(R.string.exercise_variations),
                modifier = Modifier.padding(horizontal = Dimens.screenH)
            )
            Spacer(Modifier.height(Dimens.sm))
            Column(
                modifier = Modifier
                    .padding(horizontal = Dimens.screenH)
                    .clip(RoundedCornerShape(Radius.lg))
                    .background(colors.card)
                    .padding(vertical = Dimens.xs)
            ) {
                ex.variations.forEachIndexed { index, variation ->
                    Text(
                        text     = variation.replaceFirstChar { it.uppercase() },
                        style    = MaterialTheme.typography.bodyMedium,
                        color    = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = Dimens.base, vertical = 10.dp)
                    )
                    if (index < ex.variations.lastIndex) {
                        HorizontalDivider(
                            color    = colors.divider,
                            modifier = Modifier.padding(horizontal = Dimens.base)
                        )
                    }
                }
            }
        }

        if (relatedExercises.isNotEmpty()) {
            Spacer(Modifier.height(Dimens.xl))
            RelatedExercisesSection(
                exercises = relatedExercises,
                onSelect  = onExerciseSelect
            )
        }

        Spacer(Modifier.height(Dimens.xxl))
    }
}

// ─────────────────────────────────────────────────────────────────
// Muscles tab
// ─────────────────────────────────────────────────────────────────

@Composable
private fun MusclesTabContent(
    muscleSvg: String?,
    svgLoading: Boolean,
    ex: ExerciseDetailsDto
) {
    val colors = LocalAppColors.current
    var showMuscleMap by remember { mutableStateOf(false) }

    if (showMuscleMap && muscleSvg != null) {
        val percentages = buildMap<String, Float> {
            ex.primaryMuscles.forEach { put(it, 100f) }
            ex.secondaryMuscles.forEach { putIfAbsent(it, 50f) }
        }
        com.purefit.app.ui.components.MuscleMapSheet(
            data = com.purefit.app.ui.components.MuscleMapData.Load(
                percentages = percentages,
                subtitle = ex.nameRu ?: ex.name,
                svg = muscleSvg
            ),
            onDismiss = { showMuscleMap = false }
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH)
            .padding(vertical = Dimens.base),
        horizontalArrangement = Arrangement.spacedBy(Dimens.md)
    ) {
        // Left: SVG body map
        Box(
            modifier = Modifier
                .weight(0.58f)
                .height(220.dp)
                .clip(RoundedCornerShape(Radius.lg))
                .background(colors.card)
                .clickable { if (muscleSvg != null) showMuscleMap = true },
            contentAlignment = Alignment.Center
        ) {
            when {
                svgLoading -> CircularProgressIndicator(color = Lime, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                muscleSvg != null -> {
                    val primaryIdsJs2 = ex.primaryMuscles.mapNotNull { MuscleSvgMap.getSvgId(it) }.distinct().joinToString(",") { "'$it'" }
                    val secondaryIdsJs2 = ex.secondaryMuscles.mapNotNull { MuscleSvgMap.getSvgId(it) }.distinct().joinToString(",") { "'$it'" }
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
                        update = { webView ->
                            val darkSvg = muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                            val html = """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<style>*{-webkit-user-select:none;}html,body{margin:0;padding:0;background:transparent;}svg{width:100%;height:auto;display:block;}</style>
<script>
function init(){
  [$primaryIdsJs2].forEach(function(id){var e=document.getElementById(id);if(e)e.setAttribute('fill','#F2392E');});
  [$secondaryIdsJs2].forEach(function(id){var e=document.getElementById(id);if(e)e.setAttribute('fill','#FF9A3D');});
}
document.addEventListener('DOMContentLoaded',init);
</script>
</head><body>$darkSvg</body></html>""".trimIndent()
                            webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.cardButton),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = null,
                            tint = colors.onBackground,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                else -> Icon(Icons.Default.FitnessCenter, null, tint = colors.textHint, modifier = Modifier.size(32.dp))
            }
        }

        // Right: muscle list — primary red, secondary orange
        val isFlexibility = ex.category.lowercase() == "flexibility"
        Column(
            modifier = Modifier
                .weight(0.42f)
                .padding(vertical = Dimens.sm),
            verticalArrangement = Arrangement.spacedBy(Dimens.sm)
        ) {
            ex.primaryMuscles.forEach { muscle ->
                MuscleRoleRow(
                    name = MuscleSvgMap.getDisplayName(muscle),
                    role = if (isFlexibility) "Stretched" else "Primary",
                    dotColor = Color(0xFFF2392E),
                    labelColor = Color(0xFFFF8A7A),
                    colors = colors
                )
            }
            ex.secondaryMuscles.take(4).forEach { muscle ->
                MuscleRoleRow(
                    name = MuscleSvgMap.getDisplayName(muscle),
                    role = "Synergist",
                    dotColor = Color(0xFFFF9A3D),
                    labelColor = Color(0xFFFFB470),
                    colors = colors
                )
            }
        }
    }
}

@Composable
private fun MuscleRoleRow(
    name: String,
    role: String,
    dotColor: Color,
    labelColor: Color,
    colors: AppColors
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.card)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Column {
            Text(
                name,
                fontSize   = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color      = colors.onBackground,
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis
            )
            Text(
                role,
                fontSize = 11.sp,
                color    = labelColor
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Progress tab
// ─────────────────────────────────────────────────────────────────

@Composable
private fun ProgressTabContent(history: List<ExerciseRecordDto>) {
    val colors = LocalAppColors.current

    if (history.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Dimens.screenH)
                .padding(top = 56.dp, bottom = Dimens.xxl),
            horizontalAlignment   = Alignment.CenterHorizontally,
            verticalArrangement   = Arrangement.spacedBy(Dimens.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector     = Icons.Default.Timeline,
                    contentDescription = null,
                    tint            = colors.textHint,
                    modifier        = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(Dimens.sm))
            Text(
                text  = stringResource(R.string.exercise_no_history),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textSecondary
            )
            Text(
                text      = stringResource(R.string.exercise_no_history_hint),
                style     = MaterialTheme.typography.bodyMedium,
                color     = colors.textHint,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
        }
        return
    }

    val sorted      = remember(history) { history.sortedBy { it.date } }
    val lastWeight  = sorted.last().achievedWeightKg ?: 0f
    val firstWeight = sorted.firstOrNull()?.achievedWeightKg ?: 0f
    val delta       = lastWeight - firstWeight
    val chartPoints = sorted.mapNotNull { r -> r.achievedWeightKg }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.screenH)
            .padding(top = Dimens.base, bottom = Dimens.xxl)
    ) {
        // Large weight number
        Text(
            text       = "${lastWeight.toInt()} кг",
            fontSize   = 56.sp,
            fontWeight = FontWeight.Black,
            color      = colors.onBackground,
            lineHeight = 60.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("рабочий вес сейчас", fontSize = 13.sp, color = colors.textSecondary)
            if (delta > 0 && sorted.size > 1) {
                val months = monthsBetween(sorted.first().date, sorted.last().date)
                val deltaLabel = "+${delta.toInt()} кг" +
                    if (months > 0) " за $months ${if (months == 1) "мес" else "мес"}" else ""
                Text(
                    text       = deltaLabel,
                    fontSize   = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color      = Lime
                )
            }
        }

        Spacer(Modifier.height(Dimens.xl))

        if (chartPoints.size >= 2) {
            ProgressLineChart(
                points   = chartPoints,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            )

            Spacer(Modifier.height(6.dp))

            // X-axis month labels
            val firstLabel  = monthNameCapitalized(sorted.first().date)
            val lastLabel   = monthNameCapitalized(sorted.last().date)
            val middleIdx   = sorted.size / 2
            val middleLabel = if (sorted.size >= 3) monthNameCapitalized(sorted[middleIdx].date) else null

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(firstLabel, fontSize = 11.sp, color = colors.textSecondary)
                if (middleLabel != null && middleLabel != firstLabel && middleLabel != lastLabel) {
                    Text(middleLabel, fontSize = 11.sp, color = colors.textSecondary)
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Text(lastLabel, fontSize = 11.sp, color = colors.textSecondary)
            }
        }
    }
}

@Composable
private fun ProgressLineChart(points: List<Float>, modifier: Modifier = Modifier) {
    val minY = (points.min() * 0.9f).coerceAtLeast(0f)
    val maxY = points.max() * 1.1f

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            if (points.size < 2) return@Canvas

            val xStep = w / (points.size - 1)

            fun xOf(i: Int) = i * xStep
            fun yOf(v: Float) = h - ((v - minY) / (maxY - minY)) * h

            // Horizontal gridlines
            val gridColor = Color(0x1EFFFFFF)
            drawLine(color = gridColor, start = androidx.compose.ui.geometry.Offset(0f, yOf(maxY)), end = androidx.compose.ui.geometry.Offset(w, yOf(maxY)), strokeWidth = 1.dp.toPx())
            drawLine(color = gridColor, start = androidx.compose.ui.geometry.Offset(0f, yOf(minY)), end = androidx.compose.ui.geometry.Offset(w, yOf(minY)), strokeWidth = 1.dp.toPx())

            // Build Compose paths
            val linePath = androidx.compose.ui.graphics.Path().apply {
                moveTo(xOf(0), yOf(points[0]))
                for (i in 1 until points.size) lineTo(xOf(i), yOf(points[i]))
            }
            val fillPath = androidx.compose.ui.graphics.Path().apply {
                addPath(linePath)
                lineTo(xOf(points.lastIndex), h)
                lineTo(0f, h)
                close()
            }

            drawPath(fillPath, color = Color(0x26CCF71A))
            drawPath(
                linePath,
                color = Color(0xFFCCF71A),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(),
                    cap   = androidx.compose.ui.graphics.StrokeCap.Round,
                    join  = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )

            drawCircle(
                color  = Lime,
                radius = 5.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(xOf(points.lastIndex), yOf(points.last()))
            )
        }

        // Y-axis labels overlaid as Text composables
        Text(
            text     = "${maxY.toInt()}",
            fontSize = 10.sp,
            color    = Color(0xFFA5AB99),
            modifier = Modifier.align(Alignment.TopStart).padding(start = 2.dp)
        )
        Text(
            text     = "${minY.toInt()}",
            fontSize = 10.sp,
            color    = Color(0xFFA5AB99),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 2.dp, bottom = 4.dp)
        )
    }
}

// ─────────────────────────────────────────────────────────────────
// Step card — large Lime number, no circle badge
// ─────────────────────────────────────────────────────────────────

@Composable
private fun StepCard(
    stepNumber: Int,
    totalSteps: Int,
    title: String,
    text: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.xl))
            .background(colors.card)
            .padding(Dimens.base)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.Top
        ) {
            Text(
                text       = "$stepNumber",
                fontSize   = 44.sp,
                fontWeight = FontWeight.Black,
                color      = Lime,
                lineHeight = 48.sp
            )
            Text(
                text  = stringResource(R.string.exercise_step_of, stepNumber, totalSteps),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textHint
            )
        }
        Spacer(Modifier.height(Dimens.sm))
        if (title.isNotBlank()) {
            Text(
                text       = title,
                fontSize   = 15.sp,
                fontWeight = FontWeight.Bold,
                color      = colors.onBackground
            )
            Spacer(Modifier.height(6.dp))
        }
        if (text.isNotBlank()) {
            Text(
                text       = text,
                fontSize   = 14.sp,
                color      = colors.textSecondary,
                lineHeight = 22.sp
            )
        }
        Spacer(Modifier.height(Dimens.md))
    }
}

// ─────────────────────────────────────────────────────────────────
// Step dots indicator
// ─────────────────────────────────────────────────────────────────

@Composable
private fun StepDotsIndicator(
    count: Int,
    current: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier              = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val selected  = index == current
            val dotColor  by animateColorAsState(
                targetValue   = if (selected) Lime else LocalAppColors.current.surfaceVariant,
                animationSpec = tween(Motion.FAST),
                label         = "dot$index"
            )
            val dotWidth  by animateDpAsState(
                targetValue   = if (selected) 16.dp else 5.dp,
                animationSpec = tween(Motion.FAST),
                label         = "dotW$index"
            )
            Box(
                modifier = Modifier
                    .height(5.dp)
                    .width(dotWidth)
                    .clip(RoundedCornerShape(Radius.full))
                    .background(dotColor)
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Related exercises horizontal row
// ─────────────────────────────────────────────────────────────────

@Composable
private fun RelatedExercisesSection(
    exercises: List<ExerciseDto>,
    onSelect: (String) -> Unit
) {
    Column {
        SectionLabel(
            text     = stringResource(R.string.exercise_related),
            modifier = Modifier.padding(horizontal = Dimens.screenH)
        )
        Spacer(Modifier.height(Dimens.sm))
        LazyRow(
            contentPadding        = PaddingValues(horizontal = Dimens.screenH),
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm)
        ) {
            items(exercises, key = { it.id }) { ex ->
                RelatedExerciseCard(ex = ex, onSelect = onSelect)
            }
        }
    }
}

@Composable
private fun RelatedExerciseCard(ex: ExerciseDto, onSelect: (String) -> Unit) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .width(130.dp)
            .clip(RoundedCornerShape(Radius.md))
            .background(colors.card)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null,
                onClick           = { onSelect(ex.id) }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(topStart = Radius.md, topEnd = Radius.md))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(ex.gifUrl?.takeIf { it.isNotBlank() })
                    .crossfade(true)
                    .build(),
                contentDescription = ex.nameRu ?: ex.name,
                contentScale       = ContentScale.Fit,
                placeholder        = painterResource(R.drawable.ic_exercise_placeholder),
                error              = painterResource(R.drawable.ic_exercise_placeholder),
                modifier           = Modifier.fillMaxSize()
            )
        }
        Text(
            text       = (ex.nameRu ?: ex.name).replaceFirstChar { it.uppercase() },
            style      = MaterialTheme.typography.bodyMedium,
            color      = colors.onBackground,
            maxLines   = 2,
            lineHeight = 18.sp,
            modifier   = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.sm)
        )
    }
}

// ─────────────────────────────────────────────────────────────────
// Add to Workout bottom bar
// ─────────────────────────────────────────────────────────────────

@Composable
private fun AddToWorkoutBar(onClick: () -> Unit) {
    Surface(
        color           = LocalAppColors.current.background,
        shadowElevation = 8.dp,
        modifier        = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = Dimens.screenH, vertical = Dimens.md)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(Radius.lg))
                    .background(Lime)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication        = null,
                        onClick           = onClick
                    ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector     = Icons.Default.Add,
                    contentDescription = null,
                    tint            = Color(0xFF0A0A0A),
                    modifier        = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(Dimens.sm))
                Text(
                    text  = stringResource(R.string.exercise_add_to_workout),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFF0A0A0A)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────
// Shared helpers
// ─────────────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text     = text,
        style    = MaterialTheme.typography.titleLarge,
        color    = LocalAppColors.current.onBackground,
        modifier = modifier
    )
}

// ─────────────────────────────────────────────────────────────────
// Loading / error screens
// ─────────────────────────────────────────────────────────────────

@Composable
private fun LoadingScreen(colors: AppColors) {
    Box(
        modifier         = Modifier.fillMaxSize().background(colors.screenBackground),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = Lime, strokeWidth = 2.dp)
    }
}

@Composable
private fun ErrorScreen(colors: AppColors) {
    Box(
        modifier         = Modifier.fillMaxSize().background(colors.screenBackground),
        contentAlignment = Alignment.Center
    ) {
        Text("Exercise not found", color = Error, style = MaterialTheme.typography.bodyLarge)
    }
}
