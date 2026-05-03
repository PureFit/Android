package com.purefit.app.ui.screens.profile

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.components.PureFitTextField
import com.purefit.app.ui.components.WeightRulerPicker
import com.purefit.app.ui.components.WheelNumberPicker
import com.purefit.app.ui.theme.*

private const val TOTAL_STEPS = 5

@Composable
fun ProfileSetupScreen(
    onProfileCompleted: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val uiState by viewModel.setupState.collectAsState()

    var step by remember { mutableStateOf(1) }

    var sex by remember { mutableStateOf("") }
    var age by remember { mutableStateOf(20) }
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
            .background(Black)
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
                2 -> StepAge(selected = age, onSelect = { age = it })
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
                OutlineSmallButton(text = "Back", onClick = { step-- }, modifier = Modifier.weight(1f))
            }

            val isNextEnabled = when (step) {
                1 -> sex.isNotEmpty()
                2 -> true
                3 -> true
                4 -> true
                5 -> level.isNotEmpty()
                else -> false
            }

            PureFitButton(
                text = if (step == TOTAL_STEPS) "Get Started" else "Next",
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
                            age = age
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
                    .background(if (i < current) Lime else SurfaceVariant)
            )
        }
    }
}

// ── Step 1: Sex ───────────────────────────────────────────────────────────────

@Composable
private fun StepSex(selected: String, onSelect: (String) -> Unit) {
    StepWrapper(title = "What's your sex?", subtitle = "Used to personalise your training plan") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SexCard("Man", selected == "Man", Modifier.weight(1f)) { onSelect("Man") }
            SexCard("Woman", selected == "Woman", Modifier.weight(1f)) { onSelect("Woman") }
        }
    }
}

@Composable
private fun SexCard(label: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(120.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) Lime else Card)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = if (isSelected) Black else White
        )
    }
}

// ── Step 2: Age ───────────────────────────────────────────────────────────────

@Composable
private fun StepAge(selected: Int, onSelect: (Int) -> Unit) {
    StepWrapper(title = "How old are you?", subtitle = "Scroll to your age") {
        WheelNumberPicker(
            range = 10..100,
            selected = selected,
            onSelectedChange = onSelect,
            suffix = "years"
        )
    }
}

// ── Step 3: Weight ────────────────────────────────────────────────────────────

@Composable
private fun StepWeight(value: Float, onValueChange: (Float) -> Unit) {
    StepWrapper(title = "What's your weight?", subtitle = "Scroll the ruler or tap the number") {
        WeightRulerPicker(value = value, onValueChange = onValueChange)
    }
}

// ── Step 4: Height ────────────────────────────────────────────────────────────

@Composable
private fun StepHeight(selected: Int, onSelect: (Int) -> Unit) {
    StepWrapper(title = "What's your height?", subtitle = "Scroll to your height") {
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
    StepWrapper(title = "Your fitness level?", subtitle = "We'll pick the right difficulty for you") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LEVELS.forEach { (key, desc) ->
                val isSelected = selected == key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) Lime else Card)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isSelected) Black else White
                        )
                        Text(
                            text = desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSelected) Black.copy(alpha = 0.6f) else TextSecondary
                        )
                    }
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Black),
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
    Column(modifier = Modifier.fillMaxSize()) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium, color = White)
        Spacer(Modifier.height(8.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Spacer(Modifier.height(40.dp))
        content()
    }
}

@Composable
private fun OutlineSmallButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, TextHint, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = White)
    }
}
