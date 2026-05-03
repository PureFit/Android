package com.purefit.app.ui.screens.catalog

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.BodyPartItemDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class CatalogState(
    val exercises: List<ExerciseDto> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasNextPage: Boolean = false,
    val nextCursor: String? = null,
    val error: String? = null
)

data class FilterState(
    val bodyParts: List<BodyPartItemDto> = emptyList(),
    val muscles: List<String> = emptyList(),
    val types: List<String> = emptyList(),
    val selectedBodyPart: String? = null,
    val selectedMuscle: String? = null,
    val selectedType: String? = null
)

class CatalogViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val _catalog = MutableStateFlow(CatalogState())
    val catalog: StateFlow<CatalogState> = _catalog

    private val _filters = MutableStateFlow(FilterState())
    val filters: StateFlow<FilterState> = _filters

    private val _selectedExerciseId = MutableStateFlow<String?>(null)
    val selectedExerciseId: StateFlow<String?> = _selectedExerciseId

    private var loadJob: Job? = null

    init {
        loadFilterOptions()
        loadExercises(reset = true)
    }

    private fun loadFilterOptions() {
        viewModelScope.launch {
            val bodyParts = repository.getBodyParts()
            val muscles = repository.getMuscles()
            val types = repository.getTypes()
            _filters.value = _filters.value.copy(
                bodyParts = bodyParts,
                muscles = muscles,
                types = types
            )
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

    fun selectType(name: String?) {
        _filters.value = _filters.value.copy(selectedType = name)
        loadExercises(reset = true)
    }

    fun clearFilters() {
        _filters.value = _filters.value.copy(
            selectedBodyPart = null,
            selectedMuscle = null,
            selectedType = null
        )
        loadExercises(reset = true)
    }

    fun loadExercises(reset: Boolean = false) {
        loadJob?.cancel()
        val currentState = _catalog.value
        val currentFilters = _filters.value

        if (!reset && !currentState.hasNextPage) return
        if (!reset && currentState.isLoadingMore) return

        val cursor = if (reset) null else currentState.nextCursor

        loadJob = viewModelScope.launch {
            if (reset) {
                _catalog.value = CatalogState(isLoading = true)
            } else {
                _catalog.value = currentState.copy(isLoadingMore = true)
            }

            val result = repository.getExercises(
                bodyPart = currentFilters.selectedBodyPart,
                muscle = currentFilters.selectedMuscle,
                type = currentFilters.selectedType,
                cursor = cursor,
                limit = 20
            )

            if (result != null) {
                val existing = if (reset) emptyList() else currentState.exercises
                _catalog.value = CatalogState(
                    exercises = existing + result.items,
                    isLoading = false,
                    isLoadingMore = false,
                    hasNextPage = result.hasNextPage,
                    nextCursor = result.nextCursor
                )
            } else {
                _catalog.value = _catalog.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = "Failed to load exercises"
                )
            }
        }
    }

    fun loadMore() {
        loadExercises(reset = false)
    }

    fun selectExercise(id: String?) {
        _selectedExerciseId.value = id
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            val repository = ExerciseRepository(tokenDataStore)
            return CatalogViewModel(repository) as T
        }
    }
}
