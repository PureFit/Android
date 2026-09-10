package com.purefit.app.ui.screens.plan

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.*
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import coil.compose.AsyncImage
import com.purefit.app.ui.screens.catalog.EquipmentImageMap
import java.util.Calendar

@Composable
fun PlanQuestionnaireScreen(
    onDone: () -> Unit,     // вызывается когда план отправлен → переходим на экран ожидания
    onSkip: () -> Unit      // пропустить
) {
    val context = LocalContext.current
    val vm: PlanQuestionnaireViewModel = viewModel(factory = PlanQuestionnaireViewModel.Factory(context))
    val state by vm.state.collectAsState()

    LaunchedEffect(state.done) {
        if (state.done) onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalAppColors.current.background)
    ) {
        // ── Header ────────────────────────────────────────────────────────────
        QuestionnaireHeader(
            step = state.step,
            onBack = if (state.step == QuestionnaireStep.PlanTypeSelection) null else vm::goBack,
            onSkip = if (state.step == QuestionnaireStep.PlanTypeSelection) onSkip else null
        )

        // ── Контент шагов ─────────────────────────────────────────────────────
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
                    PlanTypeStep(onSelect = vm::selectPlanType)

                QuestionnaireStep.SubTypeSelection ->
                    SubTypeStep(
                        planType = state.selectedPlanType!!,
                        onSelect = vm::selectSubType
                    )

                QuestionnaireStep.GoalMetadata ->
                    GoalMetadataStep(
                        subType = state.selectedSubType!!,
                        metadata = state.goalMetadata,
                        onUpdate = vm::updateMetadata,
                        onNext = vm::nextFromGoalMetadata
                    )

                QuestionnaireStep.CommonParams ->
                    CommonParamsStep(
                        params = state.commonParams,
                        subType = state.selectedSubType,
                        onSessionsChange = vm::setSessionsPerWeek,
                        onDurationChange = vm::setSessionDuration,
                        onEquipmentToggle = vm::toggleEquipment,
                        onPlanDurationChange = vm::setPlanDuration,
                        onWishChange = vm::setFreeTextWish,
                        isSubmitting = state.isSubmitting,
                        error = state.error,
                        onSubmit = vm::submit
                    )
            }
        }
    }
}

// ─── Header ───────────────────────────────────────────────────────────────────

@Composable
private fun QuestionnaireHeader(
    step: QuestionnaireStep,
    onBack: (() -> Unit)?,
    onSkip: (() -> Unit)?
) {
    val colors = LocalAppColors.current
    val stepIndex = step.ordinal + 1
    val totalSteps = QuestionnaireStep.entries.size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .statusBarsPadding(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = colors.onBackground)
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }

        Spacer(Modifier.weight(1f))
        Text("$stepIndex / $totalSteps", fontSize = 13.sp, color = colors.textSecondary)
        Spacer(Modifier.weight(1f))

        if (onSkip != null) {
            TextButton(onClick = onSkip) {
                Text("Пропустить", color = colors.textSecondary, fontSize = 13.sp)
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }

    // Прогресс-бар
    LinearProgressIndicator(
        progress = { stepIndex.toFloat() / totalSteps },
        modifier = Modifier.fillMaxWidth().height(2.dp),
        color = Lime,
        trackColor = LocalAppColors.current.surfaceVariant
    )
}

// ─── Шаг 1: Выбор PlanType ───────────────────────────────────────────────────

@Composable
private fun PlanTypeStep(onSelect: (PlanType) -> Unit) {
    val colors = LocalAppColors.current

    val icons = mapOf(
        PlanType.Performance     to "🏆",
        PlanType.Mix             to "🎯",
        PlanType.BodyComposition to "⚖️",
        PlanType.AestheticShaping to "✨",
        PlanType.HealthRehab     to "❤️"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text("Какова твоя цель?", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text("Выбери основное направление", fontSize = 14.sp, color = colors.textSecondary)
        Spacer(Modifier.height(28.dp))

        PlanType.entries.forEach { type ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .clickable { onSelect(type) }
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(icons[type] ?: "•", fontSize = 28.sp)
                Text(type.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.onBackground)
            }
        }
    }
}

// ─── Шаг 2: Выбор SubType ────────────────────────────────────────────────────

@Composable
private fun SubTypeStep(planType: PlanType, onSelect: (PlanSubType) -> Unit) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text("Уточни цель", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(planType.label, fontSize = 14.sp, color = Lime)
        Spacer(Modifier.height(28.dp))

        planType.subTypes().forEach { subType ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.card)
                    .clickable { onSelect(subType) }
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(subType.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = colors.onBackground)
            }
        }
    }
}

// ─── Шаг 3: GoalMetadata (динамические поля) ─────────────────────────────────

@Composable
private fun GoalMetadataStep(
    subType: PlanSubType,
    metadata: GoalMetadataState,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit,
    onNext: () -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text(subType.label, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text("Расскажи подробнее", fontSize = 14.sp, color = colors.textSecondary)
        Spacer(Modifier.height(28.dp))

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
        PureFitButton("Далее", onClick = onNext)
    }
}

// ─── Поля для каждого подтипа ────────────────────────────────────────────────

@Composable
private fun CompetitionsFields(
    m: GoalMetadataState.Competitions,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    val colors = LocalAppColors.current
    var customMode by remember { mutableStateOf(m.sport.isNotBlank() && m.sport !in predefinedSports) }
    var showDatePicker by remember { mutableStateOf(false) }

    // ── Вид спорта ──────────────────────────────────────────────────────────
    Text("Вид спорта", fontSize = 14.sp, color = colors.textSecondary)
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        predefinedSports.forEach { sport ->
            val selected = m.sport == sport && !customMode
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Lime else colors.card)
                    .clickable {
                        customMode = false
                        onUpdate { (it as GoalMetadataState.Competitions).copy(sport = sport) }
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    sport, fontSize = 13.sp,
                    color = if (selected) Color(0xFF1A1A1A) else colors.textSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
        // Другое
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (customMode) Lime else colors.card)
                .clickable { customMode = true; if (!customMode) onUpdate { (it as GoalMetadataState.Competitions).copy(sport = "") } }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                "Другое", fontSize = 13.sp,
                color = if (customMode) Color(0xFF1A1A1A) else colors.textSecondary,
                fontWeight = if (customMode) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }

    if (customMode) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = if (m.sport in predefinedSports) "" else m.sport,
            onValueChange = { v -> onUpdate { (it as GoalMetadataState.Competitions).copy(sport = v) } },
            label = { Text("Введи свой вид спорта") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )
    }

    Spacer(Modifier.height(20.dp))

    // ── Дата соревнований ────────────────────────────────────────────────────
    Text("Дата соревнований", fontSize = 14.sp, color = colors.textSecondary)
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { showDatePicker = true }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = if (m.competitionDate.isBlank()) "Выбрать дату" else m.competitionDate,
            fontSize = 15.sp,
            color = if (m.competitionDate.isBlank()) colors.textSecondary else colors.onBackground
        )
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showDatePicker = false
                    datePickerState.selectedDateMillis?.let { millis ->
                        val cal = Calendar.getInstance().apply { timeInMillis = millis }
                        val day = cal.get(java.util.Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
                        val month = (cal.get(java.util.Calendar.MONTH) + 1).toString().padStart(2, '0')
                        val year = cal.get(java.util.Calendar.YEAR)
                        onUpdate { (it as GoalMetadataState.Competitions).copy(competitionDate = "$day.$month.$year") }
                    }
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun StrengthGainFields(
    m: GoalMetadataState.StrengthGain,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField("Целевая часть тела (напр. грудь)", m.targetBodyPart) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetBodyPart = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевое упражнение (напр. жим лёжа)", m.targetExercise) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetExercise = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Текущий максимум (кг)", m.currentMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(currentMaxKg = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Цель (кг)", m.targetMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetMaxKg = v) } }
}

@Composable
private fun EnduranceFields(
    m: GoalMetadataState.Endurance,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QChips("Вид активности", enduranceActivities, m.activity) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(activity = v) } }
    Spacer(Modifier.height(16.dp))
    QField("Текущий результат (напр. 5км за 30мин)", m.currentResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(currentResult = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Цель", m.targetResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(targetResult = v) } }
}

@Composable
private fun CustomFields(
    m: GoalMetadataState.Custom,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QMultiSelect("Целевые мышцы (необязательно)", muscleOptions, m.focusMuscles) { item ->
        onUpdate { meta ->
            val current = (meta as GoalMetadataState.Custom).focusMuscles.toMutableList()
            if (item in current) current.remove(item) else current.add(item)
            meta.copy(focusMuscles = current)
        }
    }
    Spacer(Modifier.height(16.dp))
    QField("Упражнения которые хочешь включить", m.focusExercises) { v -> onUpdate { (it as GoalMetadataState.Custom).copy(focusExercises = v) } }
}

@Composable
private fun FatLossFields(
    m: GoalMetadataState.FatLoss,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField("Примерно калорий в день (необязательно)", m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой вес (кг)", m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(targetWeightKg = v) } }
}

@Composable
private fun HypertrophyFields(
    m: GoalMetadataState.Hypertrophy,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField("Примерно калорий в день (необязательно)", m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField("Целевой вес (кг, необязательно)", m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(targetWeightKg = v) } }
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
private fun BodyPartFocusFields(
    m: GoalMetadataState.BodyPartFocus,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QChips("Часть тела", bodyPartOptions, m.bodyPart) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(bodyPart = v) } }
    Spacer(Modifier.height(16.dp))
    QChips("Характер работы", listOf("Рельеф", "Масса"), m.characteristic) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(characteristic = v) } }
}

@Composable
private fun PostureFields(
    m: GoalMetadataState.PostureAndBack,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField("Опиши симптомы или проблемы (необязательно)", m.symptoms, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.PostureAndBack).copy(symptoms = v) } }
}

@Composable
private fun GFPFields(
    m: GoalMetadataState.GFP,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField("Что хочешь получить в итоге?", m.description, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.GFP).copy(description = v) } }
}

// ─── Шаг 4: Общие параметры ──────────────────────────────────────────────────

@Composable
private fun CommonParamsStep(
    params: CommonParamsState,
    subType: PlanSubType?,
    onSessionsChange: (Int) -> Unit,
    onDurationChange: (Int) -> Unit,
    onEquipmentToggle: (String) -> Unit,
    onPlanDurationChange: (Int) -> Unit,
    onWishChange: (String) -> Unit,
    isSubmitting: Boolean,
    error: String?,
    onSubmit: () -> Unit
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text("Параметры тренировок", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text("Последний шаг", fontSize = 14.sp, color = colors.textSecondary)
        Spacer(Modifier.height(28.dp))

        QNumberRow("Тренировок в неделю", params.sessionsPerWeek, 1..7, onSessionsChange)
        Spacer(Modifier.height(20.dp))

        QStepper("Длительность сессии", params.sessionDurationMinutes, listOf(30, 45, 60, 75, 90), "мин", onDurationChange)
        Spacer(Modifier.height(20.dp))

        if (subType != PlanSubType.Competitions) {
            QStepper("Продолжительность плана", params.planDurationWeeks, listOf(4, 6, 8, 10, 12), "нед", onPlanDurationChange)
            Spacer(Modifier.height(20.dp))
        }

        Text("Доступное оборудование", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            equipmentOptions.forEach { eq ->
                val sel = eq in params.availableEquipment
                val imgUrl = EquipmentImageMap.getImageUrl(eq)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) Lime else colors.card)
                        .border(1.dp, if (sel) Lime else colors.surfaceVariant, RoundedCornerShape(20.dp))
                        .clickable { onEquipmentToggle(eq) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (imgUrl != null) {
                        AsyncImage(
                            model = imgUrl,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        eq.replaceFirstChar { it.uppercase() },
                        fontSize = 12.sp,
                        color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = params.freeTextWish,
            onValueChange = onWishChange,
            label = { Text("Пожелания (необязательно)") },
            placeholder = { Text("Например: хочу больше жима, не хочу бег...") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            minLines = 3,
            maxLines = 5
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        Spacer(Modifier.height(32.dp))
        PureFitButton("Создать план", isLoading = isSubmitting, onClick = onSubmit)
        Spacer(Modifier.height(32.dp))
    }
}

// ─── Переиспользуемые UI компоненты опросника ────────────────────────────────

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
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = keyboardType)
    )
}

@Composable
private fun QNumberRow(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            QCircleButton("-") { if (value > range.first) onChange(value - 1) }
            Text("$value", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            QCircleButton("+") { if (value < range.last) onChange(value + 1) }
        }
    }
}

@Composable
private fun QStepper(label: String, value: Int, options: List<Int>, unit: String, onChange: (Int) -> Unit) {
    val colors = LocalAppColors.current
    Column {
        Text(label, fontSize = 14.sp, color = colors.textSecondary)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                val selected = opt == value
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Lime else colors.card)
                        .clickable { onChange(opt) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$opt $unit", fontSize = 13.sp,
                        color = if (selected) Color(0xFF1A1A1A) else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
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
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) Lime else colors.card)
                        .clickable { onSelect(opt) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(opt, fontSize = 13.sp,
                        color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary,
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
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) Lime else colors.card)
                        .border(1.dp, if (sel) Lime else colors.surfaceVariant, RoundedCornerShape(20.dp))
                        .clickable { onToggle(opt) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(opt, fontSize = 13.sp,
                        color = if (sel) Color(0xFF1A1A1A) else colors.textSecondary,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
private fun QCircleButton(label: String, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(50))
            .background(colors.card)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 18.sp, color = colors.onBackground, fontWeight = FontWeight.Bold)
    }
}
