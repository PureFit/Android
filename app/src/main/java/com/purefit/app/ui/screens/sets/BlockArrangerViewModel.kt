package com.purefit.app.ui.screens.sets

import androidx.lifecycle.ViewModel
import com.purefit.app.data.api.models.ExerciseDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

data class ArrangerEntry(
    val id: String = UUID.randomUUID().toString(),
    val exercise: ExerciseDto
)

data class ArrangerBlock(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rounds: Int = 3,
    val entries: List<ArrangerEntry> = emptyList()
)

class BlockArrangerViewModel : ViewModel() {

    private val _blocks = MutableStateFlow<List<ArrangerBlock>>(emptyList())
    val blocks: StateFlow<List<ArrangerBlock>> = _blocks

    private val _tray = MutableStateFlow<List<ArrangerEntry>>(emptyList())
    val tray: StateFlow<List<ArrangerEntry>> = _tray

    // IDs of tray entries currently selected for tap-to-assign
    private val _traySelectedIds = MutableStateFlow<Set<String>>(emptySet())
    val traySelectedIds: StateFlow<Set<String>> = _traySelectedIds

    fun init(exercises: List<ExerciseDto>) {
        val entries = exercises.map { ArrangerEntry(exercise = it) }
        _tray.value = entries
        _blocks.value = listOf(
            ArrangerBlock(id = UUID.randomUUID().toString(), name = "Разминка", rounds = 1),
            ArrangerBlock(id = UUID.randomUUID().toString(), name = "Блок 1", rounds = 3)
        )
        _traySelectedIds.value = emptySet()
    }

    fun toggleTraySelection(entryId: String) {
        val current = _traySelectedIds.value.toMutableSet()
        if (current.contains(entryId)) current.remove(entryId) else current.add(entryId)
        _traySelectedIds.value = current
    }

    fun clearTraySelection() {
        _traySelectedIds.value = emptySet()
    }

    /** Assign currently selected tray items to a block. If none selected, does nothing. */
    fun assignSelectedToBlock(blockId: String) {
        val selectedIds = _traySelectedIds.value
        if (selectedIds.isEmpty()) return

        val trayList = _tray.value.toMutableList()
        val toMove = trayList.filter { it.id in selectedIds }
        trayList.removeAll { it.id in selectedIds }

        _blocks.value = _blocks.value.map { block ->
            if (block.id == blockId) block.copy(entries = block.entries + toMove)
            else block
        }
        _tray.value = trayList
        _traySelectedIds.value = emptySet()
    }

    /** Return entry from block back to tray */
    fun returnToTray(blockId: String, entryId: String) {
        val entry = _blocks.value
            .firstOrNull { it.id == blockId }
            ?.entries?.firstOrNull { it.id == entryId } ?: return

        _blocks.value = _blocks.value.map { block ->
            if (block.id == blockId)
                block.copy(entries = block.entries.filter { it.id != entryId })
            else block
        }
        _tray.value = _tray.value + entry
    }

    fun changeRounds(blockId: String, delta: Int) {
        _blocks.value = _blocks.value.map { block ->
            if (block.id == blockId)
                block.copy(rounds = (block.rounds + delta).coerceIn(1, 20))
            else block
        }
    }

    fun addBlock() {
        val idx = _blocks.value.size
        _blocks.value = _blocks.value + ArrangerBlock(
            name = "Блок $idx",
            rounds = 3
        )
    }

    fun autoArrange() {
        val allEntries = _tray.value + _blocks.value.flatMap { it.entries }
        if (allEntries.isEmpty()) return

        // Simple rule:
        // cardio + stretch → warmup block (first block)
        // everything else → remaining blocks spread evenly (or all to block 1 if only 2 blocks)
        val warmupCategories = setOf("cardio", "stretching", "yoga", "aerobic")

        val warmupEntries = allEntries.filter {
            it.exercise.category.lowercase() in warmupCategories
        }
        val strengthEntries = allEntries.filter {
            it.exercise.category.lowercase() !in warmupCategories
        }

        val blocks = _blocks.value.toMutableList()
        if (blocks.isEmpty()) return

        // Clear all blocks
        val clearedBlocks = blocks.map { it.copy(entries = emptyList()) }.toMutableList()

        // Assign warmup to first block
        clearedBlocks[0] = clearedBlocks[0].copy(entries = warmupEntries)

        // Distribute strength among remaining blocks (or block index 1 if only 1 non-warmup block)
        if (clearedBlocks.size >= 2 && strengthEntries.isNotEmpty()) {
            val strengthBlocks = clearedBlocks.drop(1)
            val chunkSize = (strengthEntries.size + strengthBlocks.size - 1) / strengthBlocks.size
            val chunks = strengthEntries.chunked(chunkSize.coerceAtLeast(1))
            chunks.forEachIndexed { i, chunk ->
                val blockIdx = i + 1
                if (blockIdx < clearedBlocks.size) {
                    clearedBlocks[blockIdx] = clearedBlocks[blockIdx].copy(entries = chunk)
                }
            }
        } else if (clearedBlocks.size == 1) {
            clearedBlocks[0] = clearedBlocks[0].copy(
                entries = clearedBlocks[0].entries + strengthEntries
            )
        }

        _blocks.value = clearedBlocks
        _tray.value = emptyList()
        _traySelectedIds.value = emptySet()
    }
}
