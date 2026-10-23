package com.purefit.app.ui.screens.sets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.*
import com.purefit.app.data.api.models.UpdateTrainingSetRequest
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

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
        // Ordered IDs across all blocks (block order → entry order) for image fallback
        val orderedIds = set.setBlocks.sortedBy { it.order }
            .flatMap { it.exerciseEntries.sortedBy { it.order }.map { e -> e.exerciseId } }
        val ids = orderedIds.distinct()
        viewModelScope.launch {
            val names = mutableMapOf<String, String>()
            val images = mutableMapOf<String, String>()
            val muscles = mutableMapOf<String, List<String>>()
            val bodyParts = mutableMapOf<String, List<String>>()
            val detailsMap = mutableMapOf<String, ExerciseDetailsDto>()
            ids.forEach { id ->
                val details = exerciseRepository.getExerciseById(id)
                if (details != null) {
                    names[id] = details.name
                    val img = details.gifUrl?.takeIf { it.isNotBlank() }
                    if (img != null) images[id] = img
                    muscles[id] = details.primaryMuscles
                    bodyParts[id] = details.bodyParts
                    detailsMap[id] = details
                }
            }
            _exerciseNames.value = names
            _exerciseImages.value = images
            _musclesByExercise.value = muscles
            _bodyPartsByExercise.value = bodyParts
            _exerciseDetailsMap.value = detailsMap
            // First exercise image: walk ordered list until we find one with an image
            if (set.imageUrl.isNullOrBlank()) {
                _firstExerciseImageUrl.value = orderedIds.firstNotNullOfOrNull { images[it] }
            }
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
                    restAfterCurrentEntrySeconds = rest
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
