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
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PlanContextInfo(val planName: String, val weekNumber: Int, val totalWeeks: Int)

class TrainingSetDetailViewModel(
    private val setRepository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val tokenDataStore: TokenDataStore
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
            if (alreadyVoted) {
                setRepository.unvoteSet(setId)
            } else {
                setRepository.voteSet(setId, isLike)
            }
            loadSet(setId)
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
                tokenDataStore
            ) as T
        }
    }
}
