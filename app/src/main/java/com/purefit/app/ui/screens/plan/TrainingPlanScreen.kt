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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlin.math.roundToInt
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.api.models.PlanTrainingDto
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.api.models.WeekPlanDto
import com.purefit.app.R
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.components.ExerciseGifCycler
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LimeDark
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.NumDisplayMedium
import com.purefit.app.ui.theme.NumLabel
import com.purefit.app.ui.theme.NumWorkoutTitleSmall
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale

// CardSelected — светлый фон для тренировки "сегодня"
private val CardSelected = Color(0xFFF0F0E8)
private val CardSelectedText = Color(0xFF12160A)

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
    onGoHome: () -> Unit = {},
    reloadTrigger: Int = 0
) {
    val context = LocalContext.current
    val viewModel: TrainingPlanViewModel = viewModel(factory = TrainingPlanViewModel.Factory(context))
    val state by viewModel.state.collectAsState()
    val exerciseImages by viewModel.exerciseImages.collectAsState()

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
            is PlanScreenState.Generating -> PlanGeneratingContent(
                status = currentState.status,
                onGoHome = onGoHome
            )
            is PlanScreenState.Active     -> PlanActiveContent(
                plan = currentState.plan,
                exerciseImagesBySetId = exerciseImages,
                onWeekSelected = { week ->
                    viewModel.loadExerciseImagesForSets(
                        week.planTrainings.mapNotNull { it.trainingSet?.id }
                    )
                },
                onDelete = { viewModel.deletePlan { viewModel.loadPlan(); onPlanDeleted() } },
                onTrainingClick = onTrainingClick,
                onCreatePlan = onCreatePlan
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
        modifier = Modifier.fillMaxSize().background(colors.screenBackground),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = Lime)
    }
}

// ─── Generating ───────────────────────────────────────────────────────────────

@Composable
private fun PlanGeneratingContent(
    status: com.purefit.app.data.api.models.PlanStatusDto?,
    onGoHome: () -> Unit
) {
    val colors = LocalAppColors.current
    val weeks = status?.skeletonWeeks

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 24.dp)
    ) {
        // Заголовок
        Text(
            text = "Собираем план",
            style = NumWorkoutTitleSmall.copy(
                fontSize = 40.sp,
                lineHeight = 44.sp,
                color = colors.onBackground
            )
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Обычно меньше минуты. Экран можно закрыть.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )

        Spacer(Modifier.height(36.dp))

        // Диаграмма недель
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            if (weeks != null && weeks.isNotEmpty()) {
                WeekBarsChart(weeks = weeks, colors = colors)
            } else {
                PlaceholderBarsChart(colors = colors)
            }
        }

        Spacer(Modifier.height(20.dp))

        // Карточка с параметрами плана
        if (status != null) {
            BuildingSummaryCard(dto = status)
        }

        Spacer(Modifier.weight(1f))

        // Кнопка "На главную"
        Button(
            onClick = onGoHome,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF242424))
        ) {
            Text(
                text = "На главную",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground
            )
        }
    }
}

@Composable
private fun WeekBarsChart(
    weeks: List<com.purefit.app.data.api.models.PlanWeekSkeletonDto>,
    colors: com.purefit.app.ui.theme.AppColors
) {
    val maxLoad = weeks.maxOf { it.loadPercent }.toFloat().coerceAtLeast(1f)

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        weeks.forEach { week ->
            val frac = week.loadPercent / maxLoad
            val label = week.alias?.ifBlank { "Нед. ${week.weekNumber}" } ?: "Нед. ${week.weekNumber}"
            val dateRange = run {
                val start = week.startDate.orEmpty().substringAfterLast("-").trimStart('0').ifEmpty { "0" }
                val endParts = week.endDate.orEmpty().split("-")
                val end = endParts.getOrNull(2)?.trimStart('0')?.ifEmpty { "0" } ?: ""
                "$start–$end"
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF252525))
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
                Text(
                    text = dateRange,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF888888),
                    modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun PlaceholderBarsChart(colors: com.purefit.app.ui.theme.AppColors) {
    // Заглушка пока skeleton не готов — 4 бара разной высоты
    val fracs = listOf(0.55f, 0.75f, 1.0f, 0.45f)
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        fracs.forEach { frac ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E1E1E))
            )
        }
    }
}


// ─── Failed ───────────────────────────────────────────────────────────────────

@Composable
private fun PlanFailedContent(onRetry: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxSize().background(colors.screenBackground),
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
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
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
        modifier = Modifier.fillMaxSize().background(colors.screenBackground),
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
    exerciseImagesBySetId: Map<String, List<String>> = emptyMap(),
    onWeekSelected: (com.purefit.app.data.api.models.WeekPlanDto) -> Unit = {},
    onDelete: () -> Unit,
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit,
    onCreatePlan: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showCalendar by remember { mutableStateOf(false) }
    var resultData by remember { mutableStateOf<SessionResultData?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val activeWeekIndex = plan.weeks.indexOfFirst { it.weekStatus == "Active" }
        .takeIf { it >= 0 } ?: (plan.weeks.lastIndex.coerceAtLeast(0))
    var selectedWeekIndex by remember { mutableStateOf(activeWeekIndex) }
    val selectedWeek = plan.weeks.getOrNull(selectedWeekIndex)
    val isSelectedActive = selectedWeek?.weekStatus == "Active"

    val allTrainings = remember(plan) { plan.weeks.flatMap { it.planTrainings } }

    // Load exercise images for initially selected week
    LaunchedEffect(selectedWeek) {
        selectedWeek?.let { onWeekSelected(it) }
    }

    if (resultData != null) {
        ModalBottomSheet(
            onDismissRequest = { resultData = null },
            sheetState = sheetState,
            containerColor = colors.surface
        ) {
            SessionResultSheet(data = resultData!!, onDismiss = { resultData = null })
        }
    }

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
            .background(colors.screenBackground),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        // Header: title + date line
        item {
            PlanHeader(
                plan = plan,
                showMenu = showMenu,
                onMenuClick = { showMenu = true },
                onMenuDismiss = { showMenu = false },
                onDeleteClick = { showMenu = false; showDeleteDialog = true }
            )
        }

        // Week bars diagram
        item {
            Spacer(Modifier.height(8.dp))
            PlanWeekBarsSection(
                weeks = plan.weeks,
                activeWeekIndex = activeWeekIndex,
                selectedWeekIndex = selectedWeekIndex,
                onSelect = { idx ->
                    selectedWeekIndex = idx
                    plan.weeks.getOrNull(idx)?.let { onWeekSelected(it) }
                }
            )
            Spacer(Modifier.height(20.dp))
        }

        // Week list header + toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    if (selectedWeek != null) {
                        Text(
                            text = if (showCalendar) currentMonthName(selectedWeek)
                                   else weekFullName(selectedWeek),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Text(
                            text = if (isSelectedActive)
                                "Неделя ${selectedWeekIndex + 1} из ${plan.weeks.size}, сейчас"
                            else
                                "Неделя ${selectedWeekIndex + 1} из ${plan.weeks.size}",
                            fontSize = 13.sp,
                            color = colors.textSecondary
                        )
                    }
                }
                ListMonthToggle(showCalendar = showCalendar, onToggle = { showCalendar = it })
            }
            Spacer(Modifier.height(12.dp))
        }

        // Content: list or calendar
        if (showCalendar) {
            item {
                MonthCalendar(
                    allTrainings = allTrainings,
                    selectedWeek = selectedWeek,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    "Лайм: сделано. Серый: запланировано. Зажми день, чтобы перенести тренировку.",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
            }
        } else {
            if (selectedWeek != null) {
                val sortedTrainings = selectedWeek.planTrainings.sortedBy { it.startPlannedDate }
                items(sortedTrainings, key = { it.id }) { training ->
                    val itemIndex = sortedTrainings.indexOf(training)
                    PlanTrainingCard(
                        training = training,
                        exerciseImages = exerciseImagesBySetId[training.trainingSet?.id] ?: emptyList(),
                        cyclerStartDelayMs = itemIndex * 300L,
                        onClick = {
                            if (training.isCompleted && training.completedSessionId != null) {
                                scope.launch {
                                    val tokenStore = TokenDataStore(context)
                                    val session = SessionRepository(tokenStore).getSessionById(training.completedSessionId)
                                    if (session != null) {
                                        val setId = training.trainingSet?.id
                                        val musclePercentages = if (setId != null)
                                            TrainingSetRepository(tokenStore).getSetById(setId)?.musclePercentages
                                        else null
                                        val svg = if (!musclePercentages.isNullOrEmpty())
                                            ExerciseRepository(tokenStore).getMuscleSvgByPercentages(musclePercentages)
                                        else null
                                        resultData = SessionResultData(session, musclePercentages, svg)
                                    }
                                }
                            } else if (!training.isCompleted) {
                                val setId = training.trainingSet?.id
                                if (setId != null) onTrainingClick(setId, training.id)
                            }
                        }
                    )
                }
                if (selectedWeek.planTrainings.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                stringResource(R.string.plan_rest_week),
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }

        // "О плане" section
        if (!plan.description.isNullOrBlank()) {
            item { AboutPlanSection(plan.description) }
        }

        // "Собрать новый план" button
        item {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCreatePlan() }
                    .padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("+ ", fontSize = 16.sp, color = Lime, fontWeight = FontWeight.SemiBold)
                Text("Собрать новый план", fontSize = 16.sp, color = Lime, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ─── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun PlanHeader(
    plan: PlanDto,
    showMenu: Boolean,
    onMenuClick: () -> Unit,
    onMenuDismiss: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = plan.name ?: "Мой план",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                letterSpacing = (-0.02).sp,
                color = colors.onBackground
            )
            val dateLine = planDateLine(plan.weeks)
            if (dateLine.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = dateLine,
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            }
        }

        Box {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .clickable { onMenuClick() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MoreHoriz,
                    contentDescription = "Меню",
                    tint = colors.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = onMenuDismiss,
                containerColor = colors.surface
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.plan_header_delete), color = MaterialTheme.colorScheme.error) },
                    onClick = onDeleteClick
                )
            }
        }
    }
}

// ─── Week bars diagram (plan screen) ─────────────────────────────────────────

@Composable
private fun PlanWeekBarsSection(
    weeks: List<WeekPlanDto>,
    activeWeekIndex: Int,
    selectedWeekIndex: Int,
    onSelect: (Int) -> Unit
) {
    if (weeks.isEmpty()) return

    val scrollState = rememberScrollState()
    val isScrollable = weeks.size > 4

    Row(
        modifier = if (isScrollable)
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 20.dp)
        else
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        weeks.forEachIndexed { index, week ->
            PlanWeekBarColumn(
                week = week,
                isActive = index == activeWeekIndex,
                isSelected = index == selectedWeekIndex,
                onClick = { onSelect(index) },
                modifier = if (isScrollable) Modifier.width(76.dp) else Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PlanWeekBarColumn(
    week: WeekPlanDto,
    isActive: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current

    val barColor = when {
        isActive   -> Lime
        isSelected -> Color.White
        else       -> Color(0xFF3A3F34)
    }
    val alias = week.alias?.ifBlank { weekPhaseLabel(week.description.orEmpty()) } ?: weekPhaseLabel(week.description.orEmpty())
    val dateRange = weekDateRange(week.startDate, week.endDate)
    val barHeight = (week.loadPercent * 1.05f).roundToInt().dp.coerceAtLeast(40.dp)

    Column(
        modifier = modifier.clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${week.loadPercent}%",
            style = NumLabel.copy(
                fontSize = 20.sp,
                color = colors.onBackground
            )
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(barColor)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = alias,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = dateRange,
            fontSize = 11.sp,
            color = Color(0xFFA5AB99),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** "База — базовая подготовка" → "База" */
private fun weekPhaseLabel(description: String): String {
    val trimmed = description.trim()
    val beforeColon = trimmed.substringBefore(":").trim()
    val beforeDash = trimmed.substringBefore("—").substringBefore("-").trim()
    val candidate = if (beforeColon.length < beforeDash.length) beforeColon else beforeDash
    return if (candidate.length in 2..12) candidate else trimmed.take(10)
}

/** "2026-12-21" + "2026-12-27" → "21–27" (или "28–3" если разные месяцы) */
private fun weekDateRange(startDate: String, endDate: String): String {
    return try {
        val start = LocalDate.parse(startDate.take(10))
        val end = LocalDate.parse(endDate.take(10))
        if (start.month == end.month) "${start.dayOfMonth}–${end.dayOfMonth}"
        else "${start.dayOfMonth}–${end.dayOfMonth}"
    } catch (_: Exception) { "" }
}

// ─── List/Month toggle ────────────────────────────────────────────────────────

@Composable
private fun ListMonthToggle(showCalendar: Boolean, onToggle: (Boolean) -> Unit) {
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        ToggleSegment(label = "Список", selected = !showCalendar, onClick = { onToggle(false) })
        ToggleSegment(label = "Месяц",  selected = showCalendar,  onClick = { onToggle(true) })
    }
}

@Composable
private fun ToggleSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) colors.card else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onBackground else colors.textSecondary
        )
    }
}

private fun currentMonthName(week: WeekPlanDto?): String {
    return try {
        val date = LocalDate.parse(week?.startDate?.take(10) ?: return "Месяц")
        date.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale("ru"))
            .replaceFirstChar { it.uppercase() }
    } catch (_: Exception) { "Месяц" }
}

// ─── Training Card ────────────────────────────────────────────────────────────

@Composable
private fun PlanTrainingCard(
    training: PlanTrainingDto,
    exerciseImages: List<String> = emptyList(),
    cyclerStartDelayMs: Long = 0L,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val isDone = training.isCompleted
    val isToday = isToday(training.startPlannedDate)
    val isSkipped = isPast(training.startPlannedDate) && !isDone && !isToday

    val bgColor = when {
        isToday && !isDone -> Color(0xFFF2F4EC)
        isDone             -> Color(0xFF171A14)
        else               -> colors.card
    }
    val onBg = when {
        isToday && !isDone -> Color(0xFF12160A)
        else               -> colors.onBackground
    }
    val subColor = when {
        isToday && !isDone -> Color(0xFF12160A).copy(alpha = 0.6f)
        else               -> colors.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Date column (40dp, Sofia Sans 32sp)
        DayColumn(isoDate = training.startPlannedDate, isDone = isDone, isToday = isToday, onBg = onBg)

        Spacer(Modifier.width(12.dp))

        // Training image 64×64dp — cycles through exercise gifs
        val gifImages = exerciseImages.ifEmpty {
            listOfNotNull(training.trainingSet?.imageUrl?.takeIf { it.isNotBlank() })
        }
        ExerciseGifCycler(
            images = gifImages,
            startDelayMs = cyclerStartDelayMs,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
        )

        Spacer(Modifier.width(12.dp))

        // Info column
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = training.trainingSet?.name ?: "Тренировка ${training.trainingNumber}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = onBg,
                overflow = TextOverflow.Clip
            )
            Text(
                text = when {
                    isDone    -> doneSubtitle(training)
                    isToday   -> todaySubtitle(training)
                    isSkipped -> "Пропущено"
                    else      -> futureSubtitle(training)
                },
                fontSize = 13.sp,
                color = subColor
            )
        }

        Spacer(Modifier.width(10.dp))

        // Status indicator
        when {
            isToday && !isDone -> Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Lime),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF12160A),
                    modifier = Modifier.size(20.dp)
                )
            }
            isDone -> Icon(
                Icons.Default.Check,
                contentDescription = null,
                tint = Lime,
                modifier = Modifier.size(22.dp)
            )
            else -> Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = colors.textHint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun DayColumn(isoDate: String, isDone: Boolean, isToday: Boolean, onBg: Color) {
    val colors = LocalAppColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(40.dp)
    ) {
        val dt = try {
            java.time.OffsetDateTime.parse(isoDate).toLocalDateTime()
        } catch (_: Exception) {
            runCatching { LocalDateTime.parse(isoDate) }.getOrNull()
        }
        if (dt != null) {
            Text(
                text = dt.dayOfMonth.toString(),
                style = NumDisplayMedium.copy(
                    fontSize = 32.sp,
                    lineHeight = 34.sp,
                    color = if (isDone) colors.textSecondary else onBg
                )
            )
            Text(
                text = dt.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("ru")).lowercase(),
                fontSize = 11.sp,
                color = if (isDone) colors.textHint else onBg.copy(alpha = 0.6f)
            )
        }
    }
}

private fun doneSubtitle(training: PlanTrainingDto): String {
    val mins = trainingDurationMins(training.startPlannedDate, training.endPlannedDate)
    return if (mins != null) "Сделано за $mins мин" else "Выполнено"
}

private fun todaySubtitle(training: PlanTrainingDto): String {
    val mins = trainingDurationMins(training.startPlannedDate, training.endPlannedDate)
    val exercises = training.trainingSet?.exerciseCount ?: 0
    return when {
        mins != null && exercises > 0 -> "Сегодня, $mins мин, $exercises ${exerciseLabel(exercises)}"
        mins != null -> "Сегодня, $mins мин"
        else -> "Сегодня"
    }
}

private fun futureSubtitle(training: PlanTrainingDto): String {
    val mins = trainingDurationMins(training.startPlannedDate, training.endPlannedDate)
    val exercises = training.trainingSet?.exerciseCount ?: 0
    return when {
        mins != null && exercises > 0 -> "$mins мин, $exercises ${exerciseLabel(exercises)}"
        mins != null                  -> "$mins мин"
        else                          -> training.description.orEmpty().take(40)
    }
}

private fun exerciseLabel(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11      -> "упражнение"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "упражнения"
    else                               -> "упражнений"
}

private fun isPast(isoDate: String): Boolean {
    return try {
        val dt = try {
            java.time.OffsetDateTime.parse(isoDate).toLocalDateTime()
        } catch (_: Exception) {
            LocalDateTime.parse(isoDate)
        }
        dt.toLocalDate() < LocalDate.now()
    } catch (_: Exception) { false }
}

private fun planDateLine(weeks: List<WeekPlanDto>): String {
    return try {
        val start = LocalDate.parse(weeks.first().startDate.take(10))
        val end   = LocalDate.parse(weeks.last().endDate.take(10))
        val n     = weeks.size
        "${start.dayOfMonth} ${monthNameGenitive(start.month)} – ${end.dayOfMonth} ${monthNameGenitive(end.month)}, ${weeksLabel(n)}"
    } catch (_: Exception) { "" }
}

private fun monthNameGenitive(month: java.time.Month): String = when (month) {
    java.time.Month.JANUARY   -> "января"
    java.time.Month.FEBRUARY  -> "февраля"
    java.time.Month.MARCH     -> "марта"
    java.time.Month.APRIL     -> "апреля"
    java.time.Month.MAY       -> "мая"
    java.time.Month.JUNE      -> "июня"
    java.time.Month.JULY      -> "июля"
    java.time.Month.AUGUST    -> "августа"
    java.time.Month.SEPTEMBER -> "сентября"
    java.time.Month.OCTOBER   -> "октября"
    java.time.Month.NOVEMBER  -> "ноября"
    java.time.Month.DECEMBER  -> "декабря"
}

private fun weeksLabel(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11      -> "$n неделя"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "$n недели"
    else                               -> "$n недель"
}

private fun weekFullName(week: WeekPlanDto): String =
    week.description.ifBlank { week.alias ?: "Неделя ${week.weekNumber}" }

private fun trainingDurationMins(startIso: String, endIso: String): Long? {
    return try {
        if (endIso.isBlank()) return null
        val start = java.time.OffsetDateTime.parse(startIso)
        val end = java.time.OffsetDateTime.parse(endIso)
        val m = java.time.Duration.between(start, end).toMinutes()
        if (m <= 0) null else m
    } catch (_: Exception) { null }
}

private fun isToday(isoDate: String): Boolean {
    return try {
        val date = try {
            java.time.OffsetDateTime.parse(isoDate).toLocalDate()
        } catch (_: Exception) {
            LocalDateTime.parse(isoDate).toLocalDate()
        }
        date == LocalDate.now()
    } catch (_: Exception) { false }
}

// ─── About plan section ───────────────────────────────────────────────────────

@Composable
private fun AboutPlanSection(description: String) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 16.dp)
    ) {
        Text(
            text = "О плане",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = colors.onBackground
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            fontSize = 15.sp,
            color = Color(0xFFCDD2C2),
            lineHeight = 22.sp
        )
    }
}

// ─── Month calendar ───────────────────────────────────────────────────────────

@Composable
private fun MonthCalendar(
    allTrainings: List<PlanTrainingDto>,
    selectedWeek: WeekPlanDto?,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current

    // Determine display month from selected week start, fallback to today
    val displayMonth = remember(selectedWeek) {
        try {
            LocalDate.parse(selectedWeek?.startDate?.take(10) ?: "").let {
                java.time.YearMonth.of(it.year, it.month)
            }
        } catch (_: Exception) {
            java.time.YearMonth.now()
        }
    }

    // Build set of training days → map date → isDone
    // Uses OffsetDateTime.parse first (handles 'Z' / '+00:00' UTC suffix from server),
    // falls back to plain LocalDateTime for dates without timezone info.
    val trainingDays = remember(allTrainings) {
        buildMap<LocalDate, Boolean> {
            allTrainings.forEach { t ->
                val d: LocalDate? = try {
                    java.time.OffsetDateTime.parse(t.startPlannedDate)
                        .atZoneSameInstant(java.time.ZoneId.systemDefault())
                        .toLocalDate()
                } catch (_: Exception) {
                    try {
                        LocalDateTime.parse(t.startPlannedDate.trimEnd('Z')).toLocalDate()
                    } catch (_: Exception) { null }
                }
                if (d != null) {
                    val existing = this[d]
                    if (existing == null || (!existing && t.isCompleted)) put(d, t.isCompleted)
                }
            }
        }
    }

    val today = LocalDate.now()
    val firstDayOfMonth = displayMonth.atDay(1)
    // Monday-based offset (1=Mon...7=Sun → 0-based offset)
    val startOffset = (firstDayOfMonth.dayOfWeek.value - 1)
    val daysInMonth = displayMonth.lengthOfMonth()

    val dayLabels = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp)
    ) {
        // Day-of-week headers
        Row(modifier = Modifier.fillMaxWidth()) {
            dayLabels.forEach { label ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 11.sp, color = colors.textSecondary, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        // Day grid
        val totalCells = startOffset + daysInMonth
        val rows = (totalCells + 6) / 7
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayNumber = cellIndex - startOffset + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dayNumber in 1..daysInMonth) {
                            val date = displayMonth.atDay(dayNumber)
                            val isDone = trainingDays[date] == true
                            val isPlanned = trainingDays.containsKey(date) && !isDone
                            val isDateToday = date == today

                            val circleBg = when {
                                isDone       -> Lime
                                isDateToday  -> if (isPlanned) Color.White else Color.Transparent
                                isPlanned    -> colors.surfaceVariant
                                else         -> Color.Transparent
                            }
                            val textCol = when {
                                isDone      -> CardSelectedText
                                isDateToday -> if (isPlanned) CardSelectedText else colors.onBackground
                                isPlanned   -> colors.onBackground
                                else        -> colors.textSecondary
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(circleBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    dayNumber.toString(),
                                    fontSize = 13.sp,
                                    color = textCol,
                                    fontWeight = if (isDone || isDateToday) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ─── Session Result Sheet ─────────────────────────────────────────────────────

@Composable
private fun SessionResultSheet(data: SessionResultData, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    val session = data.session
    val accent = if (colors.isDark) Lime else LimeDark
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

                if (data.muscleSvg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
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
