package com.purefit.app.ui.screens.session

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.ExerciseEntryDto
import com.purefit.app.data.api.models.SetBlockDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ── Step model ────────────────────────────────────────────────────────────────

enum class RestType { BetweenEntries, BetweenSets, BetweenBlocks }

sealed class WorkoutStep {
    data class Exercise(
        val blockIndex: Int,
        val block: SetBlockDto,
        val entryIndex: Int,
        val entry: ExerciseEntryDto,
        val setNumber: Int,
        val totalSets: Int
    ) : WorkoutStep()

    data class Rest(
        val totalSeconds: Int,
        val type: RestType,
        val nextLabel: String
    ) : WorkoutStep()
}

// ── Session phase ─────────────────────────────────────────────────────────────

sealed class SessionPhase {
    object Loading : SessionPhase()
    data class ResumePrompt(val lastStepIndex: Int) : SessionPhase()
    data class Countdown(val seconds: Int) : SessionPhase()
    data class Active(
        val step: WorkoutStep,
        val stepIndex: Int,
        val totalSteps: Int,
        val completedExerciseCount: Int,
        val totalExerciseCount: Int,
        val restSecondsLeft: Int,
        val elapsedSeconds: Int,
        val isPaused: Boolean,
        val showOverview: Boolean
    ) : SessionPhase()
    data class Summary(
        val durationSeconds: Int,
        val blocksCompleted: Int,
        val setsCompleted: Int
    ) : SessionPhase()
}

// ── ViewModel ─────────────────────────────────────────────────────────────────

class WorkoutSessionViewModel(
    private val setId: String,
    private val planTrainingId: String?,
    private val setRepository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository
) : ViewModel() {

    private val _phase = MutableStateFlow<SessionPhase>(SessionPhase.Loading)
    val phase: StateFlow<SessionPhase> = _phase

    private val _exerciseNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val exerciseNames: StateFlow<Map<String, String>> = _exerciseNames

    private val _exerciseImages = MutableStateFlow<Map<String, String>>(emptyMap())
    val exerciseImages: StateFlow<Map<String, String>> = _exerciseImages

    private var trainingSet: TrainingSetDto? = null
    private var steps: List<WorkoutStep> = emptyList()
    private var sessionId: String? = null
    private var currentStepIndex = 0
    private var elapsedSeconds = 0
    private var restSecondsLeft = 0
    private var setsCompleted = 0
    private var blocksCompleted = 0
    private var sessionStartMs = 0L

    private var elapsedJob: Job? = null
    private var restJob: Job? = null
    private var countdownJob: Job? = null

    init {
        loadAndStart()
    }

    // ── Init ──────────────────────────────────────────────────────────────────

    private fun loadAndStart() {
        viewModelScope.launch {
            _phase.value = SessionPhase.Loading
            val set = setRepository.getSetById(setId) ?: return@launch
            trainingSet = set
            steps = buildSteps(set)

            // Names come from the DTO directly — no extra API call needed
            val entries = set.setBlocks.flatMap { it.exerciseEntries }
            _exerciseNames.value = entries
                .filter { !it.exerciseName.isNullOrBlank() }
                .associate { it.exerciseId to it.exerciseName!! }

            // Load GIFs in parallel in the background
            viewModelScope.launch { loadImages(entries.map { it.exerciseId }.distinct()) }

            // Check for an existing InProgress session to resume
            val existing = sessionRepository.getActiveBySet(setId)
            if (existing != null) {
                sessionId = existing.id
                sessionStartMs = System.currentTimeMillis()
                _phase.value = SessionPhase.ResumePrompt(existing.lastStepIndex)
                return@launch
            }

            // Start fresh session on backend
            val session = sessionRepository.startSession(setId, planTrainingId)
            sessionId = session?.id
            sessionStartMs = System.currentTimeMillis()
            startCountdown()
        }
    }

    fun resumeFromStep(stepIndex: Int) {
        currentStepIndex = stepIndex.coerceIn(0, steps.lastIndex)
        startCountdown()
    }

    fun startFresh() {
        viewModelScope.launch {
            // Abandon existing session and start a new one
            sessionId?.let { sessionRepository.abandonSession(it) }
            val session = sessionRepository.startSession(setId, planTrainingId)
            sessionId = session?.id
            sessionStartMs = System.currentTimeMillis()
            startCountdown()
        }
    }

    private suspend fun loadImages(ids: List<String>) {
        val images = mutableMapOf<String, String>()
        coroutineScope {
            ids.map { id ->
                async {
                    val detail = exerciseRepository.getExerciseById(id)
                    detail?.gifUrl?.let { url -> id to url }
                }
            }.forEach { deferred ->
                deferred.await()?.let { (id, url) -> images[id] = url }
            }
        }
        _exerciseImages.value = images
    }

    private fun startCountdown() {
        val targetIndex = currentStepIndex
        countdownJob = viewModelScope.launch {
            for (i in 3 downTo 1) {
                _phase.value = SessionPhase.Countdown(i)
                delay(900)
            }
            _phase.value = SessionPhase.Countdown(0) // "GO!"
            delay(600)
            beginStep(targetIndex)
        }
    }

    // ── Step navigation ───────────────────────────────────────────────────────

    private fun beginStep(index: Int) {
        if (index >= steps.size) {
            finishWorkout()
            return
        }
        currentStepIndex = index
        val step = steps[index]

        when (step) {
            is WorkoutStep.Exercise -> {
                restJob?.cancel()
                _phase.value = activeState()
                startElapsedTimer()
            }
            is WorkoutStep.Rest -> {
                restSecondsLeft = step.totalSeconds
                _phase.value = activeState()
                startElapsedTimer()
                startRestTimer(step.totalSeconds)
            }
        }
    }

    fun nextStep() {
        setsCompleted++
        val step = steps.getOrNull(currentStepIndex)
        if (step is WorkoutStep.Exercise) {
            val nextStep = steps.getOrNull(currentStepIndex + 1)
            if (nextStep == null || (nextStep is WorkoutStep.Rest && nextStep.type == RestType.BetweenBlocks) ||
                (nextStep is WorkoutStep.Exercise && nextStep.blockIndex != step.blockIndex)) {
                blocksCompleted++
            }
        }
        val nextIndex = currentStepIndex + 1
        // Persist progress in the background
        sessionId?.let { id ->
            viewModelScope.launch { sessionRepository.saveProgress(id, nextIndex) }
        }
        beginStep(nextIndex)
    }

    /** Save progress and exit — session stays InProgress, user can resume later */
    fun saveAndExit(onDone: () -> Unit) {
        elapsedJob?.cancel()
        restJob?.cancel()
        countdownJob?.cancel()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.saveProgress(it, currentStepIndex) }
            onDone()
        }
    }

    /** Complete the workout early — marks session as Completed */
    fun completeEarly() {
        elapsedJob?.cancel()
        restJob?.cancel()
        val actualSeconds = if (sessionStartMs > 0)
            ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt()
        else elapsedSeconds
        val snapshot = SessionPhase.Summary(
            durationSeconds = actualSeconds,
            blocksCompleted = blocksCompleted,
            setsCompleted = setsCompleted
        )
        viewModelScope.launch {
            sessionId?.let { sessionRepository.finishSession(it) }
            _phase.value = snapshot
        }
    }

    fun skipRest() {
        restJob?.cancel()
        beginStep(currentStepIndex + 1)
    }

    fun skipCurrentExercise() {
        restJob?.cancel()
        setsCompleted++
        val step = steps.getOrNull(currentStepIndex)
        if (step is WorkoutStep.Exercise) {
            val nextStep = steps.getOrNull(currentStepIndex + 1)
            if (nextStep == null || (nextStep is WorkoutStep.Rest && nextStep.type == RestType.BetweenBlocks) ||
                (nextStep is WorkoutStep.Exercise && nextStep.blockIndex != step.blockIndex)) {
                blocksCompleted++
            }
        }
        beginStep(currentStepIndex + 1)
    }

    // ── Pause ─────────────────────────────────────────────────────────────────

    fun pause() {
        elapsedJob?.cancel()
        restJob?.cancel()
        val current = _phase.value
        if (current is SessionPhase.Active) {
            _phase.value = current.copy(isPaused = true)
        }
    }

    fun resume() {
        val current = _phase.value as? SessionPhase.Active ?: return
        _phase.value = current.copy(isPaused = false)
        startElapsedTimer()
        val step = steps.getOrNull(currentStepIndex)
        if (step is WorkoutStep.Rest && restSecondsLeft > 0) {
            startRestTimer(restSecondsLeft)
        }
    }

    // ── Overview ──────────────────────────────────────────────────────────────

    fun toggleOverview() {
        val current = _phase.value as? SessionPhase.Active ?: return
        _phase.value = current.copy(showOverview = !current.showOverview)
    }

    // ── Abandon ───────────────────────────────────────────────────────────────

    fun abandon() {
        elapsedJob?.cancel()
        restJob?.cancel()
        countdownJob?.cancel()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.abandonSession(it) }
        }
    }

    // ── Finish ────────────────────────────────────────────────────────────────

    private fun finishWorkout() {
        elapsedJob?.cancel()
        restJob?.cancel()
        val actualSeconds = if (sessionStartMs > 0)
            ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt()
        else elapsedSeconds
        val snapshot = SessionPhase.Summary(
            durationSeconds = actualSeconds,
            blocksCompleted = blocksCompleted,
            setsCompleted = setsCompleted
        )
        viewModelScope.launch {
            sessionId?.let { sessionRepository.finishSession(it) }
            _phase.value = snapshot
        }
    }

    // ── Timers ────────────────────────────────────────────────────────────────

    private fun startElapsedTimer() {
        elapsedJob?.cancel()
        elapsedJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val current = _phase.value as? SessionPhase.Active ?: break
                if (current.isPaused) break
                elapsedSeconds++
                _phase.value = current.copy(elapsedSeconds = elapsedSeconds)
            }
        }
    }

    private fun startRestTimer(seconds: Int) {
        restJob?.cancel()
        restSecondsLeft = seconds
        restJob = viewModelScope.launch {
            while (restSecondsLeft > 0) {
                delay(1000)
                val current = _phase.value as? SessionPhase.Active ?: break
                if (current.isPaused) break
                restSecondsLeft--
                _phase.value = current.copy(restSecondsLeft = restSecondsLeft)
            }
            if (restSecondsLeft == 0) {
                beginStep(currentStepIndex + 1)
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun activeState(): SessionPhase.Active {
        val totalExerciseSteps = steps.count { it is WorkoutStep.Exercise }
        val completedExerciseSteps = steps.take(currentStepIndex).count { it is WorkoutStep.Exercise }
        return SessionPhase.Active(
            step = steps[currentStepIndex],
            stepIndex = currentStepIndex,
            totalSteps = steps.size,
            completedExerciseCount = completedExerciseSteps,
            totalExerciseCount = totalExerciseSteps,
            restSecondsLeft = restSecondsLeft,
            elapsedSeconds = elapsedSeconds,
            isPaused = false,
            showOverview = false
        )
    }

    fun getTrainingSet(): TrainingSetDto? = trainingSet
    fun getAllSteps(): List<WorkoutStep> = steps

    // ── Step builder ──────────────────────────────────────────────────────────

    companion object {
        fun buildSteps(set: TrainingSetDto): List<WorkoutStep> {
            val steps = mutableListOf<WorkoutStep>()
            val blocks = set.setBlocks.sortedBy { it.order }

            blocks.forEachIndexed { blockIdx, block ->
                val entries = block.exerciseEntries.sortedBy { it.order }
                val isLastBlock = blockIdx == blocks.lastIndex

                repeat(block.setsCount) { setIdx ->
                    val isLastSet = setIdx == block.setsCount - 1

                    entries.forEachIndexed { entryIdx, entry ->
                        steps.add(WorkoutStep.Exercise(
                            blockIndex = blockIdx,
                            block = block,
                            entryIndex = entryIdx,
                            entry = entry,
                            setNumber = setIdx + 1,
                            totalSets = block.setsCount
                        ))
                        val isLastEntry = entryIdx == entries.lastIndex

                        when {
                            !isLastEntry && entry.restAfterCurrentEntrySeconds > 0 -> {
                                val next = entries[entryIdx + 1]
                                steps.add(WorkoutStep.Rest(
                                    totalSeconds = entry.restAfterCurrentEntrySeconds,
                                    type = RestType.BetweenEntries,
                                    nextLabel = next.exerciseId // resolved in UI via exerciseNames
                                ))
                            }
                            isLastEntry && !isLastSet && block.restBetweenSetsSeconds > 0 -> {
                                steps.add(WorkoutStep.Rest(
                                    totalSeconds = block.restBetweenSetsSeconds,
                                    type = RestType.BetweenSets,
                                    nextLabel = "Set ${setIdx + 2}"
                                ))
                            }
                            isLastEntry && isLastSet && !isLastBlock && block.restAfterBlockSeconds > 0 -> {
                                val nextBlock = blocks[blockIdx + 1]
                                steps.add(WorkoutStep.Rest(
                                    totalSeconds = block.restAfterBlockSeconds,
                                    type = RestType.BetweenBlocks,
                                    nextLabel = nextBlock.name ?: "Block ${blockIdx + 2}"
                                ))
                            }
                        }
                    }
                }
            }
            return steps
        }
    }

    class Factory(
        private val setId: String,
        private val planTrainingId: String?,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val token = TokenDataStore(context)
            return WorkoutSessionViewModel(
                setId, planTrainingId,
                TrainingSetRepository(token),
                ExerciseRepository(token),
                SessionRepository(token)
            ) as T
        }
    }
}
