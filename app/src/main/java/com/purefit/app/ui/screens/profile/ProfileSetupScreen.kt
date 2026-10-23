package com.purefit.app.ui.screens.profile

import android.app.DatePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.R
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.components.PureFitTextField
import com.purefit.app.ui.components.WeightRulerPicker
import com.purefit.app.ui.components.WheelNumberPicker
import com.purefit.app.ui.theme.Error
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import java.util.Calendar

private const val TOTAL_STEPS = 5

@Composable
fun ProfileSetupScreen(
    onProfileCompleted: () -> Unit
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val uiState by viewModel.setupState.collectAsState()

    var step by remember { mutableStateOf(1) }

    var sex by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf(70f) }
    var height by remember { mutableStateOf(170) }
    var level by remember { mutableStateOf("") }

    var serverError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState) {
        when (uiState) {
            is ProfileUiState.Success -> onProfileCompleted()
            is ProfileUiState.Error -> {
                serverError = (uiState as ProfileUiState.Error).message
                viewModel.resetState()
            }
            else -> {}
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 40.dp)
    ) {
        StepProgressBar(current = step, total = TOTAL_STEPS)

        Spacer(Modifier.height(40.dp))

        AnimatedContent(
            targetState = step,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(300)) { -it } + fadeOut(tween(300)))
                } else {
                    (slideInHorizontally(tween(300)) { -it } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(300)) { it } + fadeOut(tween(300)))
                }
            },
            modifier = Modifier.weight(1f),
            label = "step_content"
        ) { currentStep ->
            when (currentStep) {
                1 -> StepSex(selected = sex, onSelect = { sex = it })
                2 -> StepDateOfBirth(selected = dateOfBirth, onSelect = { dateOfBirth = it })
                3 -> StepWeight(value = weight, onValueChange = { weight = it })
                4 -> StepHeight(selected = height, onSelect = { height = it })
                5 -> StepLevel(selected = level, onSelect = { level = it }, error = serverError)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 1) {
                OutlineSmallButton(text = stringResource(R.string.setup_back), onClick = { step-- }, modifier = Modifier.weight(1f))
            }

            val isNextEnabled = when (step) {
                1 -> sex.isNotEmpty()
                2 -> dateOfBirth.isNotEmpty()
                3 -> true
                4 -> true
                5 -> level.isNotEmpty()
                else -> false
            }

            PureFitButton(
                text = if (step == TOTAL_STEPS) stringResource(R.string.setup_get_started) else stringResource(R.string.setup_next),
                isLoading = uiState is ProfileUiState.Loading,
                enabled = isNextEnabled && uiState !is ProfileUiState.Loading,
                modifier = Modifier.weight(if (step > 1) 2f else 1f),
                onClick = {
                    if (step < TOTAL_STEPS) {
                        step++
                    } else {
                        viewModel.completeProfile(
                            sex = sex,
                            fitnessLevel = level,
                            weightKg = weight.toDouble(),
                            heightCm = height,
                            dateOfBirth = dateOfBirth
                        )
                    }
                }
            )
        }
    }
}

// ── Progress bar ──────────────────────────────────────────────────────────────

@Composable
private fun StepProgressBar(current: Int, total: Int) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(total) { i ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i < current) Lime else colors.surfaceVariant)
            )
        }
    }
}

// ── Step 1: Sex ───────────────────────────────────────────────────────────────

@Composable
private fun StepSex(selected: String, onSelect: (String) -> Unit) {
    StepWrapper(title = stringResource(R.string.setup_step_sex), subtitle = stringResource(R.string.setup_step_sex_hint)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SexCard(stringResource(R.string.setup_sex_man), selected == "Man", Modifier.weight(1f)) { onSelect("Man") }
            SexCard(stringResource(R.string.setup_sex_woman), selected == "Woman", Modifier.weight(1f)) { onSelect("Woman") }
        }
    }
}

@Composable
private fun SexCard(label: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .height(120.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) Lime else colors.card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = if (isSelected) colors.background else colors.onBackground
        )
    }
}

// ── Step 2: Date of Birth ─────────────────────────────────────────────────────

@Composable
private fun StepDateOfBirth(selected: String, onSelect: (String) -> Unit) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val calendar = Calendar.getInstance().apply { add(Calendar.YEAR, -20) }

    val dialog = DatePickerDialog(
        context,
        { _, year, month, day ->
            onSelect("%04d-%02d-%02d".format(year, month + 1, day))
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    ).apply {
        datePicker.maxDate = Calendar.getInstance().apply { add(Calendar.YEAR, -10) }.timeInMillis
        datePicker.minDate = Calendar.getInstance().apply { add(Calendar.YEAR, -100) }.timeInMillis
    }

    StepWrapper(title = stringResource(R.string.setup_step_dob), subtitle = stringResource(R.string.setup_step_dob_hint)) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (selected.isNotEmpty()) {
                Text(
                    text = selected,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground
                )
            }
            PureFitButton(
                text = if (selected.isEmpty()) stringResource(R.string.setup_select_date) else stringResource(R.string.setup_change_date),
                onClick = { dialog.show() }
            )
        }
    }
}

// ── Step 3: Weight ────────────────────────────────────────────────────────────

@Composable
private fun StepWeight(value: Float, onValueChange: (Float) -> Unit) {
    StepWrapper(title = stringResource(R.string.setup_step_weight), subtitle = stringResource(R.string.setup_step_weight_hint)) {
        WeightRulerPicker(value = value, onValueChange = onValueChange)
    }
}

// ── Step 4: Height ────────────────────────────────────────────────────────────

@Composable
private fun StepHeight(selected: Int, onSelect: (Int) -> Unit) {
    StepWrapper(title = stringResource(R.string.setup_step_height), subtitle = stringResource(R.string.setup_step_height_hint)) {
        WheelNumberPicker(
            range = 100..250,
            selected = selected,
            onSelectedChange = onSelect,
            suffix = "cm"
        )
    }
}

// ── Step 5: Level ─────────────────────────────────────────────────────────────

private val LEVELS = listOf(
    "Beginner" to "Just starting out",
    "Returning" to "Coming back after a break",
    "Intermediate" to "Training consistently",
    "Advanced" to "Years of experience",
    "Elite" to "Competitive athlete"
)

@Composable
private fun StepLevel(selected: String, onSelect: (String) -> Unit, error: String?) {
    val colors = LocalAppColors.current
    val levelLabels = mapOf(
        "Beginner"     to (stringResource(R.string.setup_level_beginner)     to stringResource(R.string.setup_level_beginner_desc)),
        "Returning"    to (stringResource(R.string.setup_level_returning)    to stringResource(R.string.setup_level_returning_desc)),
        "Intermediate" to (stringResource(R.string.setup_level_intermediate) to stringResource(R.string.setup_level_intermediate_desc)),
        "Advanced"     to (stringResource(R.string.setup_level_advanced)     to stringResource(R.string.setup_level_advanced_desc)),
        "Elite"        to (stringResource(R.string.setup_level_elite)        to stringResource(R.string.setup_level_elite_desc))
    )
    StepWrapper(title = stringResource(R.string.setup_step_level), subtitle = stringResource(R.string.setup_step_level_hint)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LEVELS.forEach { (key, _) ->
                val isSelected = selected == key
                val (label, desc) = levelLabels[key] ?: (key to "")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) Lime else colors.card)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) colors.background else colors.onBackground
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) colors.background.copy(alpha = 0.6f) else colors.textSecondary
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.background),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✓", fontSize = 12.sp, color = Lime)
                        }
                    }
                }
            }

            if (error != null) {
                Text(
                    text = error,
                    color = Error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

// ── Shared helpers ─────────────────────────────────────────────────────────────

@Composable
private fun StepWrapper(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalAppColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Spacer(Modifier.height(40.dp))
        content()
    }
}

@Composable
private fun OutlineSmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, colors.textHint, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
    }
}
