package com.purefit.app.ui.screens.sets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.BodyPartItemDto
import com.purefit.app.data.api.models.EquipmentItemDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.api.models.MuscleDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class PickerFilterState(
    val bodyParts: List<BodyPartItemDto> = emptyList(),
    val muscles: List<MuscleDto> = emptyList(),
    val equipments: List<EquipmentItemDto> = emptyList(),
    val categories: List<String> = emptyList(),
    val searchQuery: String = "",
    val selectedBodyPart: String? = null,
    val selectedMuscle: String? = null,
    val selectedEquipment: String? = null,
    val selectedCategory: String? = null
) {
    val activeCount: Int get() = listOfNotNull(
        selectedBodyPart, selectedMuscle, selectedEquipment, selectedCategory
    ).size
}

data class PickerCatalogState(
    val exercises: List<ExerciseDto> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val totalCount: Int = 0,
    val pageSize: Int = 20,
    val error: String? = null
) {
    val hasNextPage: Boolean get() = exercises.size < totalCount
}

class ExercisePickerViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val _catalog = MutableStateFlow(PickerCatalogState())
    val catalog: StateFlow<PickerCatalogState> = _catalog

    private val _filters = MutableStateFlow(PickerFilterState())
    val filters: StateFlow<PickerFilterState> = _filters

    // selectedIds: maps exerciseId -> sequential selection index (1-based)
    private val _selectedIds = MutableStateFlow<LinkedHashMap<String, Int>>(LinkedHashMap())
    val selectedIds: StateFlow<LinkedHashMap<String, Int>> = _selectedIds

    private var loadJob: Job? = null
    private var searchDebounceJob: Job? = null

    init {
        loadFilterOptions()
        loadExercises(reset = true)
    }

    private fun loadFilterOptions() {
        viewModelScope.launch {
            val bodyParts = repository.getBodyParts()
            val muscles = repository.getMuscles()
            val equipments = repository.getEquipments()
            _filters.value = _filters.value.copy(
                bodyParts = bodyParts,
                muscles = muscles,
                equipments = equipments,
                categories = listOf("Strength", "Cardio", "Plyometrics", "Stretching",
                    "Weightlifting", "Yoga", "Aerobic")
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
        searchDebounceJob?.cancel()
        searchDebounceJob = viewModelScope.launch {
            delay(400)
            loadExercises(reset = true)
        }
    }

    fun selectBodyPart(name: String?) {
        _filters.value = _filters.value.copy(selectedBodyPart = name)
        loadExercises(reset = true)
    }

    fun selectMuscle(name: String?) {
        _filters.value = _filters.value.copy(selectedMuscle = name)
        loadExercises(reset = true)
    }

    fun selectEquipment(name: String?) {
        _filters.value = _filters.value.copy(selectedEquipment = name)
        loadExercises(reset = true)
    }

    fun selectCategory(name: String?) {
        _filters.value = _filters.value.copy(selectedCategory = name)
        loadExercises(reset = true)
    }

    fun clearFilters() {
        _filters.value = _filters.value.copy(
            selectedBodyPart = null,
            selectedMuscle = null,
            selectedEquipment = null,
            selectedCategory = null
        )
        loadExercises(reset = true)
    }

    fun loadExercises(reset: Boolean = false) {
        loadJob?.cancel()
        val currentState = _catalog.value
        val f = _filters.value

        if (!reset && !currentState.hasNextPage) return
        if (!reset && currentState.isLoadingMore) return

        val nextPage = if (reset) 1 else currentState.currentPage + 1

        loadJob = viewModelScope.launch {
            if (reset) {
                _catalog.value = PickerCatalogState(isLoading = true)
            } else {
                _catalog.value = currentState.copy(isLoadingMore = true)
            }

            val result = repository.getExercises(
                keywords = f.searchQuery.takeIf { it.isNotBlank() },
                bodyPart = f.selectedBodyPart,
                muscle = f.selectedMuscle,
                equipment = f.selectedEquipment,
                category = f.selectedCategory,
                page = nextPage,
                pageSize = currentState.pageSize
            )

            if (result != null) {
                val existing = if (reset) emptyList() else currentState.exercises
                _catalog.value = PickerCatalogState(
                    exercises = existing + result.items,
                    isLoading = false,
                    isLoadingMore = false,
                    currentPage = result.page,
                    totalCount = result.totalCount,
                    pageSize = result.pageSize
                )
            } else {
                _catalog.value = _catalog.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = "Не удалось загрузить упражнения"
                )
            }
        }
    }

    fun loadMore() = loadExercises(reset = false)

    fun toggleSelection(exercise: ExerciseDto) {
        val current = LinkedHashMap(_selectedIds.value)
        if (current.containsKey(exercise.id)) {
            // Deselect: remove and re-number remaining
            current.remove(exercise.id)
            val reNumbered = LinkedHashMap<String, Int>()
            var idx = 1
            for (id in current.keys) {
                reNumbered[id] = idx++
            }
            _selectedIds.value = reNumbered
        } else {
            // Select: add with next index
            current[exercise.id] = current.size + 1
            _selectedIds.value = current
        }
    }

    fun removeSelection(exerciseId: String) {
        val current = LinkedHashMap(_selectedIds.value)
        if (current.containsKey(exerciseId)) {
            current.remove(exerciseId)
            val reNumbered = LinkedHashMap<String, Int>()
            var idx = 1
            for (id in current.keys) {
                reNumbered[id] = idx++
            }
            _selectedIds.value = reNumbered
        }
    }

    /** Returns list of selected ExerciseDtos in selection order */
    fun getSelectedExercises(): List<ExerciseDto> {
        val current = _selectedIds.value
        val allExercises = _catalog.value.exercises
        return current.entries
            .sortedBy { it.value }
            .mapNotNull { (id, _) -> allExercises.firstOrNull { it.id == id } }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ExercisePickerViewModel(ExerciseRepository(TokenDataStore(context))) as T
        }
    }
}
