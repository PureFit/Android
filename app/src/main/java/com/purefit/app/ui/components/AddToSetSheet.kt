package com.purefit.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.purefit.app.R
import com.purefit.app.data.api.models.*
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.theme.*
import android.provider.Settings
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// ── State machine ─────────────────────────────────────────────────────────────

private sealed class Step {
    object Loading : Step()
    object PickSet : Step()
    data class PickPlace(val set: SetPickerDto, val planDate: LocalDate?, val fullSet: TrainingSetDto? = null) : Step()
    data class SetValues(val set: SetPickerDto, val fullSet: TrainingSetDto, val target: PlaceTarget, val planDate: LocalDate?) : Step()
    data class Done(val set: SetPickerDto, val fullSet: TrainingSetDto, val newEntryId: String, val newBlockId: String?, val planDate: LocalDate?) : Step()
    object Saving : Step()
    data class Err(val msg: String, val onRetry: (() -> Unit)? = null) : Step()
}

private sealed class PlaceTarget {
    // Add to existing block; insertAfterEntryId=null means append to end
    data class InBlock(val blockId: String, val blockName: String?, val blockSetsCount: Int, val insertAfterEntryId: String?) : PlaceTarget()
    // Create new block; afterBlockId=null means at very end
    data class NewBlock(val afterBlockId: String?) : PlaceTarget()
}

private enum class PickSetFilter { ALL, PLAN, MINE }
private enum class ValuesMode { REPS, TIME }
private enum class CardioMode { TIME_DISTANCE, TIME_SPEED, DISTANCE_SPEED }

private fun formatPace(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "$m:${s.toString().padStart(2, '0')} на 500 м"
}

// ── Public entry point ────────────────────────────────────────────────────────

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

    var step by remember { mutableStateOf<Step>(Step.Loading) }
    var planSets by remember { mutableStateOf(emptyList<SetPickerDto>()) }
    var planDateBySetId by remember { mutableStateOf(emptyMap<String, LocalDate>()) }
    var mineSets by remember { mutableStateOf(emptyList<SetPickerDto>()) }
    var pickSetFilter by remember { mutableStateOf(PickSetFilter.ALL) }

    LaunchedEffect(Unit) {
        val plan = planRepository.getPlan()
        val planTrainings = plan?.weeks?.flatMap { it.planTrainings } ?: emptyList()
        val planSetIds = planTrainings.mapNotNull { it.trainingSet?.id }.distinct()

        val loaded = if (planSetIds.isNotEmpty())
            repository.getPickerSets(ids = planSetIds) ?: emptyList()
        else emptyList()

        val today = LocalDate.now()
        val dateMap = mutableMapOf<String, LocalDate>()
        planTrainings.forEach { training ->
            val sid = training.trainingSet?.id ?: return@forEach
            try {
                val date = LocalDateTime.parse(
                    training.startPlannedDate.trimEnd('Z'),
                    DateTimeFormatter.ISO_LOCAL_DATE_TIME
                ).atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
                if (date >= today) {
                    val ex = dateMap[sid]
                    if (ex == null || date < ex) dateMap[sid] = date
                }
            } catch (_: Exception) {}
        }

        planSets = loaded.filter { dateMap.containsKey(it.id) }.sortedBy { dateMap[it.id] }
        planDateBySetId = dateMap
        val planIdSet = loaded.map { it.id }.toSet()
        mineSets = (repository.getPickerSets() ?: emptyList()).filter { it.id !in planIdSet }
        step = Step.PickSet
    }

    fun goBack() {
        when (val s = step) {
            is Step.PickPlace  -> step = Step.PickSet
            is Step.SetValues  -> step = Step.PickPlace(s.set, s.planDate, s.fullSet)
            is Step.Done       -> step = Step.PickSet
            is Step.Err        -> step = Step.PickSet
            else               -> onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { goBack() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
        ) {
            // Base layer: always show the main step content (minus SetValues which overlays PickPlace)
            val baseStep = when (val s = step) {
                is Step.SetValues -> Step.PickPlace(s.set, s.planDate, s.fullSet)
                else -> step
            }
            Crossfade(targetState = baseStep, label = "add_step") { s ->
                when (s) {
                    Step.Loading, Step.Saving -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = Lime) }

                    Step.PickSet -> PickSetScreen(
                        exerciseName = exerciseName,
                        planSets = planSets,
                        planDateBySetId = planDateBySetId,
                        mineSets = mineSets,
                        filter = pickSetFilter,
                        exerciseId = exerciseId,
                        colors = colors,
                        onFilterChange = { pickSetFilter = it },
                        onSelect = { set ->
                            val planDate = planDateBySetId[set.id]
                            step = Step.PickPlace(set, planDate)
                            scope.launch {
                                val full = repository.getSetById(set.id)
                                if (full != null) {
                                    val cur = step
                                    if (cur is Step.PickPlace && cur.set.id == set.id)
                                        step = cur.copy(fullSet = full)
                                }
                            }
                        },
                        onCreateNew = {
                            step = Step.Saving
                            scope.launch {
                                val created = repository.createSet(
                                    CreateSetRequest(
                                        name = exerciseName, description = "",
                                        imageUrl = null, setAccessType = "Private",
                                        trainingType = null, bodyPartFocus = null
                                    )
                                )
                                if (!created) { step = Step.Err("Не удалось создать тренировку"); return@launch }
                                val sets = repository.getPickerSets() ?: emptyList()
                                val newSet = sets.firstOrNull { it.id !in (planSets + mineSets).map { s -> s.id } }
                                    ?: sets.maxByOrNull { it.id }
                                if (newSet == null) { step = Step.Err("Тренировка не найдена"); return@launch }
                                mineSets = (mineSets + newSet).distinctBy { it.id }
                                step = Step.PickPlace(newSet, null)
                            }
                        },
                        onDismiss = onDismiss
                    )

                    is Step.PickPlace -> PickPlaceScreen(
                        exerciseName = exerciseName,
                        exerciseGifUrl = exerciseGifUrl,
                        set = s.set,
                        planDate = s.planDate,
                        fullSet = s.fullSet,
                        colors = colors,
                        onBack = { goBack() },
                        onPlaceSelected = { target ->
                            val full = s.fullSet
                            if (full != null) step = Step.SetValues(s.set, full, target, s.planDate)
                        }
                    )

                    is Step.Done -> DoneScreen(
                        set = s.set,
                        fullSet = s.fullSet,
                        newEntryId = s.newEntryId,
                        planDate = s.planDate,
                        colors = colors,
                        onBack = { goBack() },
                        onRevert = {
                            scope.launch {
                                if (s.newBlockId != null) {
                                    // Block was created for this exercise — delete the whole block (entries cascade)
                                    repository.deleteBlock(s.set.id, s.newBlockId)
                                } else {
                                    // Added to existing block — find block id, then delete entry
                                    val containingBlock = s.fullSet.setBlocks.firstOrNull { blk ->
                                        blk.exerciseEntries.any { it.id == s.newEntryId }
                                    }
                                    if (containingBlock != null) {
                                        repository.deleteEntry(s.set.id, containingBlock.id, s.newEntryId)
                                    }
                                }
                                onDismiss()
                            }
                        },
                        onEditValues = {
                            // Go back to values screen for the same target
                            val block = s.fullSet.setBlocks.firstOrNull { blk ->
                                blk.exerciseEntries.any { it.id == s.newEntryId }
                            }
                            if (block != null) {
                                val prevEntry = block.exerciseEntries
                                    .sortedBy { it.order }
                                    .let { entries ->
                                        val idx = entries.indexOfFirst { it.id == s.newEntryId }
                                        if (idx > 0) entries[idx - 1] else null
                                    }
                                step = Step.SetValues(
                                    s.set, s.fullSet,
                                    PlaceTarget.InBlock(block.id, block.name, block.setsCount, prevEntry?.id),
                                    s.planDate
                                )
                            }
                        },
                        onDone = onDismiss
                    )

                    is Step.Err -> Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(s.msg, fontSize = 15.sp, color = colors.textSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            if (s.onRetry != null) {
                                Button(
                                    onClick = { s.onRetry.invoke() },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A))
                                ) { Text("Повторить", fontWeight = FontWeight.SemiBold) }
                            }
                            TextButton(onClick = { step = Step.PickSet }) {
                                Text("Выбрать другую тренировку", color = colors.textSecondary)
                            }
                        }
                    }

                    // SetValues is handled as overlay below — this branch won't be reached
                    // but needed for exhaustive when
                    is Step.SetValues -> Unit
                }
            }

            // Overlay layer: SetValues sheet slides over PickPlace
            val sv = step as? Step.SetValues
            if (sv != null) {
                // Scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB2040503))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { goBack() }
                )
                // Bottom sheet panel
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    SetValuesScreen(
                        exerciseName = exerciseName,
                        exerciseGifUrl = exerciseGifUrl,
                        exerciseTypes = exerciseTypes,
                        allowsWeight = allowsWeight,
                        set = sv.set,
                        fullSet = sv.fullSet,
                        target = sv.target,
                        planDate = sv.planDate,
                        colors = colors,
                        isSaving = false,
                        onBack = { goBack() },
                        onConfirm = { typeId, reps, duration, weight, distanceMeters, speedKmh, intensity, rest, sets ->
                            fun doSave() {
                                step = Step.Saving
                                scope.launch {
                                    val result = saveEntry(
                                        repository = repository,
                                        setId = sv.set.id,
                                        target = sv.target,
                                        exerciseId = exerciseId,
                                        exerciseTypeId = typeId,
                                        reps = reps,
                                        durationSeconds = duration,
                                        weightKg = weight,
                                        distanceMeters = distanceMeters,
                                        speedKmh = speedKmh,
                                        intensity = intensity,
                                        restSeconds = rest,
                                        newBlockSets = sets
                                    )
                                    if (result == null) {
                                        step = Step.Err(
                                            msg = "Не удалось добавить упражнение. Проверьте соединение.",
                                            onRetry = { doSave() }
                                        )
                                    } else {
                                        val updated = repository.getSetById(sv.set.id)
                                        if (updated != null) {
                                            step = Step.Done(sv.set, updated, result.entryId, result.blockId, sv.planDate)
                                        } else {
                                            onDismiss()
                                        }
                                    }
                                }
                            }
                            doSave()
                        }
                    )
                }
            }
        }
    }
}

// ── Save logic ────────────────────────────────────────────────────────────────

private data class SaveResult(val entryId: String, val blockId: String?)

private suspend fun saveEntry(
    repository: TrainingSetRepository,
    setId: String,
    target: PlaceTarget,
    exerciseId: String,
    exerciseTypeId: String,
    reps: Int?,
    durationSeconds: Int?,
    weightKg: Float?,
    distanceMeters: Float?,
    speedKmh: Float?,
    intensity: Int?,
    restSeconds: Int,
    newBlockSets: Int
): SaveResult? {
    val blockId: String
    val createdBlockId: String?

    when (target) {
        is PlaceTarget.InBlock -> {
            blockId = target.blockId
            createdBlockId = null
        }
        is PlaceTarget.NewBlock -> {
            // Create the new block at the end first
            val ok = repository.addBlock(setId, AddBlockRequest(
                name = null, setsCount = newBlockSets,
                restBetweenSetsSeconds = 90, restAfterBlockSeconds = 120
            ))
            if (!ok) return null
            val updatedSet = repository.getSetById(setId) ?: return null
            val newBlock = updatedSet.setBlocks.maxByOrNull { it.order } ?: return null
            blockId = newBlock.id
            createdBlockId = newBlock.id

            // If not at end, shift block orders
            if (target.afterBlockId != null) {
                val blocks = updatedSet.setBlocks.sortedBy { it.order }
                val afterIdx = blocks.indexOfFirst { it.id == target.afterBlockId }
                if (afterIdx >= 0) {
                    // Build new order: blocks[0..afterIdx] + newBlock + blocks[afterIdx+1..]
                    val reordered = mutableListOf<SetBlockDto>()
                    blocks.forEach { b ->
                        if (b.id != newBlock.id) {
                            reordered.add(b)
                            if (b.id == target.afterBlockId) reordered.add(newBlock)
                        }
                    }
                    reordered.forEachIndexed { idx, b ->
                        if (b.order != idx + 1)
                            repository.updateBlock(setId, b.id, UpdateBlockRequest(order = idx + 1))
                    }
                }
            }
        }
    }

    // Add entry to the block (server appends to end)
    val entryOk = repository.addEntry(setId, blockId, AddExerciseEntryRequest(
        exerciseId = exerciseId,
        exerciseTypeId = exerciseTypeId,
        reps = reps,
        durationSeconds = durationSeconds,
        distanceMeters = distanceMeters,
        weightKg = weightKg,
        speedKmh = speedKmh,
        intensity = intensity,
        restAfterCurrentEntrySeconds = restSeconds,
        intervals = emptyList()
    ))
    if (!entryOk) return null

    // Reload block to get new entry id
    val refreshed = repository.getSetById(setId) ?: return null
    val block = refreshed.setBlocks.firstOrNull { it.id == blockId } ?: return null
    val newEntry = block.exerciseEntries.maxByOrNull { it.order } ?: return null

    // If placement is not at end, reorder entries within block
    if (target is PlaceTarget.InBlock && target.insertAfterEntryId != null) {
        val entries = block.exerciseEntries.sortedBy { it.order }
        val reordered = mutableListOf<ExerciseEntryDto>()
        entries.forEach { e ->
            if (e.id != newEntry.id) {
                reordered.add(e)
                if (e.id == target.insertAfterEntryId) reordered.add(newEntry)
            }
        }
        // If insertAfterEntryId == "START", put newEntry first
        if (target.insertAfterEntryId == "START") {
            reordered.clear()
            reordered.add(newEntry)
            entries.filter { it.id != newEntry.id }.forEach { reordered.add(it) }
        }
        if (reordered.size == entries.size) {
            reordered.forEachIndexed { idx, e ->
                if (e.order != idx + 1)
                    repository.updateEntry(setId, blockId, e.id, UpdateEntryRequest(order = idx + 1))
            }
        }
    }

    return SaveResult(newEntry.id, createdBlockId)
}

// ── Screen 1: Pick set ────────────────────────────────────────────────────────

@Composable
private fun PickSetScreen(
    exerciseName: String,
    planSets: List<SetPickerDto>,
    planDateBySetId: Map<String, LocalDate>,
    mineSets: List<SetPickerDto>,
    filter: PickSetFilter,
    exerciseId: String,
    colors: AppColors,
    onFilterChange: (PickSetFilter) -> Unit,
    onSelect: (SetPickerDto) -> Unit,
    onCreateNew: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    ),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.ChevronLeft, contentDescription = "Закрыть", tint = colors.onBackground, modifier = Modifier.size(22.dp)) }
            Column {
                Text("Куда добавить?", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = colors.onBackground, lineHeight = 28.sp)
                Text(exerciseName, fontSize = 14.sp, color = colors.textSecondary)
            }
        }

        // Filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(PickSetFilter.ALL to "Все", PickSetFilter.PLAN to "Из плана", PickSetFilter.MINE to "Мои").forEach { (f, label) ->
                val selected = filter == f
                Box(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color(0xFFF2F4EC) else colors.surfaceVariant)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onFilterChange(f) }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        color = if (selected) Color(0xFF12160A) else colors.onBackground)
                }
            }
        }

        // List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val showPlan = filter == PickSetFilter.ALL || filter == PickSetFilter.PLAN
            val showMine = filter == PickSetFilter.ALL || filter == PickSetFilter.MINE

            if (showPlan && planSets.isNotEmpty()) {
                item(key = "plan_header") {
                    Text("Из плана", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onBackground,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                }
                items(planSets, key = { "plan_${it.id}" }) { set ->
                    val date = planDateBySetId[set.id]
                    val alreadyHas = set.setBlocks.any { blk ->
                        blk.exercisesCount > 0 // simplified: we don't know exact exercise ids in picker
                    }
                    PlanSetCard(set = set, date = date, colors = colors, onClick = { onSelect(set) })
                }
            }

            if (showMine && mineSets.isNotEmpty()) {
                item(key = "mine_header") {
                    Text("Мои тренировки", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onBackground,
                        modifier = Modifier.padding(top = 10.dp, bottom = 2.dp))
                }
                items(mineSets, key = { "mine_${it.id}" }) { set ->
                    MineSetCard(set = set, colors = colors, onClick = { onSelect(set) })
                }
            }

            item(key = "spacer") { Spacer(Modifier.height(4.dp)) }
        }

        // "Новая тренировка" button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp, top = 8.dp)
                .height(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceVariant)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCreateNew
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(20.dp))
                Text("Новая тренировка", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
            }
        }
    }
}

@Composable
private fun PlanSetCard(set: SetPickerDto, date: LocalDate?, colors: AppColors, onClick: () -> Unit) {
    val DAYS_RU = arrayOf("вс", "пн", "вт", "ср", "чт", "пт", "сб")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.card)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Date column
        if (date != null) {
            Column(
                modifier = Modifier.width(40.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    fontFamily = SofiaSansFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    lineHeight = 30.sp,
                    color = colors.onBackground
                )
                Text(
                    DAYS_RU[date.dayOfWeek.value % 7],
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
            }
        }
        // Image
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF241F40)),
            contentAlignment = Alignment.Center
        ) {
            if (set.imageUrl != null) {
                AsyncImage(
                    model = set.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(24.dp))
            }
        }
        // Text
        Column(modifier = Modifier.weight(1f)) {
            Text(set.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 2, lineHeight = 20.sp)
            SetMetaLine(set = set, colors = colors)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun MineSetCard(set: SetPickerDto, colors: AppColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.card)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF241F40)),
            contentAlignment = Alignment.Center
        ) {
            if (set.imageUrl != null) {
                AsyncImage(
                    model = set.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(24.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(set.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 2, lineHeight = 20.sp)
            SetMetaLine(set = set, colors = colors)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SetMetaLine(set: SetPickerDto, colors: AppColors) {
    val parts = buildList {
        if (set.estimatedDurationMinutes > 0) add("${set.estimatedDurationMinutes} мин")
        if (set.exerciseCount > 0) {
            val n = set.exerciseCount
            val word = when {
                n % 10 == 1 && n % 100 != 11 -> "упражнение"
                n % 10 in 2..4 && n % 100 !in 12..14 -> "упражнения"
                else -> "упражнений"
            }
            add("$n $word")
        }
    }
    if (parts.isNotEmpty()) {
        Text(parts.joinToString(", "), fontSize = 14.sp, color = colors.textSecondary, modifier = Modifier.padding(top = 3.dp))
    }
}

// ── Screen 2: Pick place ──────────────────────────────────────────────────────

@Composable
private fun PickPlaceScreen(
    exerciseName: String,
    exerciseGifUrl: String?,
    set: SetPickerDto,
    planDate: LocalDate?,
    fullSet: TrainingSetDto?,
    colors: AppColors,
    onBack: () -> Unit,
    onPlaceSelected: (PlaceTarget) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Detect system reduced-motion setting
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    // Track drop zone bounds for drag detection
    val dropZoneBounds = remember { mutableStateMapOf<PlaceTarget, Rect>() }

    // Drag state
    var isDragging by remember { mutableStateOf(false) }
    // Absolute drag position in root coords (finger position)
    var dragAbsPos by remember { mutableStateOf(Offset.Zero) }
    // Card's original rect in root coords (measured once)
    var cardBaseRect by remember { mutableStateOf(Rect.Zero) }
    // Animated offset from base position (x, y)
    val dragOffsetAnim = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    // Card scale: 1.0 (rest) → 1.04 (lifted) → 0.85 (hovering over zone)
    val cardScale by animateFloatAsState(
        targetValue = when {
            !isDragging -> 1f
            else -> if (dragAbsPos != Offset.Zero) 1.04f else 1f
        },
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "drag_scale"
    )
    var hoveredTarget by remember { mutableStateOf<PlaceTarget?>(null) }
    var prevHoveredTarget by remember { mutableStateOf<PlaceTarget?>(null) }

    // List scroll area rect (for edge-scroll detection)
    var listAreaRect by remember { mutableStateOf(Rect.Zero) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        ScreenHeader(
            title = set.name,
            subtitle = planDate?.let { formatPlanDate(it) } ?: "Моя тренировка",
            colors = colors,
            onBack = onBack
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .onGloballyPositioned { coords -> listAreaRect = coords.boundsInRoot() }
        ) {
            if (fullSet == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Lime, modifier = Modifier.size(32.dp))
                }
            } else {
                val sortedBlocks = fullSet.setBlocks.sortedBy { it.order }
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    sortedBlocks.forEachIndexed { blockIdx, block ->
                        val sortedEntries = block.exerciseEntries.sortedBy { it.order }
                        // Single target per block: append to end (insertAfterEntryId = null means end)
                        val blockTarget = PlaceTarget.InBlock(block.id, block.name, block.setsCount, null)

                        item(key = "block_${block.id}") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(colors.card)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Block header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        block.name ?: "Блок ${blockIdx + 1}",
                                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onBackground
                                    )
                                    Text(
                                        roundsLabel(block.setsCount),
                                        fontFamily = SofiaSansFamily, fontWeight = FontWeight.ExtraBold,
                                        fontSize = 22.sp, color = colors.onBackground
                                    )
                                }

                                // Exercises
                                sortedEntries.forEach { entry ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!entry.exerciseImageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = entry.exerciseImageUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.exerciseName ?: "—", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(entryMeta(entry), fontSize = 14.sp, color = colors.textSecondary)
                                        }
                                    }
                                }

                                // Single drop zone at the bottom of this block
                                val blockLabel = "В блок «${block.name ?: "Блок ${blockIdx + 1}"}»"
                                DropZoneRow(
                                    label = blockLabel,
                                    isHovered = hoveredTarget == blockTarget,
                                    isDragging = isDragging,
                                    reduceMotion = reduceMotion,
                                    colors = colors,
                                    onGloballyPositioned = { rect -> dropZoneBounds[blockTarget] = rect },
                                    onClick = { onPlaceSelected(blockTarget) }
                                )
                            }
                        }

                        // "Новый блок" after each existing block (lime style)
                        item(key = "new_block_after_${block.id}") {
                            val newBlockTarget = PlaceTarget.NewBlock(afterBlockId = block.id)
                            DropZoneRow(
                                label = "Новый блок",
                                isHovered = hoveredTarget == newBlockTarget,
                                isDragging = isDragging,
                                reduceMotion = reduceMotion,
                                colors = colors,
                                onGloballyPositioned = { rect -> dropZoneBounds[newBlockTarget] = rect },
                                onClick = { onPlaceSelected(newBlockTarget) },
                                isNewBlock = true
                            )
                        }
                    }

                    // If no blocks at all: single drop zone
                    if (sortedBlocks.isEmpty()) {
                        item(key = "empty_first_block") {
                            val newBlockTarget = PlaceTarget.NewBlock(afterBlockId = null)
                            DropZoneRow(
                                label = "Создать первый блок",
                                isHovered = hoveredTarget == newBlockTarget,
                                isDragging = isDragging,
                                reduceMotion = reduceMotion,
                                colors = colors,
                                onGloballyPositioned = { rect -> dropZoneBounds[newBlockTarget] = rect },
                                onClick = { onPlaceSelected(newBlockTarget) },
                                isNewBlock = true
                            )
                        }
                    }
                }
            }

            // Floating exercise panel (draggable) — dark panel full-width, top corners 28dp
            if (fullSet != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(Color(0xFF1F231B))
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hint text
                    Text(
                        text = if (isDragging) "Отпусти в нужном месте" else "Перетащи в блок или нажми на пунктир",
                        fontSize = 13.sp,
                        color = Color(0xFFA5AB99),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    // Ghost card (always present in tray; fades to pale when dragging)
                    val trayAlpha by animateFloatAsState(
                        targetValue = if (isDragging) 0.35f else 1f,
                        animationSpec = if (reduceMotion) tween(0) else tween(durationMillis = 180),
                        label = "tray_alpha"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = trayAlpha }
                            .onGloballyPositioned { coords ->
                                cardBaseRect = coords.boundsInRoot()
                            }
                            .shadow(0.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFF2F4EC))
                            .pointerInput(Unit) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startOffset ->
                                        isDragging = true
                                        // Convert local start offset to root coordinates
                                        dragAbsPos = Offset(
                                            cardBaseRect.left + startOffset.x,
                                            cardBaseRect.top + startOffset.y
                                        )
                                        scope.launch {
                                            dragOffsetAnim.snapTo(Offset.Zero)
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { _, amount ->
                                        dragAbsPos = dragAbsPos + amount
                                        scope.launch {
                                            dragOffsetAnim.snapTo(dragOffsetAnim.value + amount)
                                        }

                                        // Edge-scroll the list
                                        val listTop = listAreaRect.top
                                        val listBottom = listAreaRect.bottom
                                        scope.launch {
                                            when {
                                                dragAbsPos.y < listTop + with(density) { 60.dp.toPx() } ->
                                                    listState.scroll { scrollBy(-10f) }
                                                dragAbsPos.y > listBottom - with(density) { 60.dp.toPx() } ->
                                                    listState.scroll { scrollBy(10f) }
                                            }
                                        }

                                        // Determine hovered drop zone by finger Y
                                        val newHovered = dropZoneBounds.entries
                                            .firstOrNull { dragAbsPos.y in it.value.top..it.value.bottom }
                                            ?.key
                                        if (newHovered != prevHoveredTarget) {
                                            prevHoveredTarget = newHovered
                                            if (newHovered != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                        hoveredTarget = newHovered
                                    },
                                    onDragEnd = {
                                        val target = hoveredTarget
                                        isDragging = false
                                        hoveredTarget = null
                                        prevHoveredTarget = null
                                        if (target != null) {
                                            // Snap reset then navigate
                                            scope.launch { dragOffsetAnim.snapTo(Offset.Zero) }
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onPlaceSelected(target)
                                        } else {
                                            // Spring return to original position
                                            scope.launch {
                                                dragOffsetAnim.animateTo(
                                                    targetValue = Offset.Zero,
                                                    animationSpec = if (reduceMotion) tween(0)
                                                    else spring(
                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                        stiffness = Spring.StiffnessMedium
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        hoveredTarget = null
                                        prevHoveredTarget = null
                                        scope.launch {
                                            dragOffsetAnim.animateTo(
                                                Offset.Zero,
                                                animationSpec = if (reduceMotion) tween(0)
                                                else spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                            )
                                        }
                                    }
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (exerciseGifUrl != null) {
                                    AsyncImage(model = exerciseGifUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(24.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    exerciseName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF12160A),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    lineHeight = 19.sp
                                )
                                Text(
                                    text = "Ещё не делали",
                                    fontSize = 13.sp,
                                    color = Color(0xFF5A6150)
                                )
                            }
                            Icon(
                                Icons.Default.DragHandle,
                                contentDescription = null,
                                tint = Color(0xFF8E9882),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Floating drag card — absolutely positioned, follows finger
            if (isDragging && fullSet != null) {
                // Convert root coords back to this Box's local space
                val boxLeft = listAreaRect.left
                val boxTop = listAreaRect.top
                val floatX = cardBaseRect.left - boxLeft + dragOffsetAnim.value.x
                val floatY = cardBaseRect.top - boxTop + dragOffsetAnim.value.y

                // Target scale: 0.85 when hovering a zone, 1.04 otherwise
                val floatScale by animateFloatAsState(
                    targetValue = if (hoveredTarget != null) 0.85f else 1.04f,
                    animationSpec = if (reduceMotion) tween(0)
                    else tween(durationMillis = 180),
                    label = "float_scale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .absoluteOffset { IntOffset(floatX.roundToInt(), floatY.roundToInt()) }
                            .width(with(density) { cardBaseRect.width.toDp() })
                            .shadow(18.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFFF2F4EC))
                            .graphicsLayer {
                                scaleX = floatScale
                                scaleY = floatScale
                                rotationZ = if (reduceMotion) 0f else 2f
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.5f)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                if (exerciseGifUrl != null) {
                                    AsyncImage(model = exerciseGifUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(24.dp))
                                }
                            }
                            if (hoveredTarget == null) {
                                Text(
                                    exerciseName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF12160A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                // When hovering: collapsed — only GIF + name, no subtitle
                                Text(
                                    exerciseName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF12160A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DropZoneRow(
    label: String,
    isHovered: Boolean,
    isDragging: Boolean,
    reduceMotion: Boolean,
    colors: AppColors,
    onGloballyPositioned: (Rect) -> Unit,
    onClick: () -> Unit,
    isNewBlock: Boolean = false
) {
    val baseHeight = if (isNewBlock) 50.dp else 46.dp
    val targetHeight = if (isHovered) baseHeight + 10.dp else baseHeight
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = if (reduceMotion) tween(0) else tween(durationMillis = 200),
        label = "dropzone_height"
    )

    val textColor = if (isNewBlock) Lime else Color(0xFFCDD2C2)
    val iconTint = if (isHovered || isNewBlock) Lime else Color(0xFF59614C)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(animatedHeight)
            .onGloballyPositioned { coords -> onGloballyPositioned(coords.boundsInRoot()) }
            .clip(RoundedCornerShape(16.dp))
            .background(if (isHovered) Lime.copy(alpha = 0.12f) else Color.Transparent)
            .dashedBorder(
                strokeWidth = 1.5.dp,
                color = if (isHovered) Lime else Color(0xFF59614C),
                cornerRadius = 16.dp,
                dashLength = 6.dp,
                gapLength = 4.dp
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isHovered) Lime else textColor)
        }
    }
}

/** Dashed border Modifier using Canvas draw. */
private fun Modifier.dashedBorder(
    strokeWidth: androidx.compose.ui.unit.Dp,
    color: Color,
    cornerRadius: androidx.compose.ui.unit.Dp,
    dashLength: androidx.compose.ui.unit.Dp = 6.dp,
    gapLength: androidx.compose.ui.unit.Dp = 4.dp
): Modifier = this.drawBehind {
    val stroke = strokeWidth.toPx()
    val radius = cornerRadius.toPx()
    val dash = dashLength.toPx()
    val gap = gapLength.toPx()
    val paint = androidx.compose.ui.graphics.Paint().also { p ->
        p.isAntiAlias = true
        p.color = color
        p.style = androidx.compose.ui.graphics.PaintingStyle.Stroke
        p.strokeWidth = stroke
        p.pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
    }
    drawContext.canvas.drawRoundRect(
        left = stroke / 2,
        top = stroke / 2,
        right = size.width - stroke / 2,
        bottom = size.height - stroke / 2,
        radiusX = radius,
        radiusY = radius,
        paint = paint
    )
}

// ── Screen 3: Set values ──────────────────────────────────────────────────────

private fun formatRestSeconds(seconds: Int): String {
    if (seconds <= 0) return "0 с"
    val mins = seconds / 60
    val secs = seconds % 60
    return when {
        mins > 0 && secs > 0 -> "$mins мин $secs с"
        mins > 0              -> "$mins мин"
        else                  -> "$seconds с"
    }
}

@Composable
private fun SetValuesScreen(
    exerciseName: String,
    exerciseGifUrl: String?,
    exerciseTypes: List<ExerciseTypeDto>,
    allowsWeight: Boolean,
    set: SetPickerDto,
    fullSet: TrainingSetDto,
    target: PlaceTarget,
    planDate: LocalDate?,
    colors: AppColors,
    isSaving: Boolean,
    onBack: () -> Unit,
    onConfirm: (typeId: String, reps: Int?, duration: Int?, weight: Float?, distanceMeters: Float?, speedKmh: Float?, intensity: Int?, rest: Int, sets: Int) -> Unit
) {
    val hasRepsType = exerciseTypes.any { it.measureCategory == "RepsBased" }
    val hasTimeType = exerciseTypes.any { it.measureCategory == "DurationOnly" }
    val showToggle = hasRepsType && hasTimeType

    var mode by remember {
        mutableStateOf(if (hasRepsType) ValuesMode.REPS else ValuesMode.TIME)
    }

    var setsCount by remember { mutableIntStateOf(3) }
    var repsCount by remember { mutableIntStateOf(10) }
    var durationSecs by remember { mutableIntStateOf(30) }
    var weightKgVal by remember { mutableFloatStateOf(0f) }
    var restSecs by remember { mutableIntStateOf(60) }
    var distanceKm by remember { mutableFloatStateOf(0f) }
    var paceSecsPer500 by remember { mutableIntStateOf(120) }
    var cardioMode by remember { mutableStateOf(CardioMode.TIME_DISTANCE) }
    val hasDistanceType = exerciseTypes.any { it.measureCategory == "DistanceBased" }
    val hasDurationOnly = exerciseTypes.any { it.measureCategory == "DurationOnly" }
    val distanceTypeId = exerciseTypes.firstOrNull { it.measureCategory == "DistanceBased" }?.id
    var intensityLevel by remember { mutableIntStateOf(2) }

    // Track which field is in manual-text-entry mode
    var editingField by remember { mutableStateOf<String?>(null) }
    var editText by remember { mutableStateOf("") }

    val isNewBlock = target is PlaceTarget.NewBlock
    val blockSetsCount = (target as? PlaceTarget.InBlock)?.blockSetsCount
    val blockName = when (target) {
        is PlaceTarget.InBlock -> target.blockName ?: "блок"
        is PlaceTarget.NewBlock -> null
    }

    // Bottom sheet panel
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
            .background(colors.surface)
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header: GIF + exercise name + context label
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            AsyncImage(
                model = exerciseGifUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White),
                contentScale = ContentScale.Fit
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exerciseName,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onBackground,
                    lineHeight = 24.sp
                )
                val contextLabel = when (target) {
                    is PlaceTarget.NewBlock -> "Добавляем новым блоком"
                    is PlaceTarget.InBlock  -> "Блок «${blockName}», ${roundsLabel(blockSetsCount ?: 1)}"
                }
                Text(
                    text = contextLabel,
                    fontSize = 14.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }

        // Block card — only for new blocks, shows "Подходы" only
        if (isNewBlock) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Color(0xFF59614C), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Новый блок", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                    Text("для всего блока", fontSize = 12.sp, color = colors.textSecondary)
                }
                StepperRow(
                    label = "Подходы",
                    displayText = setsCount.toString(),
                    fieldKey = "sets",
                    editingField = editingField,
                    editText = editText,
                    colors = colors,
                    onDecrement = { setsCount = (setsCount - 1).coerceAtLeast(1) },
                    onIncrement = { setsCount = (setsCount + 1).coerceAtMost(12) },
                    onStartEdit = { editingField = "sets"; editText = setsCount.toString() },
                    onEditTextChange = { editText = it },
                    onCommitEdit = {
                        setsCount = editText.toIntOrNull()?.coerceIn(1, 12) ?: setsCount
                        editingField = null
                    }
                )
            }
        }

        // Exercise card — toggle, values, rest
        val exerciseCardLabel = if (isNewBlock) "в каждом подходе" else "в каждом круге"
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF1F231B))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Упражнение", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                Text(exerciseCardLabel, fontSize = 12.sp, color = colors.textSecondary)
            }

            // Toggle (if both modes available, non-cardio only)
            if (showToggle && !hasDistanceType) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    listOf(ValuesMode.REPS to "Повторы и вес", ValuesMode.TIME to "Время").forEach { (m, label) ->
                        val selected = mode == m
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.surface else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { mode = m }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) colors.onBackground else colors.textSecondary
                            )
                        }
                    }
                }
            }

            if (hasDistanceType) {
                // ── Cardio pair mode switcher ──
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    listOf(
                        CardioMode.TIME_DISTANCE to "Время + км",
                        CardioMode.TIME_SPEED to "Время + темп",
                        CardioMode.DISTANCE_SPEED to "Км + темп"
                    ).forEach { (cMode, label) ->
                        val selected = cardioMode == cMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) colors.surface else Color.Transparent)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    when (cMode) {
                                        CardioMode.TIME_DISTANCE -> paceSecsPer500 = 120
                                        CardioMode.TIME_SPEED -> distanceKm = 0f
                                        CardioMode.DISTANCE_SPEED -> durationSecs = 0
                                    }
                                    cardioMode = cMode
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                color = if (selected) colors.onBackground else colors.textSecondary)
                        }
                    }
                }
                // Active 2 steppers
                if (cardioMode != CardioMode.DISTANCE_SPEED) {
                    StepperRow(
                        label = "Время",
                        displayText = formatRestSeconds(durationSecs),
                        fieldKey = "duration",
                        editingField = editingField, editText = editText, colors = colors,
                        onDecrement = { durationSecs = (durationSecs - 60).coerceAtLeast(60) },
                        onIncrement = { durationSecs += 60 },
                        onStartEdit = { editingField = "duration"; editText = durationSecs.toString() },
                        onEditTextChange = { editText = it },
                        onCommitEdit = { durationSecs = editText.toIntOrNull()?.coerceIn(60, 7200) ?: durationSecs; editingField = null }
                    )
                }
                if (cardioMode != CardioMode.TIME_SPEED) {
                    val distDisplay = if (distanceKm > 0f) "%.1f км".format(distanceKm) else "— км"
                    StepperRow(
                        label = "Дистанция",
                        displayText = distDisplay,
                        fieldKey = "distance",
                        editingField = editingField, editText = editText, colors = colors,
                        onDecrement = { distanceKm = (distanceKm - 0.5f).coerceAtLeast(0f) },
                        onIncrement = { distanceKm += 0.5f },
                        onStartEdit = { editingField = "distance"; editText = if (distanceKm > 0f) distanceKm.toString() else "" },
                        onEditTextChange = { editText = it },
                        onCommitEdit = { distanceKm = editText.replace(",", ".").toFloatOrNull()?.coerceIn(0f, 200f) ?: distanceKm; editingField = null }
                    )
                }
                if (cardioMode != CardioMode.TIME_DISTANCE) {
                    StepperRow(
                        label = "Темп, 500 м",
                        displayText = formatPace(paceSecsPer500),
                        fieldKey = "pace",
                        editingField = editingField, editText = editText, colors = colors,
                        onDecrement = { paceSecsPer500 = (paceSecsPer500 - 1).coerceAtLeast(60) },
                        onIncrement = { paceSecsPer500 = (paceSecsPer500 + 1).coerceAtMost(300) },
                        onStartEdit = { editingField = "pace"; editText = paceSecsPer500.toString() },
                        onEditTextChange = { editText = it },
                        onCommitEdit = { paceSecsPer500 = editText.toIntOrNull()?.coerceIn(60, 300) ?: paceSecsPer500; editingField = null }
                    )
                }
                // Computed 3rd value
                val cardioComputed: String? = when (cardioMode) {
                    CardioMode.TIME_DISTANCE -> if (durationSecs > 0 && distanceKm > 0f) {
                        val paceComputed = (durationSecs.toFloat() * 500f / (distanceKm * 1000f)).toInt().coerceIn(60, 300)
                        "Темп выходит: ${formatPace(paceComputed)}"
                    } else null
                    CardioMode.TIME_SPEED -> if (durationSecs > 0) {
                        val distKm = durationSecs.toFloat() / paceSecsPer500 * 500f / 1000f
                        "Дистанция выходит: %.2f км".format(distKm)
                    } else null
                    CardioMode.DISTANCE_SPEED -> if (distanceKm > 0f) {
                        val sec = (distanceKm * 1000f / 500f * paceSecsPer500).toInt()
                        "Время выходит: %d:%02d".format(sec / 60, sec % 60)
                    } else null
                }
                if (cardioComputed != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(cardioComputed, fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.padding(start = 4.dp))
                }
            } else {
                // Reps or Duration (non-cardio)
                // Intensity selector for DurationOnly cardio (jump rope, elliptical, etc.)
                if (hasDurationOnly && mode == ValuesMode.TIME) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        listOf(1 to "Легко", 2 to "Средне", 3 to "Тяжело").forEach { (level, label) ->
                            val selected = intensityLevel == level
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.surface else Color.Transparent)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { intensityLevel = level }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                    color = if (selected) colors.onBackground else colors.textSecondary)
                            }
                        }
                    }
                }
                if (mode == ValuesMode.REPS) {
                    StepperRow(
                        label = "Повторы",
                        displayText = repsCount.toString(),
                        fieldKey = "reps",
                        editingField = editingField,
                        editText = editText,
                        colors = colors,
                        onDecrement = { repsCount = (repsCount - 1).coerceAtLeast(1) },
                        onIncrement = { repsCount = (repsCount + 1).coerceAtMost(999) },
                        onStartEdit = { editingField = "reps"; editText = repsCount.toString() },
                        onEditTextChange = { editText = it },
                        onCommitEdit = {
                            repsCount = editText.toIntOrNull()?.coerceIn(1, 999) ?: repsCount
                            editingField = null
                        }
                    )
                } else {
                    StepperRow(
                        label = "Время",
                        displayText = formatRestSeconds(durationSecs),
                        fieldKey = "duration",
                        editingField = editingField,
                        editText = editText,
                        colors = colors,
                        onDecrement = { durationSecs = (durationSecs - 5).coerceAtLeast(5) },
                        onIncrement = { durationSecs = (durationSecs + 5).coerceAtMost(3600) },
                        onStartEdit = { editingField = "duration"; editText = durationSecs.toString() },
                        onEditTextChange = { editText = it },
                        onCommitEdit = {
                            durationSecs = editText.toIntOrNull()?.coerceIn(5, 3600) ?: durationSecs
                            editingField = null
                        }
                    )
                }

                // Weight (reps mode + allowsWeight)
                if (mode == ValuesMode.REPS && allowsWeight) {
                    val weightDisplay = if (weightKgVal > 0f) {
                        val w = weightKgVal
                        if (w == w.toLong().toFloat()) "${w.toLong()} кг" else "$w кг"
                    } else "— кг"
                    StepperRow(
                        label = "Вес",
                        displayText = weightDisplay,
                        fieldKey = "weight",
                        editingField = editingField,
                        editText = editText,
                        colors = colors,
                        onDecrement = { weightKgVal = (weightKgVal - 2.5f).coerceAtLeast(0f) },
                        onIncrement = { weightKgVal = (weightKgVal + 2.5f).coerceAtMost(400f) },
                        onStartEdit = {
                            editingField = "weight"
                            editText = if (weightKgVal > 0f) weightKgVal.toString() else ""
                        },
                        onEditTextChange = { editText = it },
                        onCommitEdit = {
                            weightKgVal = editText.replace(",", ".").toFloatOrNull()?.coerceIn(0f, 400f) ?: weightKgVal
                            editingField = null
                        }
                    )
                }
            }

            // Rest
            StepperRow(
                label = "Отдых после",
                displayText = formatRestSeconds(restSecs),
                fieldKey = "rest",
                editingField = editingField,
                editText = editText,
                colors = colors,
                onDecrement = { restSecs = (restSecs - 15).coerceAtLeast(0) },
                onIncrement = { restSecs = (restSecs + 15).coerceAtMost(600) },
                onStartEdit = { editingField = "rest"; editText = restSecs.toString() },
                onEditTextChange = { editText = it },
                onCommitEdit = {
                    restSecs = editText.toIntOrNull()?.coerceIn(0, 600) ?: restSecs
                    editingField = null
                }
            )
        }

        // Confirm button
        val buttonLabel = if (isNewBlock) "Создать блок" else "Добавить в блок"
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(if (isSaving) colors.surfaceVariant else Lime)
                .clickable(
                    enabled = !isSaving,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    val repsType = exerciseTypes.firstOrNull { it.measureCategory == "RepsBased" }
                    val timeType = exerciseTypes.firstOrNull { it.measureCategory == "DurationOnly" }
                    val typeId = if (hasDistanceType) {
                        distanceTypeId ?: exerciseTypes.firstOrNull()?.id ?: ""
                    } else when (mode) {
                        ValuesMode.REPS -> repsType?.id ?: exerciseTypes.firstOrNull()?.id ?: ""
                        ValuesMode.TIME -> timeType?.id ?: exerciseTypes.firstOrNull()?.id ?: ""
                    }
                    val reps = if (!hasDistanceType && mode == ValuesMode.REPS) repsCount else null
                    val duration = if (hasDistanceType) {
                        if (cardioMode != CardioMode.DISTANCE_SPEED && durationSecs > 0) durationSecs else null
                    } else {
                        if (mode == ValuesMode.TIME) durationSecs else null
                    }
                    val weight = if (!hasDistanceType && mode == ValuesMode.REPS && allowsWeight && weightKgVal > 0f) weightKgVal else null
                    val distMeters = if (hasDistanceType && cardioMode != CardioMode.TIME_SPEED && distanceKm > 0f) distanceKm * 1000f else null
                    val spdKmh = if (hasDistanceType && cardioMode != CardioMode.TIME_DISTANCE) 1800f / paceSecsPer500 else null
                    val intentVal = if (!hasDistanceType && hasDurationOnly && mode == ValuesMode.TIME) intensityLevel else null
                    onConfirm(typeId, reps, duration, weight, distMeters, spdKmh, intentVal, restSecs, setsCount)
                },
            contentAlignment = Alignment.Center
        ) {
            if (isSaving) {
                CircularProgressIndicator(color = Lime, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Text(buttonLabel, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF12160A))
            }
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    displayText: String,
    fieldKey: String,
    editingField: String?,
    editText: String,
    colors: AppColors,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onStartEdit: () -> Unit,
    onEditTextChange: (String) -> Unit,
    onCommitEdit: () -> Unit
) {
    val isEditing = editingField == fieldKey
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
            modifier = Modifier.weight(1f)
        )
        // Minus button
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.cardButton)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDecrement() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Remove, contentDescription = "Меньше", tint = colors.onBackground, modifier = Modifier.size(20.dp))
        }
        // Value (tappable → text input)
        Box(
            modifier = Modifier
                .width(94.dp)
                .height(48.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onStartEdit() },
            contentAlignment = Alignment.Center
        ) {
            if (isEditing) {
                BasicTextField(
                    value = editText,
                    onValueChange = onEditTextChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onCommitEdit() }),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = SofiaSansFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = colors.onBackground,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { inner() }
                    }
                )
            } else {
                Text(
                    text = displayText,
                    fontFamily = SofiaSansFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = colors.onBackground,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1
                )
            }
        }
        // Plus button
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(colors.cardButton)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onIncrement() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "Больше", tint = colors.onBackground, modifier = Modifier.size(20.dp))
        }
    }
}

// ── Screen 4: Done ────────────────────────────────────────────────────────────

@Composable
private fun DoneScreen(
    set: SetPickerDto,
    fullSet: TrainingSetDto,
    newEntryId: String,
    planDate: LocalDate?,
    colors: AppColors,
    onBack: () -> Unit,
    onRevert: () -> Unit,
    onEditValues: () -> Unit,
    onDone: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(title = set.name, subtitle = planDate?.let { formatPlanDate(it) }, colors = colors, onBack = onBack)

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp, ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            item(key = "added_label") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.size(20.dp).clip(CircleShape).background(Lime),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF12160A), modifier = Modifier.size(12.dp)) }
                    Text("Упражнение добавлено", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Lime)
                }
            }

            fullSet.setBlocks.sortedBy { it.order }.forEachIndexed { blockIdx, block ->
                item(key = "done_block_${block.id}") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(colors.card)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(block.name ?: "Блок ${blockIdx + 1}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                            Text(roundsLabel(block.setsCount), fontFamily = SofiaSansFamily, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = colors.onBackground)
                        }

                        block.exerciseEntries.sortedBy { it.order }.forEach { entry ->
                            val isNew = entry.id == newEntryId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .let { if (isNew) it.border(2.dp, Lime, RoundedCornerShape(14.dp)) else it }
                                    .background(if (isNew) Lime.copy(alpha = 0.08f) else Color.Transparent)
                                    .padding(if (isNew) 8.dp else 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!entry.exerciseImageUrl.isNullOrBlank()) {
                                        AsyncImage(model = entry.exerciseImageUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                                    } else {
                                        Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.exerciseName ?: "—", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (isNew) Lime else colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(entryMeta(entry), fontSize = 14.sp, color = if (isNew) Lime.copy(alpha = 0.8f) else colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp, top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRevert,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.surfaceVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground),
                modifier = Modifier.height(52.dp)
            ) { Text("Вернуть", fontWeight = FontWeight.SemiBold) }

            OutlinedButton(
                onClick = onEditValues,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, colors.surfaceVariant),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onBackground),
                modifier = Modifier.height(52.dp)
            ) { Text("Значения", fontWeight = FontWeight.SemiBold) }

            Button(
                onClick = onDone,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF12160A)),
                modifier = Modifier.weight(1f).height(52.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Готово", fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ── Shared helpers ────────────────────────────────────────────────────────────

@Composable
private fun ScreenHeader(title: String, subtitle: String?, colors: AppColors, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onBack
                ),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.ChevronLeft, contentDescription = "Назад", tint = colors.onBackground, modifier = Modifier.size(22.dp)) }
        Column {
            Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = colors.onBackground, lineHeight = 26.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, fontSize = 14.sp, color = colors.textSecondary)
        }
    }
}

private fun formatPlanDate(date: LocalDate): String {
    val MONTHS = arrayOf("января", "февраля", "марта", "апреля", "мая", "июня", "июля", "августа", "сентября", "октября", "ноября", "декабря")
    val DAYS = arrayOf("воскресенье", "понедельник", "вторник", "среда", "четверг", "пятница", "суббота")
    return "${DAYS[date.dayOfWeek.value % 7].replaceFirstChar { it.uppercase() }}, ${date.dayOfMonth} ${MONTHS[date.monthValue - 1]}, из плана"
}

private fun roundsLabel(count: Int): String {
    return when {
        count % 10 == 1 && count % 100 != 11 -> "$count круг"
        count % 10 in 2..4 && count % 100 !in 12..14 -> "$count круга"
        else -> "$count кругов"
    }
}

private fun entryMeta(entry: ExerciseEntryDto): String {
    return when {
        entry.durationSeconds != null -> "${entry.durationSeconds} сек"
        entry.reps != null && entry.weightKg != null && entry.weightKg > 0 -> "${entry.reps} × ${entry.weightKg.toInt()} кг"
        entry.reps != null -> "${entry.reps} повторов"
        else -> "—"
    }
}
