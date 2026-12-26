package com.purefit.app.ui.screens.sets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.*
import com.purefit.app.data.api.models.UpdateTrainingSetRequest
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.data.repository.WorkoutLoadRepository
import android.util.Log
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlanContextInfo(val planName: String, val weekNumber: Int, val totalWeeks: Int)

class TrainingSetDetailViewModel(
    private val setRepository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val tokenDataStore: TokenDataStore,
    private val workoutLoadRepository: WorkoutLoadRepository
) : ViewModel() {

    private val _set = MutableStateFlow<TrainingSetDto?>(null)
    val set: StateFlow<TrainingSetDto?> = _set

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _exerciseNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val exerciseNames: StateFlow<Map<String, String>> = _exerciseNames

    private val _exerciseImages = MutableStateFlow<Map<String, String>>(emptyMap())
    val exerciseImages: StateFlow<Map<String, String>> = _exerciseImages

    private val _exerciseDetailsMap = MutableStateFlow<Map<String, ExerciseDetailsDto>>(emptyMap())
    val exerciseDetailsMap: StateFlow<Map<String, ExerciseDetailsDto>> = _exerciseDetailsMap

    private val _musclesByExercise = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val musclesByExercise: StateFlow<Map<String, List<String>>> = _musclesByExercise

    private val _bodyPartsByExercise = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val bodyPartsByExercise: StateFlow<Map<String, List<String>>> = _bodyPartsByExercise

    private val _firstExerciseImageUrl = MutableStateFlow<String?>(null)
    val firstExerciseImageUrl: StateFlow<String?> = _firstExerciseImageUrl

    private val _muscleSvg = MutableStateFlow<String?>(null)
    val muscleSvg: StateFlow<String?> = _muscleSvg

    private val _muscleSvgLoading = MutableStateFlow(false)
    val muscleSvgLoading: StateFlow<Boolean> = _muscleSvgLoading

    // Client-side computed percentages (0–100) used when server returns null/empty.
    private val _clientMusclePercentages = MutableStateFlow<Map<String, Float>>(emptyMap())
    val clientMusclePercentages: StateFlow<Map<String, Float>> = _clientMusclePercentages

    private val _pickerResults = MutableStateFlow<List<ExerciseDto>>(emptyList())
    val pickerResults: StateFlow<List<ExerciseDto>> = _pickerResults

    private val _pickerLoading = MutableStateFlow(false)
    val pickerLoading: StateFlow<Boolean> = _pickerLoading

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId

    private val _hasActiveSession = MutableStateFlow(false)
    val hasActiveSession: StateFlow<Boolean> = _hasActiveSession

    private val _planContext = MutableStateFlow<PlanContextInfo?>(null)
    val planContext: StateFlow<PlanContextInfo?> = _planContext

    private val _isSaved = MutableStateFlow(false)
    val isSaved: StateFlow<Boolean> = _isSaved

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving

    // ── AI Workout Load ───────────────────────────────────────────────────────

    /** "calculating" | "done" | "failed" | "stale" (edit in progress, old result faded) */
    private val _loadStatus = MutableStateFlow("calculating")
    val loadStatus: StateFlow<String> = _loadStatus

    private val _loadResult = MutableStateFlow<WorkoutLoadDto?>(null)
    val loadResult: StateFlow<WorkoutLoadDto?> = _loadResult

    private var loadPollingJob: Job? = null
    private var currentSetId: String? = null

    fun loadPlanContext(planTrainingId: String) {
        viewModelScope.launch {
            val plan = PlanRepository(tokenDataStore).getPlan() ?: return@launch
            val week = plan.weeks.find { w -> w.planTrainings.any { it.id == planTrainingId } } ?: return@launch
            _planContext.value = PlanContextInfo(
                planName = plan.name ?: "",
                weekNumber = week.weekNumber,
                totalWeeks = plan.weeksDuration
            )
        }
    }

    init {
        viewModelScope.launch {
            _currentUserId.value = tokenDataStore.getUserId()
        }
    }

    fun loadSet(setId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            val result = setRepository.getSetById(setId)
            _set.value = result
            _isLoading.value = false
            result?.let {
                resolveExerciseDetails(it)
                it.musclePercentages?.takeIf { m -> m.isNotEmpty() }?.let { m ->
                    loadMuscleSvg(m)
                }
            }
            checkActiveSession(setId)
        }
        startLoadPolling(setId)
    }

    private fun startLoadPolling(setId: String, expectNewResult: Boolean = false) {
        currentSetId = setId
        loadPollingJob?.cancel()
        // Snapshot the current result timestamp so we can detect when a newer result arrives.
        val knownCalculatedAt = _loadResult.value?.calculatedAt
        loadPollingJob = viewModelScope.launch {
            var sawCalculating = false
            val startTime = System.currentTimeMillis()
            while (true) {
                val elapsedMs = System.currentTimeMillis() - startTime

                // After 60s of "calculating" — switch to slow mode, keep polling in background
                if (elapsedMs > 60_000 && _loadStatus.value == "calculating") {
                    _loadStatus.value = "slow"
                }

                val dto = workoutLoadRepository.getLoad(setId)
                if (dto != null) {
                    val isStale = _loadStatus.value == "stale"
                    // A result is "new" if it has a different (newer) calculatedAt than what we
                    // knew before polling started. This unblocks the stale case where the backend
                    // never shows "calculating" because the old result still exists in the DB.
                    val isNewResult = dto.calculatedAt != null && dto.calculatedAt != knownCalculatedAt
                    if (isStale) {
                        when (dto.status) {
                            "calculating" -> {
                                sawCalculating = true
                            }
                            "done", "failed" -> {
                                if (!expectNewResult || sawCalculating || isNewResult) {
                                    _loadResult.value = dto
                                    _loadStatus.value = dto.status
                                    break
                                }
                            }
                        }
                    } else {
                        if (dto.status == "done" || dto.status == "failed") {
                            _loadResult.value = dto
                            _loadStatus.value = dto.status
                            break
                        }
                    }
                }

                // After 20s without result, trigger a retry once
                if (elapsedMs in 20_000..22_000 && !sawCalculating) {
                    workoutLoadRepository.triggerLoad(setId)
                }

                delay(3000)
            }
        }
    }

    fun retryLoad() {
        val setId = currentSetId ?: return
        _loadStatus.value = "calculating"
        viewModelScope.launch {
            workoutLoadRepository.triggerLoad(setId)
        }
        startLoadPolling(setId, expectNewResult = true)
    }

    /** Call when user exits edit mode — triggers recalculation on server and re-polls. */
    fun onEditModeExited(setId: String) {
        _loadStatus.value = "stale"
        viewModelScope.launch {
            workoutLoadRepository.triggerLoad(setId) // POST /api/workout-load/{id}/recalculate
        }
        startLoadPolling(setId, expectNewResult = true)
    }

    override fun onCleared() {
        super.onCleared()
        loadPollingJob?.cancel()
    }

    fun checkActiveSession(setId: String) {
        viewModelScope.launch {
            val active = sessionRepository.getActiveBySet(setId)
            _hasActiveSession.value = active != null
        }
    }

    private fun resolveExerciseDetails(set: TrainingSetDto) {
        val orderedIds = set.setBlocks.sortedBy { it.order }
            .flatMap { it.exerciseEntries.sortedBy { it.order }.map { e -> e.exerciseId } }

        // Names and images already arrive in the set response — no extra API calls needed
        val names = mutableMapOf<String, String>()
        val images = mutableMapOf<String, String>()
        set.setBlocks.forEach { block ->
            block.exerciseEntries.forEach { entry ->
                Log.d("IMAGES", "entry ${entry.exerciseName}: exerciseImageUrl=${entry.exerciseImageUrl}")
                entry.exerciseName?.let { names[entry.exerciseId] = it }
                entry.exerciseImageUrl?.takeIf { it.isNotBlank() }?.let { images[entry.exerciseId] = it }
            }
        }
        Log.d("IMAGES", "images from set response: $images")
        _exerciseNames.value = names
        _exerciseImages.value = images
        if (set.imageUrl.isNullOrBlank()) {
            _firstExerciseImageUrl.value = orderedIds.firstNotNullOfOrNull { images[it] }
        }

        // Load full exercise details (muscles/bodyParts for edit sheet; gifUrl as image fallback)
        val ids = orderedIds.distinct()
        viewModelScope.launch {
            val muscles = mutableMapOf<String, List<String>>()
            val bodyParts = mutableMapOf<String, List<String>>()
            val detailsMap = mutableMapOf<String, ExerciseDetailsDto>()
            ids.forEach { id ->
                val details = exerciseRepository.getExerciseById(id)
                Log.d("IMAGES", "getExerciseById($id) -> gifUrl=${details?.gifUrl}, imageUrl=${details?.imageUrl}")
                details?.let { d ->
                    muscles[id] = d.primaryMuscles
                    bodyParts[id] = d.bodyParts
                    detailsMap[id] = d
                    // Always prefer gifUrl — .jpg imageUrl may not render via Coil
                    val url = d.gifUrl?.takeIf { it.isNotBlank() }
                        ?: d.imageUrl?.takeIf { it.isNotBlank() }
                    if (url != null) images[id] = url
                }
            }
            Log.d("IMAGES", "images after fallback: $images")
            _musclesByExercise.value = muscles
            _bodyPartsByExercise.value = bodyParts
            _exerciseDetailsMap.value = detailsMap
            _exerciseImages.value = images.toMap()
            // Update exercise names with localized versions from exercise details
            val updatedNames = names.toMutableMap()
            detailsMap.forEach { (id, d) ->
                updatedNames[id] = com.purefit.app.util.displayExerciseName(d.name, d.nameRu)
            }
            _exerciseNames.value = updatedNames
            // Compute client-side percentages; use as SVG fallback if server returned nothing
            val computed = computeMusclePercentages(set, detailsMap)
            _clientMusclePercentages.value = computed
            if (set.musclePercentages.isNullOrEmpty() && computed.isNotEmpty()) {
                loadMuscleSvg(computed)
            }
        }
    }

    /**
     * Client-side muscle percentage computation — mirrors MuscleCalculatorService.cs.
     * Used when the server returns null/empty percentages (e.g., old cardio records with time-only).
     * Returns map of muscleName (en lowercase) → 0–100 percentage.
     * NOTE: for DistanceBased exercises without distance, estimates distance via referenceSpeedKmh.
     */
    private fun computeMusclePercentages(
        set: TrainingSetDto,
        detailsMap: Map<String, ExerciseDetailsDto>
    ): Map<String, Float> {
        val muscleLoad = mutableMapOf<String, Float>()
        for (block in set.setBlocks) {
            val rounds = block.setsCount
            for (entry in block.exerciseEntries) {
                val details = detailsMap[entry.exerciseId] ?: continue
                if (details.primaryMuscles.isEmpty() && details.secondaryMuscles.isEmpty()) continue
                val type = details.exerciseTypes.firstOrNull() ?: continue
                val baseVolume = if (entry.intervals.isNotEmpty()) {
                    entry.intervals.sumOf { iv ->
                        calcSingleVolume(type, iv.reps, iv.durationSeconds, iv.distanceMeters, iv.weightKg).toDouble()
                    }.toFloat()
                } else {
                    calcSingleVolume(type, entry.reps, entry.durationSeconds, entry.distanceMeters, entry.weightKg)
                }
                if (baseVolume <= 0f) continue
                val totalVolume = baseVolume * rounds
                for (m in details.primaryMuscles) muscleLoad[m] = (muscleLoad[m] ?: 0f) + totalVolume
                for (m in details.secondaryMuscles) muscleLoad[m] = (muscleLoad[m] ?: 0f) + totalVolume * 0.4f
            }
        }
        val total = muscleLoad.values.sum()
        if (total <= 0f) return emptyMap()
        return muscleLoad.mapValues { it.value / total * 100f }
    }

    private fun calcSingleVolume(
        type: ExerciseTypeDto,
        reps: Int?,
        durationSec: Int?,
        distMeters: Float?,
        weightKg: Float?
    ): Float {
        return when (type.measureCategory) {
            "RepsBased" -> {
                reps ?: return 0f
                val w = (weightKg ?: 0f).let { if (it > 0f) it else 1f }
                reps.toFloat() * w * type.coefficient
            }
            "DistanceBased" -> {
                val distKm = when {
                    distMeters != null && distMeters > 0f -> distMeters / 1000f
                    durationSec != null && durationSec > 0 && type.referenceSpeedKmh != null ->
                        // Proxy: estimate distance from reference speed and time
                        durationSec / 3600f * type.referenceSpeedKmh
                    durationSec != null && durationSec > 0 -> durationSec / 60f * 0.1f
                    else -> return 0f
                }
                distKm * type.coefficient
            }
            "DurationOnly" -> {
                durationSec ?: return 0f
                when {
                    type.referenceSpeedKmh != null -> (durationSec / 3600f * type.referenceSpeedKmh) * type.coefficient
                    type.averageRepsPerMinute != null -> (durationSec * type.averageRepsPerMinute / 60f) * type.coefficient
                    else -> (durationSec / 60f) * type.coefficient
                }
            }
            else -> 0f
        }
    }

    private fun loadMuscleSvg(percentages: Map<String, Float>) {
        viewModelScope.launch {
            _muscleSvgLoading.value = true
            _muscleSvg.value = exerciseRepository.getMuscleSvgByPercentages(percentages)
            _muscleSvgLoading.value = false
        }
    }

    fun searchExercises(query: String) {
        viewModelScope.launch {
            _pickerLoading.value = true
            val result = exerciseRepository.getExercises(keywords = query.takeIf { it.isNotBlank() }, pageSize = 20)
            _pickerResults.value = result?.items ?: emptyList()
            _pickerLoading.value = false
        }
    }

    fun updateSet(
        setId: String,
        name: String,
        description: String?,
        imageUrl: String?,
        setAccessType: String,
        trainingType: String?,
        bodyPartFocus: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            setRepository.updateSet(
                setId,
                UpdateTrainingSetRequest(
                    name = name,
                    description = description,
                    imageUrl = imageUrl,
                    setAccessType = setAccessType,
                    trainingType = trainingType,
                    bodyPartFocus = bodyPartFocus
                )
            )
            loadSet(setId)
            onDone()
        }
    }

    fun addBlock(setId: String, name: String?, setsCount: Int, restBetweenSets: Int, restAfterBlock: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            setRepository.addBlock(
                setId, AddBlockRequest(
                    name = name?.takeIf { it.isNotBlank() },
                    setsCount = setsCount,
                    restBetweenSetsSeconds = restBetweenSets,
                    restAfterBlockSeconds = restAfterBlock
                )
            )
            loadSet(setId)
            onDone()
        }
    }

    fun updateBlock(setId: String, blockId: String, name: String?, setsCount: Int, restBetweenSets: Int, restAfterBlock: Int, onDone: () -> Unit) {
        viewModelScope.launch {
            setRepository.updateBlock(
                setId, blockId, UpdateBlockRequest(
                    name = name,
                    setsCount = setsCount,
                    restBetweenSetsSeconds = restBetweenSets,
                    restAfterBlockSeconds = restAfterBlock
                )
            )
            loadSet(setId)
            onDone()
        }
    }

    fun deleteBlock(setId: String, blockId: String) {
        viewModelScope.launch {
            setRepository.deleteBlock(setId, blockId)
            loadSet(setId)
        }
    }

    fun reorderBlocks(setId: String, blockIds: List<String>) {
        viewModelScope.launch {
            blockIds.forEachIndexed { index, blockId ->
                setRepository.updateBlock(setId, blockId, UpdateBlockRequest(order = index + 1))
            }
            loadSet(setId)
        }
    }

    fun addEntry(
        setId: String,
        blockId: String,
        exerciseId: String,
        exerciseTypeId: String,
        reps: Int?,
        durationSeconds: Int?,
        distanceMeters: Float?,
        weightKg: Float?,
        speedKmh: Float?,
        rest: Int,
        intensity: Int? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            setRepository.addEntry(
                setId = setId,
                blockId = blockId,
                request = AddExerciseEntryRequest(
                    exerciseId = exerciseId,
                    exerciseTypeId = exerciseTypeId,
                    reps = reps,
                    durationSeconds = durationSeconds,
                    distanceMeters = distanceMeters,
                    weightKg = weightKg,
                    speedKmh = speedKmh,
                    intensity = intensity,
                    restAfterCurrentEntrySeconds = rest
                )
            )
            loadSet(setId)
            onDone()
        }
    }

    fun updateEntry(
        setId: String,
        blockId: String,
        entryId: String,
        reps: Int?,
        durationSeconds: Int?,
        distanceMeters: Float?,
        weightKg: Float?,
        speedKmh: Float?,
        rest: Int,
        intervals: List<IntervalRequest>? = null,
        intensity: Int? = null,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            setRepository.updateEntry(
                setId, blockId, entryId,
                UpdateEntryRequest(
                    reps = reps,
                    durationSeconds = durationSeconds,
                    distanceMeters = distanceMeters,
                    weightKg = weightKg,
                    speedKmh = speedKmh,
                    intensity = intensity,
                    restAfterCurrentEntrySeconds = rest,
                    intervals = intervals
                )
            )
            loadSet(setId)
            onDone()
        }
    }

    fun reorderEntries(setId: String, blockId: String, entryIds: List<String>) {
        viewModelScope.launch {
            entryIds.forEachIndexed { index, entryId ->
                setRepository.updateEntry(
                    setId, blockId, entryId,
                    UpdateEntryRequest(order = index + 1)
                )
            }
            loadSet(setId)
        }
    }

    fun deleteEntry(setId: String, blockId: String, entryId: String) {
        viewModelScope.launch {
            setRepository.deleteEntry(setId, blockId, entryId)
            loadSet(setId)
        }
    }

    fun voteSet(setId: String, isLike: Boolean) {
        viewModelScope.launch {
            val current = _set.value ?: return@launch
            val alreadyVoted = current.userVote == if (isLike) "Like" else "Dislike"
            val newVote = if (alreadyVoted) null else if (isLike) "Like" else "Dislike"
            // Optimistic update
            _set.value = current.copy(
                userVote = newVote,
                likesCount = when {
                    isLike && !alreadyVoted -> current.likesCount + 1
                    isLike && alreadyVoted  -> (current.likesCount - 1).coerceAtLeast(0)
                    !isLike && current.userVote == "Like" -> (current.likesCount - 1).coerceAtLeast(0)
                    else -> current.likesCount
                },
                dislikesCount = when {
                    !isLike && !alreadyVoted -> current.dislikesCount + 1
                    !isLike && alreadyVoted  -> (current.dislikesCount - 1).coerceAtLeast(0)
                    isLike && current.userVote == "Dislike" -> (current.dislikesCount - 1).coerceAtLeast(0)
                    else -> current.dislikesCount
                }
            )
            val success = if (alreadyVoted) setRepository.unvoteSet(setId)
                          else setRepository.voteSet(setId, isLike)
            if (!success) _set.value = current  // revert on failure
        }
    }

    fun forkSet(setId: String) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val forked = setRepository.forkSet(setId)
            _isSaving.value = false
            if (forked != null) _isSaved.value = true
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return TrainingSetDetailViewModel(
                TrainingSetRepository(tokenDataStore),
                ExerciseRepository(tokenDataStore),
                SessionRepository(tokenDataStore),
                tokenDataStore,
                WorkoutLoadRepository(tokenDataStore)
            ) as T
        }
    }
}
