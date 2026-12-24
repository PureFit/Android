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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.*
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import coil.compose.AsyncImage
import com.purefit.app.BuildConfig
import com.purefit.app.R
import com.purefit.app.ui.screens.catalog.EquipmentImageMap
import com.purefit.app.ui.screens.paywall.PaywallScreen
import java.util.Calendar

@Composable
fun PlanQuestionnaireScreen(
    onDone: () -> Unit,     // вызывается когда план отправлен → переходим на экран ожидания
    onSkip: () -> Unit,     // пропустить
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
                            onSelectAllEquipment = { vm.toggleSelectAllEquipment(equipmentOptions) },
                            onPlanDurationChange = vm::setPlanDuration,
                            onWishChange = vm::setFreeTextWish,
                            isSubmitting = state.isSubmitting,
                            error = state.error,
                            onSubmit = { if (isPro != false) vm.submit() else showPaywall = true }
                        )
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
                Text(stringResource(R.string.plan_skip), color = colors.textSecondary, fontSize = 13.sp)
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
        Text(stringResource(R.string.plan_goal_question), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.plan_goal_hint), fontSize = 14.sp, color = colors.textSecondary)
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

private val subTypeEmoji = mapOf(
    PlanSubType.Competitions        to "🏆",
    PlanSubType.StrengthGain        to "💪",
    PlanSubType.Endurance           to "🏃",
    PlanSubType.Custom              to "🎯",
    PlanSubType.FatLoss             to "🔥",
    PlanSubType.Hypertrophy         to "📈",
    PlanSubType.BodyPartFocus       to "✦",
    PlanSubType.FullBodyRelief      to "⚡",
    PlanSubType.PostureAndBack      to "🧘",
    PlanSubType.MobilityFlexibility to "🌀",
    PlanSubType.GFP                 to "🛡️"
)

@Composable
private fun subTypeDescription(subType: PlanSubType): String? = when (subType) {
    PlanSubType.Competitions        -> stringResource(R.string.plan_subtype_desc_competitions)
    PlanSubType.StrengthGain        -> stringResource(R.string.plan_subtype_desc_strength)
    PlanSubType.Endurance           -> stringResource(R.string.plan_subtype_desc_endurance)
    PlanSubType.Custom              -> stringResource(R.string.plan_subtype_desc_custom)
    PlanSubType.FatLoss             -> stringResource(R.string.plan_subtype_desc_fat_loss)
    PlanSubType.Hypertrophy         -> stringResource(R.string.plan_subtype_desc_hypertrophy)
    PlanSubType.BodyPartFocus       -> stringResource(R.string.plan_subtype_desc_body_focus)
    PlanSubType.FullBodyRelief      -> stringResource(R.string.plan_subtype_desc_full_body)
    PlanSubType.PostureAndBack      -> stringResource(R.string.plan_subtype_desc_posture)
    PlanSubType.MobilityFlexibility -> stringResource(R.string.plan_subtype_desc_mobility)
    PlanSubType.GFP                 -> stringResource(R.string.plan_subtype_desc_gfp)
    else                            -> null
}

@Composable
private fun SubTypeStep(planType: PlanType, onSelect: (PlanSubType) -> Unit) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Text(stringResource(R.string.plan_subtype_question), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(planType.label, fontSize = 14.sp, color = Lime, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(28.dp))

        planType.subTypes().forEach { subType ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(colors.card)
                    .clickable { onSelect(subType) }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Lime.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(subTypeEmoji[subType] ?: "•", fontSize = 20.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(subType.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                    subTypeDescription(subType)?.let {
                        Text(it, fontSize = 12.sp, color = colors.textSecondary, maxLines = 1)
                    }
                }
                Icon(
                    Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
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
        Text(stringResource(R.string.plan_metadata_title), fontSize = 14.sp, color = colors.textSecondary)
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
        PureFitButton(stringResource(R.string.plan_next), onClick = onNext)
    }
}

// ─── Поля для каждого подтипа ────────────────────────────────────────────────

private val sportEmoji = mapOf(
    "Бег" to "🏃", "Плавание" to "🏊", "Велоспорт" to "🚴", "Триатлон" to "🌊",
    "Лыжи" to "⛷️", "Футбол" to "⚽", "Баскетбол" to "🏀", "Волейбол" to "🏐",
    "Теннис" to "🎾", "Борьба" to "🤼", "Бокс" to "🥊", "ММА" to "🥋",
    "Дзюдо" to "🥋", "Пауэрлифтинг" to "🏋️", "Тяжёлая атлетика" to "🏋️", "Кроссфит" to "💥"
)

@Composable
private fun CompetitionsFields(
    m: GoalMetadataState.Competitions,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    val colors = LocalAppColors.current
    var customMode by remember { mutableStateOf(m.sport.isNotBlank() && m.sport !in predefinedSports) }
    var showDatePicker by remember { mutableStateOf(false) }

    // ── Вид спорта ──────────────────────────────────────────────────────────
    Text(stringResource(R.string.plan_sport_prompt), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
    Spacer(Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        predefinedSports.forEach { sport ->
            val selected = m.sport == sport && !customMode
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (selected) Lime else colors.card)
                    .border(
                        width = 1.dp,
                        color = if (selected) Lime else colors.surfaceVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable {
                        customMode = false
                        onUpdate { (it as GoalMetadataState.Competitions).copy(sport = sport) }
                    }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                sportEmoji[sport]?.let { Text(it, fontSize = 13.sp) }
                Text(
                    sport, fontSize = 13.sp,
                    color = if (selected) Color(0xFF1A1A1A) else colors.textSecondary,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
        // Другое
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (customMode) Lime else colors.card)
                .border(
                    width = 1.dp,
                    color = if (customMode) Lime else colors.surfaceVariant,
                    shape = RoundedCornerShape(20.dp)
                )
                .clickable {
                    if (!customMode) {
                        customMode = true
                        onUpdate { (it as GoalMetadataState.Competitions).copy(sport = "") }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("✏️", fontSize = 13.sp)
            Text(
                stringResource(R.string.plan_sport_other), fontSize = 13.sp,
                color = if (customMode) Color(0xFF1A1A1A) else colors.textSecondary,
                fontWeight = if (customMode) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }

    AnimatedVisibility(
        visible = customMode,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Column {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = if (m.sport in predefinedSports) "" else m.sport,
                onValueChange = { v -> onUpdate { (it as GoalMetadataState.Competitions).copy(sport = v) } },
                label = { Text(stringResource(R.string.plan_sport_custom_hint)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )
        }
    }

    Spacer(Modifier.height(24.dp))

    // ── Дата соревнований ────────────────────────────────────────────────────
    Text(stringResource(R.string.plan_competition_date), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
    Spacer(Modifier.height(10.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.surfaceVariant, RoundedCornerShape(14.dp))
            .clickable { showDatePicker = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = if (m.competitionDate.isBlank()) colors.textSecondary else Lime, modifier = Modifier.size(20.dp))
            Text(
                text = if (m.competitionDate.isBlank()) stringResource(R.string.plan_select_date) else m.competitionDate,
                fontSize = 15.sp,
                fontWeight = if (m.competitionDate.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                color = if (m.competitionDate.isBlank()) colors.textSecondary else colors.onBackground
            )
        }
        if (m.competitionDate.isNotBlank()) {
            val daysLeft = run {
                try {
                    val parts = m.competitionDate.split(".")
                    val cal = Calendar.getInstance().apply {
                        set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt())
                    }
                    val diff = (cal.timeInMillis - System.currentTimeMillis()) / 86_400_000L
                    if (diff >= 0) diff else null
                } catch (_: Exception) { null }
            }
            daysLeft?.let {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Lime.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("${it}${stringResource(R.string.plan_days_left)}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Lime)
                }
            }
        }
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
                }) { Text(stringResource(R.string.plan_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.plan_cancel)) }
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
    QField(stringResource(R.string.plan_target_body_part), m.targetBodyPart) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetBodyPart = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_target_exercise), m.targetExercise) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetExercise = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_current_max), m.currentMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(currentMaxKg = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_target_max), m.targetMaxKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.StrengthGain).copy(targetMaxKg = v) } }
}

@Composable
private fun EnduranceFields(
    m: GoalMetadataState.Endurance,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QChips(stringResource(R.string.plan_activity), enduranceActivities, m.activity) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(activity = v) } }
    Spacer(Modifier.height(16.dp))
    QField(stringResource(R.string.plan_current_result), m.currentResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(currentResult = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_target_result), m.targetResult) { v -> onUpdate { (it as GoalMetadataState.Endurance).copy(targetResult = v) } }
}

@Composable
private fun CustomFields(
    m: GoalMetadataState.Custom,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QMultiSelect(stringResource(R.string.plan_target_muscles), muscleOptions, m.focusMuscles) { item ->
        onUpdate { meta ->
            val current = (meta as GoalMetadataState.Custom).focusMuscles.toMutableList()
            if (item in current) current.remove(item) else current.add(item)
            meta.copy(focusMuscles = current)
        }
    }
    Spacer(Modifier.height(16.dp))
    QField(stringResource(R.string.plan_focus_exercises), m.focusExercises) { v -> onUpdate { (it as GoalMetadataState.Custom).copy(focusExercises = v) } }
}

@Composable
private fun FatLossFields(
    m: GoalMetadataState.FatLoss,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField(stringResource(R.string.plan_calories), m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_target_weight), m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.FatLoss).copy(targetWeightKg = v) } }
}

@Composable
private fun HypertrophyFields(
    m: GoalMetadataState.Hypertrophy,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField(stringResource(R.string.plan_calories), m.estimatedCalories, KeyboardType.Number) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(estimatedCalories = v) } }
    Spacer(Modifier.height(12.dp))
    QField(stringResource(R.string.plan_target_weight_optional), m.targetWeightKg, KeyboardType.Decimal) { v -> onUpdate { (it as GoalMetadataState.Hypertrophy).copy(targetWeightKg = v) } }
    Spacer(Modifier.height(16.dp))
    QMultiSelect(stringResource(R.string.plan_priority_muscles), muscleOptions, m.targetMuscles) { item ->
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
    QChips(stringResource(R.string.plan_body_part), bodyPartOptions, m.bodyPart) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(bodyPart = v) } }
    Spacer(Modifier.height(16.dp))
    QChips(stringResource(R.string.plan_work_type), listOf("Рельеф", "Масса"), m.characteristic) { v -> onUpdate { (it as GoalMetadataState.BodyPartFocus).copy(characteristic = v) } }
}

@Composable
private fun PostureFields(
    m: GoalMetadataState.PostureAndBack,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField(stringResource(R.string.plan_symptoms), m.symptoms, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.PostureAndBack).copy(symptoms = v) } }
}

@Composable
private fun GFPFields(
    m: GoalMetadataState.GFP,
    onUpdate: ((GoalMetadataState) -> GoalMetadataState) -> Unit
) {
    QField(stringResource(R.string.plan_description), m.description, singleLine = false) { v -> onUpdate { (it as GoalMetadataState.GFP).copy(description = v) } }
}

// ─── Шаг 4: Общие параметры ──────────────────────────────────────────────────

@Composable
private fun CommonParamsStep(
    params: CommonParamsState,
    subType: PlanSubType?,
    onSessionsChange: (Int) -> Unit,
    onDurationChange: (Int) -> Unit,
    onEquipmentToggle: (String) -> Unit,
    onSelectAllEquipment: () -> Unit,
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
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(stringResource(R.string.plan_params_title), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.plan_params_hint), fontSize = 14.sp, color = colors.textSecondary)
        }

        // ── Тренировки + длительности ────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            QNumberRow(stringResource(R.string.plan_sessions_per_week), params.sessionsPerWeek, 1..7, onSessionsChange)
            HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)
            QStepper(stringResource(R.string.plan_session_duration), params.sessionDurationMinutes, listOf(30, 45, 60, 75, 90), stringResource(R.string.plan_duration_unit), onDurationChange)
            if (subType != PlanSubType.Competitions) {
                HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)
                QStepper(stringResource(R.string.plan_plan_duration), params.planDurationWeeks, listOf(4, 6, 8, 10, 12), stringResource(R.string.plan_duration_weeks), onPlanDurationChange)
            }
        }

        // ── Оборудование ────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(stringResource(R.string.plan_equipment), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
                val allSelected = params.availableEquipment.containsAll(equipmentOptions)
                Text(
                    if (allSelected) stringResource(R.string.plan_equipment_clear_all) else stringResource(R.string.plan_equipment_select_all),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Lime,
                    modifier = Modifier.clickable { onSelectAllEquipment() }
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                equipmentOptions.forEach { eq ->
                    val sel = eq in params.availableEquipment
                    val imgUrl = EquipmentImageMap.getImageUrl(eq)
                    Column(
                        modifier = Modifier
                            .width(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (sel) Lime else colors.surfaceVariant.copy(alpha = 0.5f))
                            .border(1.dp, if (sel) Lime else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { onEquipmentToggle(eq) }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (imgUrl != null) {
                            AsyncImage(
                                model = imgUrl,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            Spacer(Modifier.height(30.dp))
                        }
                        Text(
                            eq.replaceFirstChar { it.uppercase() },
                            fontSize = 11.sp,
                            color = if (sel) Color(0xFF1A1A1A) else colors.onBackground,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }

        // ── Пожелания ────────────────────────────────────────────────────────
        OutlinedTextField(
            value = params.freeTextWish,
            onValueChange = onWishChange,
            label = { Text(stringResource(R.string.plan_wishes)) },
            placeholder = { Text(stringResource(R.string.plan_wishes_hint)) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            minLines = 3,
            maxLines = 5
        )

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
        }

        PureFitButton(stringResource(R.string.plan_create_button), isLoading = isSubmitting, onClick = onSubmit)
        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.navigationBarsPadding())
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
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.textSecondary)
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                val selected = opt == value
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) Lime else colors.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onChange(opt) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$opt $unit",
                        fontSize = 14.sp,
                        color = if (selected) Color(0xFF1A1A1A) else colors.onBackground,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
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
