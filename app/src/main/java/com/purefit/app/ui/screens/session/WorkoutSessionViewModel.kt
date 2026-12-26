package com.purefit.app.ui.screens.session

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.ExerciseEntryDto
import com.purefit.app.data.api.models.ExerciseRecordSummaryDto
import com.purefit.app.data.api.models.SaveExerciseRecordItem
import com.purefit.app.data.api.models.SaveExerciseRecordsRequest
import com.purefit.app.data.api.models.SetBlockDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRecordRepository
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

// ── Interval sub-phase ────────────────────────────────────────────────────────

sealed class IntervalSubPhase {
    data class Prep(
        val secondsLeft: Int,
        val totalSeconds: Int,
        val workSeconds: Int
    ) : IntervalSubPhase()

    data class Work(
        val secondsLeft: Int,
        val totalSeconds: Int,
        val isPaused: Boolean
    ) : IntervalSubPhase()

    data class WorkDone(
        val elapsedSeconds: Int,
        val totalSeconds: Int
    ) : IntervalSubPhase()
}

// ── Completed exercise result ─────────────────────────────────────────────────

data class ExerciseStepResult(
    val exerciseId: String,
    val exerciseName: String,
    val weightKg: Float?,
    val reps: Int?,
    val durationSeconds: Int?
)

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
        val showOverview: Boolean,
        val intervalSubPhase: IntervalSubPhase? = null
    ) : SessionPhase()
    data class Summary(
        val durationSeconds: Int,
        val blocksCompleted: Int,
        val setsCompleted: Int,
        val totalWeightKg: Float,
        val exerciseResults: List<ExerciseStepResult>,
        val recordSummaries: List<ExerciseRecordSummaryDto>
    ) : SessionPhase()
}

// ── ViewModel ─────────────────────────────────────────────────────────────────

class WorkoutSessionViewModel(
    private val setId: String,
    private val planTrainingId: String?,
    private val setRepository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val recordRepository: ExerciseRecordRepository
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

    private val exerciseResults = mutableListOf<ExerciseStepResult>()

    private var elapsedJob: Job? = null
    private var restJob: Job? = null
    private var countdownJob: Job? = null
    private var intervalPrepJob: Job? = null
    private var intervalWorkJob: Job? = null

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

            val entries = set.setBlocks.flatMap { it.exerciseEntries }
            _exerciseNames.value = entries
                .filter { !it.exerciseName.isNullOrBlank() }
                .associate { it.exerciseId to it.exerciseName!! }

            viewModelScope.launch { loadImages(entries.map { it.exerciseId }.distinct()) }

            val existing = sessionRepository.getActiveBySet(setId)
            if (existing != null) {
                sessionId = existing.id
                sessionStartMs = System.currentTimeMillis()
                _phase.value = SessionPhase.ResumePrompt(existing.lastStepIndex)
                return@launch
            }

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
            _phase.value = SessionPhase.Countdown(0)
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
                if (step.entry.durationSeconds != null) {
                    // Timed exercise — start PREP phase first
                    _phase.value = activeState()
                    startElapsedTimer()
                    startIntervalPrepTimer(step.entry.durationSeconds)
                } else {
                    _phase.value = activeState()
                    startElapsedTimer()
                }
            }
            is WorkoutStep.Rest -> {
                intervalPrepJob?.cancel()
                intervalWorkJob?.cancel()
                restSecondsLeft = step.totalSeconds
                _phase.value = activeState()
                startElapsedTimer()
                startRestTimer(step.totalSeconds)
            }
        }
    }

    private fun startIntervalPrepTimer(workSeconds: Int) {
        val prepTotal = 20
        intervalPrepJob?.cancel()
        intervalPrepJob = viewModelScope.launch {
            var secondsLeft = prepTotal
            val base = _phase.value as? SessionPhase.Active ?: return@launch
            _phase.value = base.copy(
                intervalSubPhase = IntervalSubPhase.Prep(secondsLeft, prepTotal, workSeconds)
            )
            while (secondsLeft > 0) {
                delay(1000)
                val current = _phase.value as? SessionPhase.Active ?: break
                if (current.isPaused) break
                secondsLeft--
                _phase.value = current.copy(
                    intervalSubPhase = IntervalSubPhase.Prep(secondsLeft, prepTotal, workSeconds)
                )
            }
            if (secondsLeft == 0) {
                startIntervalWorkTimer(workSeconds, workSeconds)
            }
        }
    }

    private fun startIntervalWorkTimer(secondsLeft: Int, totalSeconds: Int) {
        intervalWorkJob?.cancel()
        intervalWorkJob = viewModelScope.launch {
            var sLeft = secondsLeft
            val base = _phase.value as? SessionPhase.Active ?: return@launch
            _phase.value = base.copy(
                intervalSubPhase = IntervalSubPhase.Work(sLeft, totalSeconds, false)
            )
            while (sLeft > 0) {
                delay(1000)
                val current = _phase.value as? SessionPhase.Active ?: break
                val sub = current.intervalSubPhase as? IntervalSubPhase.Work ?: break
                if (sub.isPaused) break
                sLeft--
                _phase.value = current.copy(
                    intervalSubPhase = IntervalSubPhase.Work(sLeft, totalSeconds, false)
                )
            }
            if (sLeft == 0) {
                val current = _phase.value as? SessionPhase.Active ?: return@launch
                _phase.value = current.copy(
                    intervalSubPhase = IntervalSubPhase.WorkDone(
                        elapsedSeconds = totalSeconds,
                        totalSeconds = totalSeconds
                    )
                )
            }
        }
    }

    fun startIntervalNow() {
        intervalPrepJob?.cancel()
        val current = _phase.value as? SessionPhase.Active ?: return
        val prep = current.intervalSubPhase as? IntervalSubPhase.Prep ?: return
        startIntervalWorkTimer(prep.workSeconds, prep.workSeconds)
    }

    fun pauseInterval() {
        intervalWorkJob?.cancel()
        val current = _phase.value as? SessionPhase.Active ?: return
        val sub = current.intervalSubPhase as? IntervalSubPhase.Work ?: return
        _phase.value = current.copy(intervalSubPhase = sub.copy(isPaused = true))
    }

    fun resumeInterval() {
        val current = _phase.value as? SessionPhase.Active ?: return
        val sub = current.intervalSubPhase as? IntervalSubPhase.Work ?: return
        if (!sub.isPaused) return
        _phase.value = current.copy(intervalSubPhase = sub.copy(isPaused = false))
        startIntervalWorkTimer(sub.secondsLeft, sub.totalSeconds)
    }

    fun nextStep(weightKg: Float? = null, reps: Int? = null, durationSeconds: Int? = null) {
        intervalPrepJob?.cancel()
        intervalWorkJob?.cancel()
        setsCompleted++
        val step = steps.getOrNull(currentStepIndex)
        if (step is WorkoutStep.Exercise) {
            val nextStep = steps.getOrNull(currentStepIndex + 1)
            if (nextStep == null || (nextStep is WorkoutStep.Rest && nextStep.type == RestType.BetweenBlocks) ||
                (nextStep is WorkoutStep.Exercise && nextStep.blockIndex != step.blockIndex)) {
                blocksCompleted++
            }
            // Record the actual performed values
            val name = _exerciseNames.value[step.entry.exerciseId] ?: ""
            exerciseResults.add(ExerciseStepResult(
                exerciseId = step.entry.exerciseId,
                exerciseName = name,
                weightKg = weightKg ?: step.entry.weightKg,
                reps = reps ?: step.entry.reps,
                durationSeconds = durationSeconds ?: step.entry.durationSeconds
            ))
        }
        val nextIndex = currentStepIndex + 1
        sessionId?.let { id ->
            viewModelScope.launch { sessionRepository.saveProgress(id, nextIndex) }
        }
        beginStep(nextIndex)
    }

    fun adjustRest(delta: Int) {
        restSecondsLeft = (restSecondsLeft + delta).coerceAtLeast(0)
        val current = _phase.value as? SessionPhase.Active ?: return
        _phase.value = current.copy(restSecondsLeft = restSecondsLeft)
    }

    /** Save progress and exit — session stays InProgress, user can resume later */
    fun saveAndExit(onDone: () -> Unit) {
        elapsedJob?.cancel()
        restJob?.cancel()
        countdownJob?.cancel()
        intervalPrepJob?.cancel()
        intervalWorkJob?.cancel()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.saveProgress(it, currentStepIndex) }
            onDone()
        }
    }

    /** Complete the workout early — marks session as Completed.
     *  @param feeling optional "как прошло?" answer: "легко" | "в самый раз" | "тяжело"
     */
    fun completeEarly(feeling: String? = null) {
        elapsedJob?.cancel()
        restJob?.cancel()
        intervalPrepJob?.cancel()
        intervalWorkJob?.cancel()
        val actualSeconds = if (sessionStartMs > 0)
            ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt()
        else elapsedSeconds
        val totalWeight = exerciseResults.sumOf { r ->
            ((r.weightKg ?: 0f) * (r.reps ?: 1)).toDouble()
        }.toFloat()
        val results = exerciseResults.toList()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.finishSession(it, feeling) }
            val records = postExerciseRecords(results, sessionId)
            _phase.value = SessionPhase.Summary(
                durationSeconds = actualSeconds,
                blocksCompleted = blocksCompleted,
                setsCompleted = setsCompleted,
                totalWeightKg = totalWeight,
                exerciseResults = results,
                recordSummaries = records
            )
        }
    }

    fun skipRest() {
        restJob?.cancel()
        beginStep(currentStepIndex + 1)
    }

    fun skipCurrentExercise() {
        restJob?.cancel()
        intervalPrepJob?.cancel()
        intervalWorkJob?.cancel()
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
        intervalPrepJob?.cancel()
        intervalWorkJob?.cancel()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.abandonSession(it) }
        }
    }

    // ── Finish ────────────────────────────────────────────────────────────────

    private fun finishWorkout(feeling: String? = null) {
        elapsedJob?.cancel()
        restJob?.cancel()
        val actualSeconds = if (sessionStartMs > 0)
            ((System.currentTimeMillis() - sessionStartMs) / 1000).toInt()
        else elapsedSeconds
        val totalWeight = exerciseResults.sumOf { r ->
            ((r.weightKg ?: 0f) * (r.reps ?: 1)).toDouble()
        }.toFloat()
        val results = exerciseResults.toList()
        viewModelScope.launch {
            sessionId?.let { sessionRepository.finishSession(it, feeling) }
            val records = postExerciseRecords(results, sessionId)
            _phase.value = SessionPhase.Summary(
                durationSeconds = actualSeconds,
                blocksCompleted = blocksCompleted,
                setsCompleted = setsCompleted,
                totalWeightKg = totalWeight,
                exerciseResults = results,
                recordSummaries = records
            )
        }
    }

    private suspend fun postExerciseRecords(
        results: List<ExerciseStepResult>,
        currentSessionId: String?
    ): List<ExerciseRecordSummaryDto> {
        if (results.isEmpty()) return emptyList()
        val items = results.map { r ->
            SaveExerciseRecordItem(
                exerciseId = r.exerciseId,
                weightKg = r.weightKg,
                reps = r.reps,
                durationSeconds = r.durationSeconds
            )
        }
        return recordRepository.saveBatch(
            SaveExerciseRecordsRequest(items, currentSessionId)
        ) ?: emptyList()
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
            showOverview = false,
            intervalSubPhase = null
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
                                    nextLabel = next.exerciseId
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
                SessionRepository(token),
                ExerciseRecordRepository(token)
            ) as T
        }
    }
}
