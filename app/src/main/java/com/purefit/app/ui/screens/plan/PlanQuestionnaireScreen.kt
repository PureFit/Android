package com.purefit.app.ui.screens.plan

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.BuildConfig
import com.purefit.app.R
import com.purefit.app.data.api.models.*
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.screens.paywall.PaywallScreen
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import java.util.Calendar
import kotlin.math.roundToInt

// Light card color (selected state) — works on both light and dark themes
private val CardSelected = Color(0xFFF0F0E8)
private val CardSelectedText = Color(0xFF12160A)

@Composable
fun PlanQuestionnaireScreen(
    onDone: () -> Unit,
    onSkip: () -> Unit,
    onGetCheckoutUrl: suspend (priceId: String) -> String?,
    isPro: Boolean = false
) {
    val context = LocalContext.current
    val vm: PlanQuestionnaireViewModel = viewModel(factory = PlanQuestionnaireViewModel.Factory(context))
    val state by vm.state.collectAsState()
    var showPaywall by remember { mutableStateOf(false) }

    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalAppColors.current.background)
        ) {
            QuestionnaireHeader(
                step = state.step,
                onBack = if (state.step == QuestionnaireStep.PlanTypeSelection) onSkip else vm::goBack,
                showSkip = state.step == QuestionnaireStep.PlanTypeSelection,
                onSkip = onSkip
            )

            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    slideInHorizontally(tween(300)) { it } + fadeIn(tween(300)) togetherWith
                    slideOutHorizontally(tween(300)) { -it } + fadeOut(tween(300))
                },
                label = "step"
            ) { step ->
                when (step) {
                    QuestionnaireStep.PlanTypeSelection ->
                        PlanTypeStep(
                            selected = state.selectedPlanType,
                            onSelect = vm::selectPlanType
                        )

                    QuestionnaireStep.SubTypeSelection ->
                        SubTypeStep(
                            planType = state.selectedPlanType!!,
                            selected = state.selectedSubType,
                            onSelect = vm::selectSubType
                        )

                    QuestionnaireStep.GoalMetadata ->
                        GoalMetadataStep(
                            subType = state.selectedSubType!!,
                            metadata = state.goalMetadata,
                            onUpdate = vm::updateMetadata,
                            onNext = vm::nextFromGoalMetadata
                        )

                    QuestionnaireStep.CommonParams -> {
                        val subtitle = buildCommonParamsSubtitle(state)
                        CommonParamsStep(
                            params = state.commonParams,
                            subtitle = subtitle,
                            onToggleDay = vm::toggleTrainingDay,
                            onDurationChange = vm::setSessionDuration,
                            onLocationChange = vm::setLocation,
                            isSubmitting = state.isSubmitting,
                            error = state.error,
                            onSubmit = { if (isPro != false) vm.submit() else showPaywall = true }
                        )
                    }
                }
            }
        }

        if (showPaywall) {
            Box(modifier = Modifier.fillMaxSize().background(LocalAppColors.current.background)) {
                PaywallScreen(
                    monthlyPriceId = BuildConfig.STRIPE_MONTHLY_PRICE_ID,
                    annualPriceId = BuildConfig.STRIPE_ANNUAL_PRICE_ID,
                    onGetCheckoutUrl = onGetCheckoutUrl,
                    onDismiss = {
                        showPaywall = false
                        vm.submit()
                    }
                )
            }
        }
    }
}

private fun buildCommonParamsSubtitle(state: QuestionnaireUiState): String {
    val meta = state.goalMetadata
    val params = state.commonParams
    return buildString {
        if (meta is GoalMetadataState.Competitions) {
            if (meta.sport.isNotBlank()) append(meta.sport)
            if (meta.competitionDate.isNotBlank()) {
                if (isNotEmpty()) append(", ")
                // "дд.мм.гггг" → "турнир D месяца"
                runCatching {
                    val parts = meta.competitionDate.split(".")
                    val monthNames = listOf("", "января", "февраля", "марта", "апреля", "мая", "июня",
                        "июля", "августа", "сентября", "октября", "ноября", "декабря")
                    append("турнир ${parts[0].trimStart('0')} ${monthNames.getOrElse(parts[1].toInt()) { "" }}")
                }
            }
        } else {
            state.selectedSubType?.label?.let { append(it) }
        }
        if (isNotEmpty()) append(". ")
        append("План на ${params.planDurationWeeks} недель.")
    }
}

// ─── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun QuestionnaireHeader(
    step: QuestionnaireStep,
    onBack: () -> Unit,
    showSkip: Boolean,
    onSkip: () -> Unit
) {
    val colors = LocalAppColors.current
    val stepIndex = step.ordinal + 1
    val totalSteps = QuestionnaireStep.entries.size

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back / dismiss button — always visible
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = colors.onBackground,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(Modifier.weight(1f))
            Text(
                text = "Шаг $stepIndex из $totalSteps",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textSecondary
            )
            Spacer(Modifier.weight(1f))

            if (showSkip) {
                TextButton(onClick = onSkip) {
                    Text("Позже", fontSize = 14.sp, color = colors.textSecondary)
                }
            } else {
                Spacer(Modifier.width(72.dp))
            }
        }

        // 4-segment progress bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(totalSteps) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (idx < stepIndex) Lime else colors.surfaceVariant)
                )
            }
        }
    }
}

// ─── Шаг 1: Выбор PlanType ───────────────────────────────────────────────────

@Composable
private fun PlanTypeStep(
    selected: PlanType?,
    onSelect: (PlanType) -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 32.dp)
    ) {
        Text(
            text = "Ради чего\nтренируешься?",
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground,
            lineHeight = 34.sp
        )
        Spacer(Modifier.height(24.dp))

        PlanType.entries.forEach { type ->
            val isSelected = type == selected
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) CardSelected else colors.surface)
                    .clickable { onSelect(type) }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Text(
                    text = type.label,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isSelected) CardSelectedText else colors.onBackground
                )
                if (isSelected && type.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = type.description,
                        fontSize = 14.sp,
                        color = CardSelectedText.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

// ─── Шаг 2: Выбор SubType ────────────────────────────────────────────────────

@Composable
private fun SubTypeStep(
    planType: PlanType,
    selected: PlanSubType?,
    onSelect: (PlanSubType) -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 32.dp)
    ) {
        Text(
            text = "Что сейчас важнее?",
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Цель: ${planType.label}",
            fontSize = 14.sp,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(24.dp))

        planType.subTypes().forEach { subType ->
            val isSelected = subType == selected
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) CardSelected else colors.surface)
                    .clickable { onSelect(subType) }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Text(
                    text = subType.label,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isSelected) CardSelectedText else colors.onBackground
                )
                if (isSelected && subType.description.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subType.description,
                        fontSize = 14.sp,
                        color = CardSelectedText.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}

// ─── Шаг 3: GoalMetadata ─────────────────────────────────────────────────────

@Composable
private fun GoalMetadataStep(
    subType: PlanSubType,
    metadata: GoalMetadataState,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit,
    onNext: () -> Unit
) {
    val colors = LocalAppColors.current

    val title = when (metadata) {
        is GoalMetadataState.Competitions -> "Какой спорт и\nкогда старт?"
        else -> subType.label
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 32.dp)
    ) {
        Text(
            text = title,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.onBackground,
            lineHeight = 34.sp
        )
        Spacer(Modifier.height(24.dp))

        when (metadata) {
            is GoalMetadataState.Competitions -> CompetitionsFields(metadata, onUpdate)
            is GoalMetadataState.StrengthGain -> StrengthGainFields(metadata, onUpdate)
            is GoalMetadataState.Endurance    -> EnduranceFields(metadata, onUpdate)
            is GoalMetadataState.Custom       -> CustomFields(metadata, onUpdate)
            is GoalMetadataState.FatLoss      -> FatLossFields(metadata, onUpdate)
            is GoalMetadataState.Hypertrophy  -> HypertrophyFields(metadata, onUpdate)
            is GoalMetadataState.BodyPartFocus -> BodyPartFocusFields(metadata, onUpdate)
            is GoalMetadataState.PostureAndBack -> PostureFields(metadata, onUpdate)
            is GoalMetadataState.GFP          -> GFPFields(metadata, onUpdate)
            else -> {}
        }

        Spacer(Modifier.height(32.dp))
        PureFitButton("Дальше", onClick = onNext)
    }
}

// ─── Поля — Соревнования (Step 3 redesigned) ─────────────────────────────────

private val CHIPS_VISIBLE_COUNT = 9

@Composable
private fun CompetitionsFields(
    m: GoalMetadataState.Competitions,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    val colors = LocalAppColors.current
    var searchQuery by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val filteredSports = remember(searchQuery) {
        if (searchQuery.isBlank()) predefinedSports
        else predefinedSports.filter { it.contains(searchQuery, ignoreCase = true) }
    }
    val visibleSports = when {
        searchQuery.isNotBlank() -> filteredSports
        showAll -> filteredSports
        else -> filteredSports.take(CHIPS_VISIBLE_COUNT)
    }
    val hiddenCount = if (searchQuery.isBlank() && !showAll) (filteredSports.size - CHIPS_VISIBLE_COUNT).coerceAtLeast(0) else 0

    // ── Search field ──────────────────────────────────────────────────────────
    OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Найти вид спорта", color = colors.textHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = colors.surfaceVariant,
            focusedBorderColor = Lime
        )
    )

    Spacer(Modifier.height(16.dp))

    // ── Sport chips ───────────────────────────────────────────────────────────
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visibleSports.forEach { sport ->
            val selected = m.sport == sport
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(if (selected) CardSelected else colors.surface)
                    .clickable {
                        onUpdate { (it as GoalMetadataState.Competitions).copy(sport = sport) }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = sport,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) CardSelectedText else colors.onBackground
                )
            }
        }
        if (hiddenCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .clickable { showAll = true }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text("Ещё $hiddenCount", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Lime)
            }
        }
    }

    Spacer(Modifier.height(24.dp))

    // ── Date section ──────────────────────────────────────────────────────────
    Text("Дата старта", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
    Spacer(Modifier.height(10.dp))

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surface)
            .clickable { showDatePicker = true }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (m.competitionDate.isBlank()) "Выбрать дату" else formatDisplayDate(m.competitionDate),
            fontSize = 16.sp,
            fontWeight = if (m.competitionDate.isBlank()) FontWeight.Normal else FontWeight.Medium,
            color = if (m.competitionDate.isBlank()) colors.textHint else colors.onBackground
        )
        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
    }

    if (m.competitionDate.isNotBlank()) {
        val daysLeft = parseDaysLeft(m.competitionDate)
        val weeksLeft = daysLeft?.let { it / 7 }
        if (daysLeft != null) {
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "$daysLeft",
                    fontSize = 52.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onBackground
                )
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text("дня до старта", fontSize = 13.sp, color = colors.textSecondary)
                    if (weeksLeft != null) {
                        Text("План на $weeksLeft недели", fontSize = 12.sp, color = colors.textHint)
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    pickerState.selectedDateMillis?.let { millis ->
                        val cal = Calendar.getInstance().apply { timeInMillis = millis }
                        val day = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
                        val month = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
                        val year = cal.get(Calendar.YEAR)
                        onUpdate { (it as GoalMetadataState.Competitions).copy(competitionDate = "$day.$month.$year") }
                    }
                }) { Text(stringResource(R.string.plan_ok)) }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = pickerState) }
    }
}

private fun formatDisplayDate(ddmmyyyy: String): String {
    return runCatching {
        val parts = ddmmyyyy.split(".")
        "${parts[1]}/${parts[0]}/${parts[2]}"
    }.getOrDefault(ddmmyyyy)
}

private fun parseDaysLeft(ddmmyyyy: String): Int? {
    return runCatching {
        val parts = ddmmyyyy.split(".")
        val cal = Calendar.getInstance().apply {
            set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt(), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val diff = ((cal.timeInMillis - System.currentTimeMillis()) / 86_400_000L).toInt()
        if (diff > 0) diff else null
    }.getOrNull()
}

// ─── Прочие metadata поля (оставлены как есть) ───────────────────────────────

@Composable
private fun StrengthGainFields(m: GoalMetadataState.StrengthGain, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QField("Целевая часть тела", m.targetBodyPart) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetBodyPart = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевое упражнение", m.targetExercise) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetExercise = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Текущий максимум, кг", m.currentMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(currentMaxKg = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой максимум, кг", m.targetMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetMaxKg = v) } }
}

@Composable
private fun EnduranceFields(m: GoalMetadataState.Endurance, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QChips("Вид активности", enduranceActivities, m.activity) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(activity = v) } }
    Spacer(Modifier.height(16.dp))
    QField("Текущий результат", m.currentResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(currentResult = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой результат", m.targetResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(targetResult = v) } }
}

@Composable
private fun CustomFields(m: GoalMetadataState.Custom, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QMultiSelect("Целевые мышцы", muscleOptions, m.focusMuscles) { item ->
        onUpdate { meta ->
            val current = (meta as GoalMetadataState.Custom).focusMuscles.toMutableList()
            if (item in current) current.remove(item) else current.add(item)
            meta.copy(focusMuscles = current)
        }
    }
    Spacer(Modifier.height(16.dp))
    QField("Акцент на упражнения", m.focusExercises) { v -> onUpdate { (it as GoalMetadataState.Custom).copy(focusExercises = v) } }
}

@Composable
private fun FatLossFields(m: GoalMetadataState.FatLoss, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QField("Калории в день (примерно)", m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой вес, кг", m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(targetWeightKg = v) } }
}

@Composable
private fun HypertrophyFields(m: GoalMetadataState.Hypertrophy, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QField("Калории в день (примерно)", m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой вес, кг (необязательно)", m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(targetWeightKg = v) } }
    Spacer(Modifier.height(16.dp))
    QMultiSelect("Приоритетные мышцы", muscleOptions, m.targetMuscles) { item ->
        onUpdate { meta ->
            val current = (meta as GoalMetadataState.Hypertrophy).targetMuscles.toMutableList()
            if (item in current) current.remove(item) else current.add(item)
            meta.copy(targetMuscles = current)
        }
    }
}

@Composable
private fun BodyPartFocusFields(m: GoalMetadataState.BodyPartFocus, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QChips("Зона", bodyPartOptions, m.bodyPart) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(bodyPart = v) } }
    Spacer(Modifier.height(16.dp))
    QChips("Характер работы", listOf("Рельеф", "Масса"), m.characteristic) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(characteristic = v) } }
}

@Composable
private fun PostureFields(m: GoalMetadataState.PostureAndBack, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QField("Симптомы или жалобы", m.symptoms, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.PostureAndBack).copy(symptoms = v) } }
}

@Composable
private fun GFPFields(m: GoalMetadataState.GFP, onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit) {
    QField("Пожелания", m.description, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.GFP).copy(description = v) } }
}

// ─── Шаг 4: Когда и где ──────────────────────────────────────────────────────

private val dayNames = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private val locationOptions = listOf(
    Triple("gym",        "Зал",               "Штанги, тренажёры, блоки"),
    Triple("home",       "Дом",               "Гантели, резинки, коврик"),
    Triple("bodyweight", "Без оборудования",  "Только вес тела")
)

@Composable
private fun CommonParamsStep(
    params: CommonParamsState,
    subtitle: String,
    onToggleDay: (Int) -> Unit,
    onDurationChange: (Int) -> Unit,
    onLocationChange: (String) -> Unit,
    isSubmitting: Boolean,
    error: String?,
    onSubmit: () -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // ── Title ──────────────────────────────────────────────────────────────
        Column {
            Text(
                text = "Когда и где\nтренируешься?",
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onBackground,
                lineHeight = 34.sp
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(text = subtitle, fontSize = 13.sp, color = colors.textSecondary)
            }
        }

        // ── Days of week ───────────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Дни недели", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                dayNames.forEachIndexed { idx, name ->
                    val selected = idx in params.trainingDays
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) CardSelected else colors.surface)
                            .clickable { onToggleDay(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) CardSelectedText else colors.textSecondary
                        )
                    }
                }
            }
            Text(
                text = "Выбрано дней: ${params.trainingDays.size}",
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }

        // ── Duration slider ───────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Длительность", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                Text(
                    text = "${params.sessionDurationMinutes} МИН",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onBackground
                )
            }
            Slider(
                value = params.sessionDurationMinutes.toFloat(),
                onValueChange = { onDurationChange(it.roundToInt()) },
                valueRange = 30f..90f,
                steps = 3,
                colors = SliderDefaults.colors(
                    thumbColor = Lime,
                    activeTrackColor = Lime,
                    inactiveTrackColor = colors.surfaceVariant
                )
            )
        }

        // ── Location ──────────────────────────────────────────────────────────
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Место", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            locationOptions.forEach { (key, name, desc) ->
                val selected = params.location == key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .then(
                            if (selected) Modifier.border(2.dp, Lime, RoundedCornerShape(16.dp))
                            else Modifier
                        )
                        .clickable { onLocationChange(key) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                        Text(desc, fontSize = 12.sp, color = colors.textSecondary)
                    }
                    if (selected) {
                        Box(
                            modifier = Modifier.size(26.dp).clip(CircleShape).background(Lime),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = CardSelectedText, modifier = Modifier.size(14.dp))
                        }
                    } else {
                        Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(colors.surfaceVariant))
                    }
                }
            }
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        PureFitButton("Собрать план", isLoading = isSubmitting, onClick = onSubmit)
        Spacer(Modifier.navigationBarsPadding())
    }
}

// ─── Переиспользуемые UI компоненты ─────────────────────────────────────────

@Composable
private fun QField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        singleLine = singleLine,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = LocalAppColors.current.surfaceVariant,
            focusedBorderColor = Lime
        )
    )
}

@Composable
private fun QChips(label: String?, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val colors = LocalAppColors.current
    Column {
        label?.let {
            Text(it, fontSize = 14.sp, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val sel = opt == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(if (sel) CardSelected else colors.surface)
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(opt, fontSize = 13.sp,
                        color = if (sel) CardSelectedText else colors.textSecondary,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun QMultiSelect(label: String?, options: List<String>, selected: List<String>, onToggle: (String) -> Unit) {
    val colors = LocalAppColors.current
    Column {
        label?.let {
            Text(it, fontSize = 14.sp, color = colors.textSecondary)
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val sel = opt in selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(if (sel) CardSelected else colors.surface)
                        .border(1.dp, if (sel) Lime else colors.surfaceVariant, RoundedCornerShape(50.dp))
                        .clickable { onToggle(opt) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(opt, fontSize = 13.sp,
                        color = if (sel) CardSelectedText else colors.textSecondary,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}
