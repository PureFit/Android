package com.purefit.app.ui.screens.plan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.api.models.PlanTrainingDto
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.api.models.WeekPlanDto
import com.purefit.app.R
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LimeDark
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

private data class SessionResultData(
    val session: TrainingSessionDto,
    val musclePercentages: Map<String, Float>?,
    val muscleSvg: String?
)

@Composable
fun TrainingPlanScreen(
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onCreatePlan: () -> Unit = {},
    onPlanDeleted: () -> Unit = {},
    reloadTrigger: Int = 0
) {
    val context = LocalContext.current
    val viewModel: TrainingPlanViewModel = viewModel(factory = TrainingPlanViewModel.Factory(context))
    val state by viewModel.state.collectAsState()

    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger > 0) viewModel.loadPlan()
    }

    AnimatedContent(
        targetState = state,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "plan_state"
    ) { currentState ->
        when (currentState) {
            is PlanScreenState.Loading    -> PlanLoadingContent()
            is PlanScreenState.Generating -> PlanGeneratingContent()
            is PlanScreenState.Active     -> PlanActiveContent(
                plan = currentState.plan,
                onDelete = { viewModel.deletePlan { viewModel.loadPlan(); onPlanDeleted() } },
                onTrainingClick = onTrainingClick
            )
            is PlanScreenState.Failed     -> PlanFailedContent(onRetry = { viewModel.loadPlan() })
            is PlanScreenState.NoPlan     -> PlanNoPlanContent(onCreatePlan = onCreatePlan)
        }
    }
}

// ─── Loading ──────────────────────────────────────────────────────────────────

@Composable
private fun PlanLoadingContent() {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = Lime)
    }
}

// ─── Generating ───────────────────────────────────────────────────────────────

@Composable
private fun PlanGeneratingContent() {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Lime, modifier = Modifier.size(56.dp))
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.plan_screen_generating),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.plan_screen_generating_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ─── Failed ───────────────────────────────────────────────────────────────────

@Composable
private fun PlanFailedContent(onRetry: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("⚠️", fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.plan_screen_failed),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.plan_screen_failed_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = Lime),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = colors.background)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.plan_screen_retry), color = colors.background)
            }
        }
    }
}

// ─── No Plan ──────────────────────────────────────────────────────────────────

@Composable
private fun PlanNoPlanContent(onCreatePlan: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            Text("📋", fontSize = 56.sp)
            Text(
                stringResource(R.string.plan_screen_no_plan),
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.plan_screen_no_plan_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onCreatePlan,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(stringResource(R.string.plan_screen_create_plan), color = colors.background, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

// ─── Active Plan ──────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanActiveContent(
    plan: PlanDto,
    onDelete: () -> Unit,
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> }
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Session result sheet
    var resultData by remember { mutableStateOf<SessionResultData?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    if (resultData != null) {
        ModalBottomSheet(
            onDismissRequest = { resultData = null },
            sheetState = sheetState,
            containerColor = colors.surface
        ) {
            SessionResultSheet(data = resultData!!, onDismiss = { resultData = null })
        }
    }

    // Find current active week; if none (overdue plan), select last week
    val activeWeekIndex = plan.weeks.indexOfFirst { it.weekStatus == "Active" }
        .takeIf { it >= 0 } ?: (plan.weeks.lastIndex.coerceAtLeast(0))
    var selectedWeekIndex by remember { mutableStateOf(activeWeekIndex) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.plan_delete_confirm), color = colors.onBackground) },
            text = { Text(stringResource(R.string.plan_delete_confirm_message), color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete() }) {
                    Text(stringResource(R.string.plan_header_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.plan_cancel), color = colors.textSecondary)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Header
        item {
            PlanHeader(plan = plan, onDeleteClick = { showDeleteDialog = true })
        }

        // Week tabs
        item {
            WeekTabRow(
                weeks = plan.weeks,
                selectedIndex = selectedWeekIndex,
                onSelect = { selectedWeekIndex = it }
            )
        }

        // Selected week trainings
        val selectedWeek = plan.weeks.getOrNull(selectedWeekIndex)
        if (selectedWeek != null) {
            item {
                WeekInfoRow(week = selectedWeek)
            }
            val sortedTrainings = selectedWeek.planTrainings
                .sortedWith(compareBy({ it.isCompleted }, { it.startPlannedDate }))
            items(sortedTrainings, key = { it.id }) { training ->
                TrainingCard(training = training, onClick = {
                    if (training.isCompleted) {
                        // Always show stats sheet for completed trainings
                        if (training.completedSessionId != null) {
                            scope.launch {
                                val tokenStore = TokenDataStore(context)
                                val session = SessionRepository(tokenStore).getSessionById(training.completedSessionId)
                                if (session != null) {
                                    val setId = training.trainingSet?.id
                                    val musclePercentages = if (setId != null) {
                                        TrainingSetRepository(tokenStore).getSetById(setId)?.musclePercentages
                                    } else null
                                    val svg = if (!musclePercentages.isNullOrEmpty()) {
                                        ExerciseRepository(tokenStore).getMuscleSvgByPercentages(musclePercentages)
                                    } else null
                                    resultData = SessionResultData(session, musclePercentages, svg)
                                }
                            }
                        }
                        // if completedSessionId is null — do nothing (training is done, no nav)
                    } else {
                        val setId = training.trainingSet?.id
                        if (setId != null) onTrainingClick(setId, training.id)
                    }
                })
            }
            if (selectedWeek.planTrainings.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.plan_rest_week), color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanHeader(plan: PlanDto, onDeleteClick: () -> Unit) {
    val colors = LocalAppColors.current
    val completedWeeks = plan.weeks.count { it.weekStatus == "Past" }
    val totalWeeks = plan.weeks.size
    val progressFraction = if (totalWeeks > 0) completedWeeks.toFloat() / totalWeeks else 0f
    val animatedProgress by animateFloatAsState(progressFraction, tween(600), label = "week_progress")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.plan_header_title), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
                if (!plan.name.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(plan.name, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
            }
            TextButton(onClick = onDeleteClick) {
                Text(stringResource(R.string.plan_header_delete), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        }

        if (!plan.description.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(
                plan.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        Spacer(Modifier.height(16.dp))

        // Stat chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlanStatChip(label = "${plan.weeksDuration} ${stringResource(R.string.plan_duration_weeks)}")
            PlanStatChip(label = plan.planSubType.replace(Regex("([A-Z])"), " $1").trim())
            if (completedWeeks > 0) {
                PlanStatChip(label = "$completedWeeks / $totalWeeks done", highlight = true)
            }
        }

        // Progress bar
        if (totalWeeks > 0) {
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(Lime)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PlanStatChip(label: String, highlight: Boolean = false) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (highlight) Lime.copy(alpha = 0.15f) else colors.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) Lime else colors.textSecondary
        )
    }
}

@Composable
private fun WeekTabRow(weeks: List<WeekPlanDto>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        itemsIndexed(weeks) { index, week ->
            val isSelected = index == selectedIndex
            val isActive = week.weekStatus == "Active"
            val isPast = week.weekStatus == "Past"
            val colors = LocalAppColors.current
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        when {
                            isSelected -> Lime
                            isActive   -> Lime.copy(alpha = 0.15f)
                            else       -> colors.surfaceVariant
                        }
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isPast && !isSelected) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = colors.textHint,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        "${stringResource(R.string.plan_week_label)} ${week.weekNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isSelected -> colors.background
                            isPast     -> colors.textHint
                            else       -> colors.onBackground
                        },
                        fontWeight = if (isSelected || isActive) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekInfoRow(week: WeekPlanDto) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(16.dp))
            Text(
                "${week.startDate.take(10)} – ${week.endDate.take(10)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        if (week.weekStatus == "Active") {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Lime.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(stringResource(R.string.plan_week_current), style = MaterialTheme.typography.labelSmall, color = Lime, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (week.description.isNotBlank()) {
        Text(
            week.description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp)
        )
    }
}

private fun formatDuration(startIso: String, endIso: String): String? {
    return try {
        val start = java.time.OffsetDateTime.parse(startIso)
        val end = java.time.OffsetDateTime.parse(endIso)
        val minutes = java.time.Duration.between(start, end).toMinutes()
        if (minutes <= 0) null else "~${minutes} min"
    } catch (e: Exception) { null }
}

private fun formatTrainingDate(isoDate: String): String {
    return try {
        val ldt = java.time.LocalDateTime.parse(isoDate)
        val locale = java.util.Locale.getDefault()
        val dayOfWeek = ldt.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
        val day = ldt.dayOfMonth
        val month = ldt.month.getDisplayName(java.time.format.TextStyle.SHORT, locale)
            .replaceFirstChar { it.uppercase() }
        "$dayOfWeek, $day $month"
    } catch (e: Exception) {
        isoDate.take(10)
    }
}

@Composable
private fun TrainingCard(training: PlanTrainingDto, onClick: () -> Unit = {}) {
    val colors = LocalAppColors.current
    val isDone = training.isCompleted
    val hasSet = training.trainingSet != null

    val cardAlpha = if (isDone) 0.65f else 1f
    val borderColor = if (isDone) Lime.copy(alpha = 0.35f) else Lime.copy(alpha = 0.18f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card.copy(alpha = cardAlpha))
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .then(if (hasSet || isDone) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Number circle / completed circle
        if (isDone) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Lime.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Lime,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    training.trainingNumber.toString(),
                    fontSize = 14.sp,
                    color = colors.textSecondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val setName = training.trainingSet?.name
            Text(
                text = if (!setName.isNullOrBlank()) setName else "${stringResource(R.string.plan_training_number)} ${training.trainingNumber}",
                style = MaterialTheme.typography.titleSmall,
                color = if (isDone) colors.textSecondary else colors.onBackground,
                fontWeight = FontWeight.SemiBold
            )
            if (training.description.isNotBlank()) {
                Text(
                    training.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary.copy(alpha = cardAlpha),
                    maxLines = 1
                )
            }
            if (training.startPlannedDate.isNotBlank()) {
                val duration = if (training.endPlannedDate.isNotBlank())
                    formatDuration(training.startPlannedDate, training.endPlannedDate) else null
                val dateText = buildString {
                    append(formatTrainingDate(training.startPlannedDate))
                    if (duration != null) append("  •  $duration")
                }
                Text(
                    dateText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDone) Lime.copy(alpha = 0.7f) else colors.textHint,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        when {
            isDone -> Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Lime,
                modifier = Modifier.size(20.dp)
            )
            hasSet -> Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = colors.textHint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ─── Session Result Sheet ─────────────────────────────────────────────────────

@Composable
private fun SessionResultSheet(data: SessionResultData, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    val session = data.session
    val accent = if (colors.isDark) Lime else LimeDark

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Lime,
            modifier = Modifier.size(52.dp)
        )

        Text(
            session.trainingSetName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )

        Text(
            "Выполнено · ${session.start.take(10)}",
            style = MaterialTheme.typography.bodySmall,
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
                Text(
                    "${session.durationMinutes} мин",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
            }
        }

        // Muscle section
        if (!data.musclePercentages.isNullOrEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Мышечная нагрузка",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )

                // SVG body map
                if (data.muscleSvg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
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
                                val dark = data.muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                                val html = """<!DOCTYPE html><html><head>
                                    <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                    <style>* { -webkit-user-select:none; user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}</style>
                                    </head><body>$dark</body></html>"""
                                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Muscle bars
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
                        val fraction by animateFloatAsState((pct / maxPct).coerceIn(0f, 1f), tween(500), label = "bar_$muscle")
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    muscle.lowercase().replaceFirstChar { it.uppercase() },
                                    fontSize = 12.sp,
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${pct.toInt()}%",
                                    fontSize = 12.sp,
                                    color = accent,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight()
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.4f))))
                                )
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
            Text("Закрыть", fontWeight = FontWeight.Bold)
        }
    }
}
