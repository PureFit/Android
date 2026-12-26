package com.purefit.app.ui.screens.sets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.AddBlockRequest
import com.purefit.app.data.api.models.AddExerciseEntryRequest
import com.purefit.app.data.api.models.CreateSetRequest
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Error
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

// ── Draft models ──────────────────────────────────────────────────────────────

private data class DraftEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val exerciseId: String,
    val exerciseName: String,
    val nameRu: String?,
    val gifUrl: String?,
    val exerciseTypeId: String,
    val reps: Int = 10
)

private data class DraftBlock(
    val id: String = java.util.UUID.randomUUID().toString(),
    val entries: List<DraftEntry> = emptyList(),
    val setsCount: Int = 3,
    val restBetweenSetsSeconds: Int = 90,
    val restAfterBlockSeconds: Int = 120
)

// ── Constants ─────────────────────────────────────────────────────────────────

private val FOCUS_OPTIONS = listOf(
    "Chest" to "Грудь",
    "Back" to "Спина",
    "Legs" to "Ноги",
    "Shoulders" to "Плечи",
    "Arms" to "Руки",
    "Core" to "Пресс"
)

private fun setsCountLabel(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> "круг"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "круга"
    else -> "кругов"
}

private fun formatRestSeconds(s: Int): String = when {
    s <= 0 -> "нет"
    s < 60 -> "$s сек"
    s % 60 == 0 -> "${s / 60} мин"
    else -> "${s / 60} мин ${s % 60} сек"
}

// ── Screen ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateWorkoutScreen(
    onBack: () -> Unit,
    onCreated: (setId: String) -> Unit = {}
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val repository = remember { TrainingSetRepository(TokenDataStore(context)) }
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var selectedFocus by remember { mutableStateOf<String?>(null) }
    var isPublic by remember { mutableStateOf(false) }
    var simpleMode by remember { mutableStateOf(false) }
    var blocks by remember { mutableStateOf(listOf(DraftBlock())) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // New picker / arranger overlay state
    var showPicker by remember { mutableStateOf(false) }
    var pickerResult by remember { mutableStateOf<List<ExerciseDto>>(emptyList()) }
    var showArranger by remember { mutableStateOf(false) }
    // When non-null, exercises from picker go directly into this block (no arranger)
    var addToBlockId by remember { mutableStateOf<String?>(null) }

    val canSave = name.isNotBlank() && blocks.any { it.entries.isNotEmpty() }
    val hasExercises = blocks.any { it.entries.isNotEmpty() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Новый воркаут", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.screenBackground,
                    titleContentColor = colors.onBackground,
                    navigationIconContentColor = colors.onBackground
                )
            )
        },
        containerColor = colors.screenBackground
    ) { innerPadding ->

        Box(modifier = Modifier.fillMaxSize()) {

            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {

                // ── Name ─────────────────────────────────────────────────────
                item(key = "name") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        placeholder = {
                            Text("Название воркаута", color = colors.textHint, fontSize = 15.sp)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        textStyle = LocalTextStyle.current.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Lime.copy(alpha = 0.5f),
                            unfocusedBorderColor = colors.surfaceVariant,
                            focusedContainerColor = colors.card,
                            unfocusedContainerColor = colors.card,
                            focusedTextColor = colors.onBackground,
                            unfocusedTextColor = colors.onBackground,
                            cursorColor = Lime
                        )
                    )
                }

                // ── Focus chips ───────────────────────────────────────────────
                item(key = "focus") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Упор",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(FOCUS_OPTIONS.size) { i ->
                                val (key, label) = FOCUS_OPTIONS[i]
                                val sel = selectedFocus == key
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) Lime else colors.surfaceVariant)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { selectedFocus = if (sel) null else key }
                                        .padding(horizontal = 14.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        label,
                                        fontSize = 13.sp,
                                        color = if (sel) Color(0xFF12160A) else colors.textSecondary,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Toggles card ──────────────────────────────────────────────
                item(key = "toggles") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    simpleMode = !simpleMode
                                    if (!simpleMode) return@clickable
                                    if (blocks.size > 1) {
                                        val allEntries = blocks.flatMap { it.entries }
                                        blocks = listOf(blocks.first().copy(entries = allEntries))
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Простой режим",
                                    fontSize = 15.sp,
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Один блок без настройки пауз",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = simpleMode,
                                onCheckedChange = { checked ->
                                    simpleMode = checked
                                    if (checked && blocks.size > 1) {
                                        val allEntries = blocks.flatMap { it.entries }
                                        blocks = listOf(blocks.first().copy(entries = allEntries))
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.background,
                                    checkedTrackColor = Lime,
                                    uncheckedThumbColor = colors.textHint,
                                    uncheckedTrackColor = colors.surfaceVariant
                                )
                            )
                        }

                        HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isPublic = !isPublic }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Видна всем",
                                    fontSize = 15.sp,
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Друзья смогут её повторить",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = isPublic,
                                onCheckedChange = { isPublic = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.background,
                                    checkedTrackColor = Lime,
                                    uncheckedThumbColor = colors.textHint,
                                    uncheckedTrackColor = colors.surfaceVariant
                                )
                            )
                        }
                    }
                }

                // ── Pick exercises button (new flow) ─────────────────────────
                item(key = "pick_exercises") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (hasExercises) colors.card else Lime.copy(alpha = 0.12f))
                            .border(
                                1.5.dp,
                                if (hasExercises) colors.surfaceVariant else Lime.copy(alpha = 0.5f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { addToBlockId = null; showPicker = true }
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = null,
                                tint = if (hasExercises) colors.textSecondary else Lime,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                if (hasExercises) "Изменить упражнения" else "Выбрать упражнения",
                                fontSize = 14.sp,
                                color = if (hasExercises) colors.textSecondary else Lime,
                                fontWeight = if (hasExercises) FontWeight.Normal else FontWeight.SemiBold
                            )
                        }
                    }
                }

                // ── Blocks ────────────────────────────────────────────────────
                blocks.forEachIndexed { blockIndex, block ->
                    if (blockIndex > 0 && !simpleMode) {
                        item(key = "pause_$blockIndex") {
                            PauseTransitionRow(
                                seconds = blocks[blockIndex - 1].restAfterBlockSeconds,
                                colors = colors
                            )
                        }
                    }
                    item(key = block.id) {
                        BlockCard(
                            block = block,
                            blockIndex = blockIndex,
                            blockCount = blocks.size,
                            simpleMode = simpleMode,
                            colors = colors,
                            onSetsCountChange = { delta ->
                                blocks = blocks.toMutableList().also {
                                    it[blockIndex] = block.copy(
                                        setsCount = (block.setsCount + delta).coerceIn(1, 20)
                                    )
                                }
                            },
                            onRestBetweenChange = { delta ->
                                blocks = blocks.toMutableList().also {
                                    it[blockIndex] = block.copy(
                                        restBetweenSetsSeconds = (block.restBetweenSetsSeconds + delta).coerceIn(0, 300)
                                    )
                                }
                            },
                            onRestAfterChange = { delta ->
                                blocks = blocks.toMutableList().also {
                                    it[blockIndex] = block.copy(
                                        restAfterBlockSeconds = (block.restAfterBlockSeconds + delta).coerceIn(0, 600)
                                    )
                                }
                            },
                            onRepsChange = { entryId, delta ->
                                blocks = blocks.toMutableList().also { bl ->
                                    bl[blockIndex] = block.copy(
                                        entries = block.entries.map { e ->
                                            if (e.id == entryId) e.copy(reps = (e.reps + delta).coerceIn(1, 100)) else e
                                        }
                                    )
                                }
                            },
                            onRemoveEntry = { entryId ->
                                blocks = blocks.toMutableList().also { bl ->
                                    bl[blockIndex] = block.copy(
                                        entries = block.entries.filter { it.id != entryId }
                                    )
                                }
                            },
                            onRemoveBlock = if (blocks.size > 1) {
                                { blocks = blocks.toMutableList().also { it.removeAt(blockIndex) } }
                            } else null,
                            onAddExercise = { addToBlockId = block.id; showPicker = true }
                        )
                    }
                }

                // ── Add block button ──────────────────────────────────────────
                if (!simpleMode) {
                    item(key = "add_block") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.card)
                                .border(1.5.dp, colors.surfaceVariant, RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { blocks = blocks + DraftBlock() }
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Добавить блок", fontSize = 14.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }

                // ── Error ─────────────────────────────────────────────────────
                if (errorMsg != null) {
                    item(key = "err") {
                        Text(
                            errorMsg!!,
                            fontSize = 13.sp,
                            color = Error,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // ── Bottom action bar ─────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.background.copy(0.95f), colors.background)
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .navigationBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (canSave && !isSaving) Lime else colors.surfaceVariant)
                        .clickable(
                            enabled = canSave && !isSaving,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            isSaving = true
                            errorMsg = null
                            scope.launch {
                                // 1. Snapshot existing IDs
                                val existingIds = repository.getPickerSets()
                                    ?.map { it.id }?.toSet() ?: emptySet()

                                // 2. Create set
                                val created = repository.createSet(
                                    CreateSetRequest(
                                        name = name,
                                        description = null,
                                        imageUrl = null,
                                        setAccessType = if (isPublic) "Public" else "Private",
                                        trainingType = null,
                                        bodyPartFocus = selectedFocus
                                    )
                                )
                                if (!created) {
                                    errorMsg = "Не удалось создать воркаут"
                                    isSaving = false
                                    return@launch
                                }

                                // 3. Find new set ID
                                val afterSets = repository.getPickerSets() ?: emptyList()
                                val newSetId = afterSets.firstOrNull { it.id !in existingIds }?.id
                                if (newSetId == null) {
                                    errorMsg = "Не удалось найти созданный воркаут"
                                    isSaving = false
                                    return@launch
                                }

                                // 4. Create blocks
                                val blocksToSave = if (simpleMode) listOf(blocks.first()) else blocks
                                for (b in blocksToSave) {
                                    val ok = repository.addBlock(
                                        newSetId,
                                        AddBlockRequest(
                                            name = null,
                                            setsCount = b.setsCount,
                                            restBetweenSetsSeconds = if (simpleMode) 0 else b.restBetweenSetsSeconds,
                                            restAfterBlockSeconds = if (simpleMode) 0 else b.restAfterBlockSeconds
                                        )
                                    )
                                    if (!ok) {
                                        errorMsg = "Не удалось создать блок"
                                        isSaving = false
                                        return@launch
                                    }
                                }

                                // 5. Fetch set to get block IDs
                                val fetchedSet = repository.getSetById(newSetId)
                                if (fetchedSet == null) {
                                    errorMsg = "Ошибка загрузки воркаута"
                                    isSaving = false
                                    return@launch
                                }
                                val blockIds = fetchedSet.setBlocks
                                    .sortedBy { it.order }
                                    .map { it.id }

                                // 6. Add entries per block
                                blocksToSave.forEachIndexed { blockIdx, b ->
                                    val blockId = blockIds.getOrNull(blockIdx) ?: return@forEachIndexed
                                    for (entry in b.entries) {
                                        repository.addEntry(
                                            newSetId,
                                            blockId,
                                            AddExerciseEntryRequest(
                                                exerciseId = entry.exerciseId,
                                                exerciseTypeId = entry.exerciseTypeId,
                                                reps = entry.reps,
                                                durationSeconds = null,
                                                distanceMeters = null,
                                                weightKg = null,
                                                speedKmh = null,
                                                restAfterCurrentEntrySeconds = 60,
                                                intervals = emptyList()
                                            )
                                        )
                                    }
                                }

                                isSaving = false
                                onCreated(newSetId)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = if (canSave) Color(0xFF12160A) else colors.textHint,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            "Завершить",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = if (canSave) Color(0xFF12160A) else colors.textHint
                        )
                    }
                }
            }
        }
    }

    // ── ExercisePickerScreen overlay ──────────────────────────────────────────
    BackHandler(enabled = showPicker && !showArranger) { showPicker = false }
    AnimatedVisibility(
        visible = showPicker && !showArranger,
        enter = slideInVertically(tween(360)) { it },
        exit = slideOutVertically(tween(300)) { it }
    ) {
        ExercisePickerScreen(
            onBack = { showPicker = false; addToBlockId = null },
            onConfirm = { exercises ->
                val targetId = addToBlockId
                if (targetId != null) {
                    // Add directly to the target block — no arranger needed
                    val newEntries = exercises.map { ex ->
                        DraftEntry(
                            exerciseId = ex.id,
                            exerciseName = ex.name,
                            nameRu = ex.nameRu,
                            gifUrl = ex.gifUrl,
                            exerciseTypeId = ex.exerciseTypes.firstOrNull()?.id ?: ""
                        )
                    }
                    blocks = blocks.map { b ->
                        if (b.id == targetId) b.copy(entries = b.entries + newEntries) else b
                    }
                    showPicker = false
                    addToBlockId = null
                } else {
                    pickerResult = exercises
                    showArranger = true
                }
            }
        )
    }

    // ── BlockArrangerScreen overlay ───────────────────────────────────────────
    BackHandler(enabled = showArranger) { showArranger = false }
    AnimatedVisibility(
        visible = showArranger,
        enter = slideInVertically(tween(360)) { it },
        exit = slideOutVertically(tween(300)) { it }
    ) {
        BlockArrangerScreen(
            exercises = pickerResult,
            onBack = { showArranger = false },
            onSave = { arrangedBlocks ->
                // Convert ArrangerBlock → DraftBlock and replace current blocks
                blocks = arrangedBlocks.map { ab ->
                    DraftBlock(
                        entries = ab.entries.map { ae ->
                            DraftEntry(
                                exerciseId = ae.exercise.id,
                                exerciseName = ae.exercise.name,
                                nameRu = ae.exercise.nameRu,
                                gifUrl = ae.exercise.gifUrl,
                                exerciseTypeId = ae.exercise.exerciseTypes.firstOrNull()?.id ?: ""
                            )
                        },
                        setsCount = ab.rounds,
                        restBetweenSetsSeconds = 90,
                        restAfterBlockSeconds = 120
                    )
                }.filter { it.entries.isNotEmpty() }
                    .ifEmpty { listOf(DraftBlock()) }
                showArranger = false
                showPicker = false
            }
        )
    }
}

// ── Block card ────────────────────────────────────────────────────────────────

@Composable
private fun BlockCard(
    block: DraftBlock,
    blockIndex: Int,
    blockCount: Int,
    simpleMode: Boolean,
    colors: AppColors,
    onSetsCountChange: (Int) -> Unit,
    onRestBetweenChange: (Int) -> Unit,
    onRestAfterChange: (Int) -> Unit,
    onRepsChange: (entryId: String, delta: Int) -> Unit,
    onRemoveEntry: (entryId: String) -> Unit,
    onRemoveBlock: (() -> Unit)?,
    onAddExercise: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Блок ${blockIndex + 1}",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (!simpleMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StepperButton(label = "−", enabled = block.setsCount > 1, onClick = { onSetsCountChange(-1) })
                    Text(
                        "${block.setsCount} ${setsCountLabel(block.setsCount)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onBackground,
                        modifier = Modifier.widthIn(min = 76.dp),
                        textAlign = TextAlign.Center
                    )
                    StepperButton(label = "+", enabled = block.setsCount < 20, onClick = { onSetsCountChange(+1) })
                }
            }
            if (onRemoveBlock != null) {
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onRemoveBlock,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = null,
                        tint = colors.textHint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)

        // Entries
        if (block.entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Нет упражнений", fontSize = 13.sp, color = colors.textHint)
            }
        } else {
            block.entries.forEachIndexed { i, entry ->
                EntryRow(
                    entry = entry,
                    setsCount = block.setsCount,
                    simpleMode = simpleMode,
                    colors = colors,
                    onRepsChange = { delta -> onRepsChange(entry.id, delta) },
                    onRemove = { onRemoveEntry(entry.id) }
                )
                if (i < block.entries.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        color = colors.surfaceVariant.copy(alpha = 0.5f),
                        thickness = 0.5.dp
                    )
                }
            }
        }

        // Add exercise row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAddExercise
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Lime, modifier = Modifier.size(16.dp))
            Text("Добавить упражнение", fontSize = 13.sp, color = Lime, fontWeight = FontWeight.Medium)
        }

        // Rest rows (hidden in simple mode)
        if (!simpleMode) {
            HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)
            RestRow(
                label = "Отдых между кругами",
                seconds = block.restBetweenSetsSeconds,
                step = 15,
                min = 0,
                max = 300,
                colors = colors,
                onChange = onRestBetweenChange
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                color = colors.surfaceVariant.copy(alpha = 0.5f),
                thickness = 0.5.dp
            )
            RestRow(
                label = "Отдых после блока",
                seconds = block.restAfterBlockSeconds,
                step = 30,
                min = 0,
                max = 600,
                colors = colors,
                onChange = onRestAfterChange
            )
        }
    }
}

// ── Entry row ─────────────────────────────────────────────────────────────────

@Composable
private fun EntryRow(
    entry: DraftEntry,
    setsCount: Int,
    simpleMode: Boolean,
    colors: AppColors,
    onRepsChange: (Int) -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // GIF / Letter
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!entry.gifUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(entry.gifUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    (entry.nameRu ?: entry.exerciseName).firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )
            }
        }

        // Name + sets×reps info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.nameRu ?: entry.exerciseName,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (simpleMode) "${entry.reps} повт."
                else "${setsCount}×${entry.reps} повт.",
                fontSize = 12.sp,
                color = colors.textSecondary
            )
        }

        // Reps stepper
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StepperButton("−", enabled = entry.reps > 1) { onRepsChange(-1) }
            Text(
                entry.reps.toString(),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onBackground,
                modifier = Modifier.widthIn(min = 24.dp),
                textAlign = TextAlign.Center
            )
            StepperButton("+", enabled = entry.reps < 100) { onRepsChange(+1) }
        }

        // Remove
        IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.Close, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(14.dp))
        }
    }
}

// ── Rest row ──────────────────────────────────────────────────────────────────

@Composable
private fun RestRow(
    label: String,
    seconds: Int,
    step: Int,
    min: Int,
    max: Int,
    colors: AppColors,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepperButton("−", enabled = seconds > min) { onChange(-step) }
            Text(
                formatRestSeconds(seconds),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onBackground,
                modifier = Modifier.widthIn(min = 68.dp),
                textAlign = TextAlign.Center
            )
            StepperButton("+", enabled = seconds < max) { onChange(+step) }
        }
    }
}

// ── Stepper button ────────────────────────────────────────────────────────────

@Composable
private fun StepperButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.onBackground else colors.textHint
        )
    }
}

// ── Pause transition ──────────────────────────────────────────────────────────

@Composable
private fun PauseTransitionRow(seconds: Int, colors: AppColors) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.surfaceVariant)
        Text(
            "Пауза ${formatRestSeconds(seconds)}",
            fontSize = 11.sp,
            color = colors.textHint,
            fontWeight = FontWeight.Medium
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = colors.surfaceVariant)
    }
}
