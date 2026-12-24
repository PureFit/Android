package com.purefit.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.R
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.*
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

// ── State machine ─────────────────────────────────────────────────────────────

private sealed class AddToSetStep {
    object LoadingSets : AddToSetStep()
    data class PickSet(val planSets: List<SetPickerDto>, val mineSets: List<SetPickerDto>) : AddToSetStep()
    data class PickBlock(val set: SetPickerDto) : AddToSetStep()
    data class ConfigEntry(
        val setId: String,
        val setName: String,
        val targetBlockId: String?,   // null = create new block
        val newBlockName: String = ""
    ) : AddToSetStep()
    object Adding : AddToSetStep()
    data class Success(val setId: String) : AddToSetStep()
    data class Err(val msg: String) : AddToSetStep()
}

// ── Interval state holder ─────────────────────────────────────────────────────

private class IntervalEdit {
    var reps by mutableStateOf("")
    var duration by mutableStateOf("")
    var distance by mutableStateOf("")
    var weight by mutableStateOf("")
    var speed by mutableStateOf("")
}

// ── Public composable ─────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToSetSheet(
    exerciseId: String,
    exerciseName: String,
    exerciseGifUrl: String?,
    exerciseTypes: List<ExerciseTypeDto>,
    allowsWeight: Boolean,
    onDismiss: () -> Unit,
    onGoToSet: ((setId: String) -> Unit)? = null
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val repository = remember { TrainingSetRepository(TokenDataStore(context)) }
    val planRepository = remember { PlanRepository(TokenDataStore(context)) }
    val scope = rememberCoroutineScope()

    var step by remember { mutableStateOf<AddToSetStep>(AddToSetStep.LoadingSets) }
    var loadedPlanSets by remember { mutableStateOf<List<SetPickerDto>>(emptyList()) }
    var loadedMineSets by remember { mutableStateOf<List<SetPickerDto>>(emptyList()) }

    LaunchedEffect(Unit) {
        val plan = planRepository.getPlan()
        val planSetIds = plan?.weeks
            ?.flatMap { it.planTrainings }
            ?.mapNotNull { it.trainingSet?.id }
            ?.distinct() ?: emptyList()

        val planSets = if (planSetIds.isNotEmpty())
            repository.getPickerSets(ids = planSetIds) ?: emptyList()
        else emptyList()

        val planSetIdSet = planSets.map { it.id }.toSet()
        val mineSets = (repository.getPickerSets() ?: emptyList())
            .filter { it.id !in planSetIdSet }

        loadedPlanSets = planSets
        loadedMineSets = mineSets
        step = AddToSetStep.PickSet(planSets = planSets, mineSets = mineSets)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.surfaceVariant)
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp, max = 620.dp)
        ) {
            when (val s = step) {
                is AddToSetStep.LoadingSets -> CenteredLoader()

                is AddToSetStep.PickSet -> PickSetContent(
                    planSets = s.planSets,
                    mineSets = s.mineSets,
                    colors = colors,
                    onPick = { set -> step = AddToSetStep.PickBlock(set) }
                )

                is AddToSetStep.PickBlock -> PickBlockContent(
                    set = s.set,
                    colors = colors,
                    onNewBlock = { step = AddToSetStep.ConfigEntry(s.set.id, s.set.name, null) },
                    onPickBlock = { block -> step = AddToSetStep.ConfigEntry(s.set.id, s.set.name, block.id) },
                    onBack = { step = AddToSetStep.PickSet(planSets = loadedPlanSets, mineSets = loadedMineSets) }
                )

                is AddToSetStep.ConfigEntry -> {
                    ConfigEntryContent(
                        setId = s.setId,
                        setName = s.setName,
                        targetBlockId = s.targetBlockId,
                        newBlockName = s.newBlockName,
                        exerciseId = exerciseId,
                        exerciseName = exerciseName,
                        exerciseGifUrl = exerciseGifUrl,
                        exerciseTypes = exerciseTypes,
                        allowsWeight = allowsWeight,
                        colors = colors,
                        onBack = { step = AddToSetStep.PickSet(planSets = loadedPlanSets, mineSets = loadedMineSets) },
                        onConfirm = { newBlockName, typeId, reps, duration, distance, weight, speed, rest, intervals ->
                            step = AddToSetStep.Adding
                            scope.launch {
                                val blockId: String? = if (s.targetBlockId != null) {
                                    s.targetBlockId
                                } else {
                                    val ok = repository.addBlock(
                                        s.setId,
                                        AddBlockRequest(
                                            name = newBlockName.takeIf { it.isNotBlank() },
                                            setsCount = 3,
                                            restBetweenSetsSeconds = 90,
                                            restAfterBlockSeconds = 120
                                        )
                                    )
                                    if (!ok) { step = AddToSetStep.Err("Failed to create block"); return@launch }
                                    val updated = repository.getSetById(s.setId)
                                    updated?.setBlocks?.maxByOrNull { it.order }?.id
                                }

                                if (blockId == null) { step = AddToSetStep.Err("Block not found"); return@launch }

                                val ok = repository.addEntry(
                                    s.setId, blockId,
                                    AddExerciseEntryRequest(
                                        exerciseId = exerciseId,
                                        exerciseTypeId = typeId,
                                        reps = reps,
                                        durationSeconds = duration,
                                        distanceMeters = distance,
                                        weightKg = weight,
                                        speedKmh = speed,
                                        restAfterCurrentEntrySeconds = rest,
                                        intervals = intervals
                                    )
                                )
                                step = if (ok) AddToSetStep.Success(s.setId) else AddToSetStep.Err("Failed to add exercise")
                            }
                        }
                    )
                }

                is AddToSetStep.Adding -> CenteredLoader(stringResource(R.string.sheet_adding_exercise))

                is AddToSetStep.Success -> SuccessContent(
                    onDismiss = onDismiss,
                    onGoToSet = if (onGoToSet != null) { { onGoToSet(s.setId) } } else null
                )

                is AddToSetStep.Err -> ErrContent(msg = s.msg, onDismiss = onDismiss)
            }
        }
    }
}

// ── Step: Pick set ────────────────────────────────────────────────────────────

@Composable
private fun PickSetContent(
    planSets: List<SetPickerDto>,
    mineSets: List<SetPickerDto>,
    colors: AppColors,
    onPick: (SetPickerDto) -> Unit
) {
    // Default to Plan tab if there are plan sets, otherwise Mine
    var selectedTab by remember { mutableIntStateOf(if (planSets.isNotEmpty()) 0 else 1) }
    val isPlaneTab = selectedTab == 0

    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Text(stringResource(R.string.sheet_add_to_workout), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Spacer(Modifier.height(12.dp))

        // Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceVariant)
                .padding(3.dp)
        ) {
            val tabLabels = listOf(stringResource(R.string.sheet_tab_plan), stringResource(R.string.sheet_tab_mine))
        tabLabels.forEachIndexed { index, label ->
                val selected = selectedTab == index
                val bg by animateColorAsState(
                    targetValue = if (selected) if (index == 0) Lime else colors.card else Color.Transparent,
                    animationSpec = tween(180), label = "tab$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { selectedTab = index }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected && index == 0) Color(0xFF1A1A1A) else if (selected) colors.onBackground else colors.textSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        val currentList = if (isPlaneTab) planSets else mineSets
        val accentColor = if (isPlaneTab) Lime else colors.textSecondary

        if (currentList.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (isPlaneTab) stringResource(R.string.sheet_no_active_plan) else stringResource(R.string.sheet_no_workouts),
                    fontSize = 13.sp, color = colors.textHint
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(currentList, key = { "${if (isPlaneTab) "plan" else "mine"}_${it.id}" }) { set ->
                    SetPickRow(set = set, accentColor = accentColor, colors = colors, onPick = onPick)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, colors: AppColors) {
    Text(
        title,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = colors.textHint,
        modifier = Modifier.padding(bottom = 4.dp, top = 2.dp)
    )
}

@Composable
private fun SetPickRow(
    set: SetPickerDto,
    accentColor: Color,
    colors: AppColors,
    onPick: (SetPickerDto) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { onPick(set) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(accentColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp)) }
        Column(modifier = Modifier.weight(1f)) {
            Text(set.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            Text(pluralStringResource(R.plurals.plural_blocks, set.setBlocks.size, set.setBlocks.size), fontSize = 12.sp, color = colors.textSecondary)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
    }
}

// ── Step: Pick block ──────────────────────────────────────────────────────────

@Composable
private fun PickBlockContent(
    set: SetPickerDto,
    colors: AppColors,
    onNewBlock: () -> Unit,
    onPickBlock: (BlockPickerDto) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.sheet_button_back), tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(stringResource(R.string.sheet_choose_block), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                Text(set.name, fontSize = 13.sp, color = colors.textSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))

        val sortedBlocks = set.setBlocks.sortedBy { it.order }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Lime.copy(alpha = 0.12f))
                        .clickable(onClick = onNewBlock)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Lime.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Add, contentDescription = null, tint = Lime, modifier = Modifier.size(18.dp)) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.sheet_new_block), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Lime)
                        Text(stringResource(R.string.sheet_new_block_hint), fontSize = 12.sp, color = colors.textSecondary)
                    }
                }
            }
            items(sortedBlocks, key = { it.id }) { block ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .clickable { onPickBlock(block) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Lime.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) { Text("${block.order}", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Lime) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            block.name.takeIf { it.isNotBlank() } ?: stringResource(R.string.sheet_block_n, block.order),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground
                        )
                        Text(
                            pluralStringResource(R.plurals.plural_exercises, block.exercisesCount, block.exercisesCount),
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ── Step: Configure entry ─────────────────────────────────────────────────────

@Composable
private fun ConfigEntryContent(
    setId: String,
    setName: String,
    targetBlockId: String?,
    newBlockName: String,
    exerciseId: String,
    exerciseName: String,
    exerciseGifUrl: String?,
    exerciseTypes: List<ExerciseTypeDto>,
    allowsWeight: Boolean,
    colors: AppColors,
    onBack: () -> Unit,
    onConfirm: (
        newBlockName: String,
        typeId: String,
        reps: Int?,
        duration: Int?,
        distance: Float?,
        weight: Float?,
        speed: Float?,
        rest: Int,
        intervals: List<IntervalRequest>
    ) -> Unit
) {
    var blockName by remember { mutableStateOf(newBlockName) }
    var selectedTypeIndex by remember { mutableIntStateOf(0) }
    var reps by remember { mutableStateOf("12") }
    var duration by remember { mutableStateOf("30") }
    var distance by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    var speed by remember { mutableStateOf("") }
    var rest by remember { mutableStateOf("60") }
    var intervalMode by remember { mutableStateOf(false) }
    val intervals = remember { mutableStateListOf<IntervalEdit>() }

    val selectedType = exerciseTypes.getOrNull(selectedTypeIndex)
    val category = selectedType?.measureCategory ?: ""

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        // ── Header ──────────────────────────────────────────────────────────
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.sheet_button_back), tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(colors.card)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current).data(exerciseGifUrl).crossfade(true).build(),
                        contentDescription = exerciseName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    exerciseName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── New block name (only when creating new block) ─────────────────
        if (targetBlockId == null) {
            OutlinedTextField(
                value = blockName,
                onValueChange = { blockName = it },
                label = { Text(stringResource(R.string.sheet_block_name_optional), color = colors.textHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = sheetColors(colors)
            )
            Spacer(Modifier.height(12.dp))
        }

        // ── Type selector ─────────────────────────────────────────────────
        if (exerciseTypes.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
                    .padding(3.dp)
            ) {
                exerciseTypes.forEachIndexed { index, type ->
                    val selected = selectedTypeIndex == index
                    val bg by animateColorAsState(
                        targetValue = if (selected) colors.card else Color.Transparent,
                        animationSpec = tween(180), label = "type$index"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .clickable { selectedTypeIndex = index }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            type.name,
                            color = if (selected) colors.onBackground else colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // ── Measurement fields ─────────────────────────────────────────────
        if (!intervalMode) when (category) {
            "RepsBased" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = reps,
                        onValueChange = { reps = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.sheet_field_reps), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetColors(colors)
                    )
                    if (allowsWeight) {
                        OutlinedTextField(
                            value = weight,
                            onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text(stringResource(R.string.sheet_field_weight_opt), color = colors.textHint) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = sheetColors(colors)
                        )
                    }
                }
            }
            "DurationOnly" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.sheet_field_duration), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetColors(colors)
                    )
                    if (allowsWeight) {
                        OutlinedTextField(
                            value = weight,
                            onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text(stringResource(R.string.sheet_field_weight_opt), color = colors.textHint) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = sheetColors(colors)
                        )
                    }
                }
            }
            "DistanceBased" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = distance,
                        onValueChange = { distance = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.sheet_field_distance), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetColors(colors)
                    )
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.sheet_field_duration), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        colors = sheetColors(colors)
                    )
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = speed,
                    onValueChange = { speed = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.sheet_field_speed), color = colors.textHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = sheetColors(colors)
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = rest,
            onValueChange = { rest = it.filter { c -> c.isDigit() } },
            label = { Text(stringResource(R.string.sheet_field_rest), color = colors.textHint) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = sheetColors(colors)
        )

        // ── Interval toggle ────────────────────────────────────────────────
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.card)
                .clickable {
                    intervalMode = !intervalMode
                    if (!intervalMode) intervals.clear()
                }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.sheet_interval_mode), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = colors.onBackground)
                Text(
                    if (intervalMode) stringResource(R.string.sheet_interval_mode_on) else stringResource(R.string.sheet_interval_mode_off),
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
            Switch(
                checked = intervalMode,
                onCheckedChange = {
                    intervalMode = it
                    if (!it) intervals.clear()
                },
                colors = SwitchDefaults.colors(checkedThumbColor = colors.background, checkedTrackColor = Lime)
            )
        }

        // ── Interval list ──────────────────────────────────────────────────
        AnimatedVisibility(visible = intervalMode) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(Modifier.height(8.dp))
                intervals.forEachIndexed { idx, iv ->
                    IntervalRow(
                        index = idx,
                        iv = iv,
                        category = category,
                        allowsWeight = allowsWeight,
                        colors = colors,
                        onRemove = { intervals.removeAt(idx) }
                    )
                }
                // Add interval button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Lime.copy(alpha = 0.1f))
                        .clickable { intervals.add(IntervalEdit()) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Lime, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.sheet_add_interval), fontSize = 13.sp, color = Lime, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ── Buttons ────────────────────────────────────────────────────────
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant)
            ) { Text(stringResource(R.string.sheet_button_back)) }

            Button(
                onClick = {
                    if (selectedType == null) return@Button
                    val ivList = intervals.map { iv ->
                        IntervalRequest(
                            reps = if (category == "RepsBased") iv.reps.toIntOrNull() else null,
                            durationSeconds = if (category != "RepsBased") iv.duration.toIntOrNull() else null,
                            distanceMeters = if (category == "DistanceBased") iv.distance.toFloatOrNull() else null,
                            weightKg = iv.weight.toFloatOrNull(),
                            speedKmh = if (category == "DistanceBased") iv.speed.toFloatOrNull() else null
                        )
                    }
                    onConfirm(
                        blockName,
                        selectedType.id,
                        if (category == "RepsBased") reps.toIntOrNull() ?: 12 else null,
                        if (category != "RepsBased") duration.toIntOrNull() else null,
                        if (category == "DistanceBased") distance.toFloatOrNull() else null,
                        weight.toFloatOrNull(),
                        if (category == "DistanceBased") speed.toFloatOrNull() else null,
                        rest.toIntOrNull() ?: 60,
                        ivList
                    )
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = colors.background),
                enabled = selectedType != null
            ) { Text(stringResource(R.string.sheet_button_add), fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ── Interval row ──────────────────────────────────────────────────────────────

@Composable
private fun IntervalRow(
    index: Int,
    iv: IntervalEdit,
    category: String,
    allowsWeight: Boolean,
    colors: AppColors,
    onRemove: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.sheet_interval_n, index + 1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, contentDescription = "Remove", tint = colors.textHint, modifier = Modifier.size(14.dp))
            }
        }
        when (category) {
            "RepsBased" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = iv.reps,
                    onValueChange = { iv.reps = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.sheet_field_reps), color = colors.textHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = sheetColors(colors)
                )
                if (allowsWeight) {
                    OutlinedTextField(
                        value = iv.weight,
                        onValueChange = { iv.weight = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.sheet_field_kg_opt), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = sheetColors(colors)
                    )
                }
            }
            "DurationOnly" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = iv.duration,
                    onValueChange = { iv.duration = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.sheet_field_duration), color = colors.textHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = sheetColors(colors)
                )
                if (allowsWeight) {
                    OutlinedTextField(
                        value = iv.weight,
                        onValueChange = { iv.weight = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.sheet_field_kg_opt), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = sheetColors(colors)
                    )
                }
            }
            "DistanceBased" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = iv.distance,
                        onValueChange = { iv.distance = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text(stringResource(R.string.sheet_field_dist_m), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = sheetColors(colors)
                    )
                    OutlinedTextField(
                        value = iv.duration,
                        onValueChange = { iv.duration = it.filter { c -> c.isDigit() } },
                        label = { Text(stringResource(R.string.sheet_field_dur_sec), color = colors.textHint) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = sheetColors(colors)
                    )
                }
                OutlinedTextField(
                    value = iv.speed,
                    onValueChange = { iv.speed = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text(stringResource(R.string.sheet_field_speed_opt), color = colors.textHint) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = sheetColors(colors)
                )
            }
        }
    }
}

// ── Utility composables ────────────────────────────────────────────────────────

@Composable
private fun CenteredLoader(text: String? = null) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier.fillMaxWidth().height(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = Lime)
            if (text != null) Text(text, fontSize = 13.sp, color = colors.textSecondary)
        }
    }
}

@Composable
private fun SuccessContent(onDismiss: () -> Unit, onGoToSet: (() -> Unit)?) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(vertical = 24.dp).padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(Lime.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Check, contentDescription = null, tint = Lime, modifier = Modifier.size(28.dp)) }
        Text(stringResource(R.string.sheet_exercise_added), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Text(stringResource(R.string.sheet_exercise_added_hint), fontSize = 13.sp, color = colors.textSecondary)
        Spacer(Modifier.height(4.dp))
        if (onGoToSet != null) {
            Button(
                onClick = { onDismiss(); onGoToSet() },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = colors.background),
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.sheet_go_to_workout), fontWeight = FontWeight.SemiBold) }
        }
        OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textSecondary),
            border = androidx.compose.foundation.BorderStroke(1.dp, colors.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.sheet_button_done)) }
    }
}

@Composable
private fun ErrContent(msg: String, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(msg, fontSize = 14.sp, color = colors.textSecondary)
        Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = colors.background)
        ) { Text(stringResource(R.string.sheet_button_close)) }
    }
}

@Composable
private fun sheetColors(colors: AppColors): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Lime.copy(alpha = 0.5f),
    unfocusedBorderColor = colors.surfaceVariant,
    focusedContainerColor = colors.surfaceVariant,
    unfocusedContainerColor = colors.surfaceVariant,
    focusedTextColor = colors.onBackground,
    unfocusedTextColor = colors.onBackground,
    cursorColor = Lime,
    focusedLabelColor = Lime,
    unfocusedLabelColor = colors.textHint
)
