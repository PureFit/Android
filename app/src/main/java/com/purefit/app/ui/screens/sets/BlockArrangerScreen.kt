package com.purefit.app.ui.screens.sets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlin.math.roundToInt

// Shared drag state across the screen
private data class DragState(
    val entryId: String,
    val exerciseId: String,
    val gifUrl: String?,
    val name: String,
    val offset: Offset,
    val draggedFromTray: Boolean,
    val sourceBlockId: String? = null
)

@Composable
fun BlockArrangerScreen(
    exercises: List<ExerciseDto>,
    onBack: () -> Unit,
    onSave: (blocks: List<ArrangerBlock>) -> Unit
) {
    val colors = LocalAppColors.current
    val viewModel: BlockArrangerViewModel = viewModel()

    val initialized = remember { mutableStateOf(false) }
    if (!initialized.value) {
        viewModel.init(exercises)
        initialized.value = true
    }

    val blocks by viewModel.blocks.collectAsState()
    val tray by viewModel.tray.collectAsState()
    val traySelectedIds by viewModel.traySelectedIds.collectAsState()
    val trayEmpty = tray.isEmpty()

    // Drag state
    var dragState by remember { mutableStateOf<DragState?>(null) }

    // Block bounding rects for drop detection: blockId -> Rect in window coords
    val blockRects = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }
    var addBlockRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }

    // Active drop target — must be derivedStateOf so stale lambdas inside
    // pointerInput read the latest value via the State object reference.
    val hoverBlockId by remember {
        derivedStateOf {
            dragState?.let { ds ->
                val pt = ds.offset
                blockRects.entries.firstOrNull { (_, rect) -> rect.contains(pt) }?.key
                    ?: if (addBlockRect?.contains(pt) == true) "__add__" else null
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {

        Column(modifier = Modifier.fillMaxSize()) {

            // ── Top bar ───────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Default.ArrowBack, contentDescription = null, tint = colors.onBackground)
                }
                Text(
                    "Разложить по блокам",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f)
                )
                // Auto-arrange button
                IconButton(
                    onClick = { viewModel.autoArrange() },
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "Разложить за меня", tint = Lime)
                }
            }

            // ── Blocks list ───────────────────────────────────────────────────
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = if (trayEmpty) 100.dp else 200.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(blocks, key = { it.id }) { block ->
                    val isHovered = hoverBlockId == block.id
                    val hasSelected = traySelectedIds.isNotEmpty()
                    BlockCard(
                        block = block,
                        isHovered = isHovered,
                        hasSelectedItems = hasSelected,
                        colors = colors,
                        onBlockRect = { rect -> blockRects[block.id] = rect },
                        onRoundsChange = { delta -> viewModel.changeRounds(block.id, delta) },
                        onReturnEntry = { entryId -> viewModel.returnToTray(block.id, entryId) },
                        onTap = {
                            if (hasSelected) viewModel.assignSelectedToBlock(block.id)
                        }
                    )
                }

                // + New block
                item(key = "add_block") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.card)
                            .border(
                                width = if (hoverBlockId == "__add__") 2.dp else 1.5.dp,
                                color = if (hoverBlockId == "__add__") Lime else colors.surfaceVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { viewModel.addBlock() }
                            .onGloballyPositioned { coords ->
                                addBlockRect = coords.boundsInWindow()
                            }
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
                            Text(
                                "+ Новый блок",
                                fontSize = 14.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // ── Bottom tray ───────────────────────────────────────────────────────
        if (!trayEmpty) {
            TrayPanel(
                tray = tray,
                traySelectedIds = traySelectedIds,
                colors = colors,
                modifier = Modifier.align(Alignment.BottomCenter),
                onToggleSelect = { viewModel.toggleTraySelection(it) },
                onDragStart = { entry, offset ->
                    // If the dragged entry is selected, drag all selected; otherwise drag just it
                    dragState = DragState(
                        entryId = entry.id,
                        exerciseId = entry.exercise.id,
                        gifUrl = entry.exercise.gifUrl,
                        name = entry.exercise.nameRu ?: entry.exercise.name,
                        offset = offset,
                        draggedFromTray = true
                    )
                    if (!traySelectedIds.contains(entry.id)) {
                        viewModel.toggleTraySelection(entry.id)
                    }
                },
                onDragUpdate = { delta ->
                    dragState = dragState?.copy(offset = dragState!!.offset + delta)
                },
                onDragEnd = {
                    val ds = dragState
                    if (ds != null) {
                        val targetBlockId = hoverBlockId
                        if (targetBlockId != null && targetBlockId != "__add__") {
                            viewModel.assignSelectedToBlock(targetBlockId)
                        } else if (targetBlockId == "__add__") {
                            viewModel.addBlock()
                            // Assign to the new last block
                            val newBlockId = viewModel.blocks.value.lastOrNull()?.id
                            if (newBlockId != null) {
                                viewModel.assignSelectedToBlock(newBlockId)
                            }
                        } else {
                            // Drop outside — keep in tray, clear selection
                            viewModel.clearTraySelection()
                        }
                    }
                    dragState = null
                }
            )
        }

        // ── Save button (shown when tray empty) ───────────────────────────────
        if (trayEmpty) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.background.copy(0.97f), colors.background)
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
                        .background(Lime)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSave(blocks) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Сохранить тренировку",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = Color(0xFF12160A)
                    )
                }
            }
        }

        // ── Floating drag ghost ───────────────────────────────────────────────
        dragState?.let { ds ->
            Box(
                modifier = Modifier
                    .offset { IntOffset(ds.offset.x.roundToInt() - 30, ds.offset.y.roundToInt() - 30) }
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.card.copy(alpha = 0.9f))
                    .border(2.dp, Lime, RoundedCornerShape(12.dp))
                    .zIndex(10f)
                    .graphicsLayer { alpha = 0.85f }
            ) {
                if (!ds.gifUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(ds.gifUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            ds.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}

// ── Block card ────────────────────────────────────────────────────────────────

@Composable
private fun BlockCard(
    block: ArrangerBlock,
    isHovered: Boolean,
    hasSelectedItems: Boolean,
    colors: AppColors,
    onBlockRect: (androidx.compose.ui.geometry.Rect) -> Unit,
    onRoundsChange: (Int) -> Unit,
    onReturnEntry: (String) -> Unit,
    onTap: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isHovered) Lime else colors.surfaceVariant,
        animationSpec = tween(150),
        label = "blockBorder"
    )
    val borderWidth = if (isHovered) 2.dp else 1.dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .onGloballyPositioned { coords -> onBlockRect(coords.boundsInWindow()) }
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                block.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            // Rounds stepper
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ArrangerStepperButton(
                    label = "−",
                    enabled = block.rounds > 1,
                    colors = colors,
                    onClick = { onRoundsChange(-1) }
                )
                Text(
                    text = "${block.rounds} ${roundsLabel(block.rounds)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    modifier = Modifier.widthIn(min = 76.dp),
                    textAlign = TextAlign.Center
                )
                ArrangerStepperButton(
                    label = "+",
                    enabled = block.rounds < 20,
                    colors = colors,
                    onClick = { onRoundsChange(+1) }
                )
            }
        }

        HorizontalDivider(color = colors.surfaceVariant, thickness = 0.5.dp)

        // "Assign here" hint when items are selected
        if (hasSelectedItems && block.entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (isHovered) "Отпустите здесь" else "Нажмите, чтобы добавить",
                    fontSize = 13.sp,
                    color = if (isHovered) Lime else colors.textHint,
                    fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        } else if (block.entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Нет упражнений", fontSize = 13.sp, color = colors.textHint)
            }
        } else {
            // Show hint above entries when dragging
            if (hasSelectedItems) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        if (isHovered) "Отпустите здесь" else "Нажмите, чтобы добавить",
                        fontSize = 12.sp,
                        color = if (isHovered) Lime else colors.textHint
                    )
                }
            }
            block.entries.forEachIndexed { i, entry ->
                ArrangerEntryRow(
                    entry = entry,
                    colors = colors,
                    onReturn = { onReturnEntry(entry.id) }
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
    }
}

@Composable
private fun ArrangerEntryRow(
    entry: ArrangerEntry,
    colors: AppColors,
    onReturn: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val gifUrl = entry.exercise.gifUrl
            if (!gifUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(gifUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    (entry.exercise.nameRu ?: entry.exercise.name).firstOrNull()
                        ?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )
            }
        }
        Text(
            entry.exercise.nameRu ?: entry.exercise.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onReturn, modifier = Modifier.size(28.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Убрать",
                tint = colors.textHint,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun ArrangerStepperButton(
    label: String,
    enabled: Boolean,
    colors: AppColors,
    onClick: () -> Unit
) {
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

private fun roundsLabel(n: Int): String = when {
    n % 10 == 1 && n % 100 != 11 -> "круг"
    n % 10 in 2..4 && n % 100 !in 12..14 -> "круга"
    else -> "кругов"
}

// ── Tray panel ────────────────────────────────────────────────────────────────

@Composable
private fun TrayPanel(
    tray: List<ArrangerEntry>,
    traySelectedIds: Set<String>,
    colors: AppColors,
    modifier: Modifier = Modifier,
    onToggleSelect: (String) -> Unit,
    onDragStart: (ArrangerEntry, Offset) -> Unit,
    onDragUpdate: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, colors.background.copy(alpha = 0.98f))
                )
            )
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        Text(
            "Нераспределённые упражнения",
            fontSize = 12.sp,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(tray, key = { it.id }) { entry ->
                val isSelected = traySelectedIds.contains(entry.id)
                TrayExerciseCell(
                    entry = entry,
                    isSelected = isSelected,
                    colors = colors,
                    onTap = { onToggleSelect(entry.id) },
                    onDragStart = { offset -> onDragStart(entry, offset) },
                    onDragUpdate = onDragUpdate,
                    onDragEnd = onDragEnd
                )
            }
        }

        if (traySelectedIds.isNotEmpty()) {
            Text(
                "Выбрано ${traySelectedIds.size} — нажмите на блок для добавления",
                fontSize = 11.sp,
                color = Lime,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun TrayExerciseCell(
    entry: ArrangerEntry,
    isSelected: Boolean,
    colors: AppColors,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragUpdate: (Offset) -> Unit,
    onDragEnd: () -> Unit
) {
    var cellPosition by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .then(
                if (isSelected) Modifier.border(2.dp, Lime, RoundedCornerShape(12.dp))
                else Modifier
            )
            .onGloballyPositioned { coords ->
                cellPosition = Offset(
                    coords.boundsInWindow().left,
                    coords.boundsInWindow().top
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { localOffset ->
                        val windowOffset = cellPosition + localOffset
                        onDragStart(windowOffset)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                    onDrag = { _, dragAmount ->
                        onDragUpdate(dragAmount)
                    }
                )
            }
    ) {
        val gifUrl = entry.exercise.gifUrl
        if (!gifUrl.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(gifUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    (entry.exercise.nameRu ?: entry.exercise.name).firstOrNull()
                        ?.uppercaseChar()?.toString() ?: "?",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )
            }
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Lime),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = null,
                    tint = Color(0xFF12160A),
                    modifier = Modifier.size(10.dp)
                )
            }
        }

        // Name label at bottom
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(colors.background.copy(alpha = 0.72f))
                .padding(horizontal = 3.dp, vertical = 2.dp)
        ) {
            Text(
                text = entry.exercise.nameRu ?: entry.exercise.name,
                fontSize = 9.sp,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
