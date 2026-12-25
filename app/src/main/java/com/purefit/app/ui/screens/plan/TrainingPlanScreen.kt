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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.*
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
import androidx.compose.ui.viewinterop.AndroidView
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
        modifier = Modifier.fillMaxSize().background(colors.background),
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
            .background(colors.background)
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 24.dp)
    ) {
        // Заголовок
        Text(
            text = "Собираем план",
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            color = colors.onBackground,
            lineHeight = 44.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Обычно меньше минуты. Экран можно закрыть.",
            fontSize = 15.sp,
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
            PlanParamsCard(status = status, colors = colors)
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
                color = colors.onBackground,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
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
            val label = week.alias.ifBlank { "Нед. ${week.weekNumber}" }
            val dateRange = run {
                val start = week.startDate.substringAfterLast("-").trimStart('0').ifEmpty { "0" }
                val endParts = week.endDate.split("-")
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
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                )
                Text(
                    text = dateRange,
                    color = Color(0xFF888888),
                    fontSize = 12.sp,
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

@Composable
private fun PlanParamsCard(
    status: com.purefit.app.data.api.models.PlanStatusDto,
    colors: com.purefit.app.ui.theme.AppColors
) {
    // Определяем название цели
    val planLabel = try {
        com.purefit.app.data.api.models.PlanType.valueOf(status.planType).label
    } catch (_: Exception) { status.planType }

    val subTypeLabel = try {
        com.purefit.app.data.api.models.PlanSubType.valueOf(status.planSubType).label
    } catch (_: Exception) { status.planSubType }

    // Извлекаем спорт из goalMetadata для Performance/Competitions
    val titleText = if (status.planSubType == "Competitions" && !status.goalMetadata.isNullOrBlank()) {
        runCatching {
            org.json.JSONObject(status.goalMetadata).optString("sport")
                .takeIf { it.isNotBlank() } ?: subTypeLabel
        }.getOrDefault(subTypeLabel)
    } else {
        subTypeLabel
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1A1A1A)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Цель
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = planLabel,
                    fontSize = 12.sp,
                    color = Color(0xFF888888),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(12.dp))

            // Тренировки
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${status.sessionsPerWeek} × ${status.sessionDurationMinutes}",
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    color = Color.White
                )
                Text(
                    text = "мин/нед",
                    fontSize = 12.sp,
                    color = Color(0xFF888888)
                )
            }

            Spacer(Modifier.width(12.dp))

            // Длительность
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${status.planDurationWeeks}",
                    fontWeight = FontWeight.Black,
                    fontSize = 17.sp,
                    color = Color.White
                )
                Text(
                    text = "недель",
                    fontSize = 12.sp,
                    color = Color(0xFF888888)
                )
            }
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

    // All training dates for calendar
    val allTrainings = remember(plan) {
        plan.weeks.flatMap { it.planTrainings }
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
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // ── Header ───────────────────────────────────────────────────────────────
        item {
            PlanHeader(
                plan = plan,
                showMenu = showMenu,
                onMenuClick = { showMenu = true },
                onMenuDismiss = { showMenu = false },
                onDeleteClick = { showMenu = false; showDeleteDialog = true }
            )
        }

        // ── Phase/week cards ─────────────────────────────────────────────────────
        item {
            PhaseWeekCards(
                weeks = plan.weeks,
                selectedIndex = selectedWeekIndex,
                onSelect = { selectedWeekIndex = it }
            )
            Spacer(Modifier.height(20.dp))
        }

        // ── Список / Месяц toggle ────────────────────────────────────────────────
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showCalendar) currentMonthName(selectedWeek) else "Эта неделя",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )
                ListMonthToggle(showCalendar = showCalendar, onToggle = { showCalendar = it })
            }
            Spacer(Modifier.height(12.dp))
        }

        // ── Content ──────────────────────────────────────────────────────────────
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
                val sortedTrainings = selectedWeek.planTrainings
                    .sortedBy { it.startPlannedDate }
                items(sortedTrainings, key = { it.id }) { training ->
                    PlanTrainingCard(
                        training = training,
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

        // ── New plan button ───────────────────────────────────────────────────────
        item {
            Spacer(Modifier.height(16.dp))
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
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 32.sp,
                color = colors.onBackground
            )
            if (!plan.description.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = plan.description,
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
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

// ─── Phase week cards ─────────────────────────────────────────────────────────

@Composable
private fun PhaseWeekCards(
    weeks: List<WeekPlanDto>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalAppColors.current

    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(weeks.size) { index ->
            val week = weeks[index]
            val isSelected = index == selectedIndex
            val isActive = week.weekStatus == "Active"

            // Cascade sizing: selected/active = largest
            val cardHeight: Dp = when {
                isSelected || isActive -> 92.dp
                index == selectedIndex + 1 || index == activeIdx(weeks) + 1 -> 76.dp
                index == selectedIndex + 2 || index == activeIdx(weeks) + 2 -> 68.dp
                else -> 60.dp
            }

            val bgColor = when {
                isSelected -> Lime
                else       -> colors.surfaceVariant
            }
            val textColor = when {
                isSelected -> CardSelectedText
                isActive   -> colors.onBackground
                else       -> colors.textSecondary
            }

            Box(
                modifier = Modifier
                    .width(90.dp)
                    .height(cardHeight)
                    .clip(RoundedCornerShape(18.dp))
                    .background(bgColor)
                    .clickable { onSelect(index) }
                    .padding(12.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        text = weekPhaseLabel(week.description),
                        fontSize = if (isSelected) 15.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = weekDateRange(week.startDate, week.endDate),
                        fontSize = 11.sp,
                        color = if (isSelected) CardSelectedText.copy(alpha = 0.65f) else colors.textHint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private fun activeIdx(weeks: List<WeekPlanDto>): Int =
    weeks.indexOfFirst { it.weekStatus == "Active" }.takeIf { it >= 0 } ?: 0

/** "База — базовая подготовка" → "База" */
private fun weekPhaseLabel(description: String): String {
    val trimmed = description.trim()
    val beforeColon = trimmed.substringBefore(":").trim()
    val beforeDash = trimmed.substringBefore("—").substringBefore("-").trim()
    val candidate = if (beforeColon.length < beforeDash.length) beforeColon else beforeDash
    return if (candidate.length in 2..10) candidate else trimmed.take(8)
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
private fun PlanTrainingCard(training: PlanTrainingDto, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    val isDone = training.isCompleted
    val isToday = isToday(training.startPlannedDate)

    val bgColor = when {
        isToday && !isDone -> CardSelected
        else               -> colors.card
    }
    val onBg = when {
        isToday && !isDone -> CardSelectedText
        else               -> colors.onBackground
    }
    val subColor = when {
        isToday && !isDone -> CardSelectedText.copy(alpha = 0.6f)
        isDone             -> colors.textSecondary
        else               -> colors.textSecondary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Day number column
        DayColumn(isoDate = training.startPlannedDate, isDone = isDone, isToday = isToday, onBg = onBg)

        // Info column
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = training.trainingSet?.name ?: "Тренировка ${training.trainingNumber}",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = onBg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when {
                    isDone  -> doneSubtitle(training)
                    isToday -> todaySubtitle(training)
                    else    -> futureSubtitle(training)
                },
                fontSize = 13.sp,
                color = subColor,
                maxLines = 1
            )
        }

        // Trailing icon
        when {
            isDone  -> Icon(Icons.Default.CheckCircle, null, tint = Lime, modifier = Modifier.size(20.dp))
            isToday -> Icon(Icons.Default.PlayArrow, null, tint = CardSelectedText, modifier = Modifier.size(20.dp))
            else    -> Icon(Icons.Default.PlayArrow, null, tint = colors.textHint, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun DayColumn(isoDate: String, isDone: Boolean, isToday: Boolean, onBg: Color) {
    val colors = LocalAppColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(32.dp)
    ) {
        val dt = runCatching { LocalDateTime.parse(isoDate) }.getOrNull()
        if (dt != null) {
            Text(
                text = dt.dayOfMonth.toString(),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDone) colors.textSecondary else onBg,
                lineHeight = 26.sp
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
    return if (mins != null) "Сегодня, $mins мин" else "Сегодня"
}

private fun futureSubtitle(training: PlanTrainingDto): String {
    val mins = trainingDurationMins(training.startPlannedDate, training.endPlannedDate)
    return if (mins != null) "$mins мин" else training.description.take(40)
}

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
        val dt = LocalDateTime.parse(isoDate)
        val today = LocalDate.now()
        dt.toLocalDate() == today
    } catch (_: Exception) { false }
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

    // Build set of training days → map date → (isDone, isToday)
    val trainingDays = remember(allTrainings) {
        buildMap<LocalDate, Boolean> {  // date → isDone
            allTrainings.forEach { t ->
                try {
                    val d = LocalDateTime.parse(t.startPlannedDate).toLocalDate()
                    val existing = this[d]
                    if (existing == null || (!existing && t.isCompleted)) {
                        put(d, t.isCompleted)
                    }
                } catch (_: Exception) { }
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
