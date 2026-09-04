package com.purefit.app.ui.screens.catalog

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

enum class CatalogTab { EXERCISES, SETS }

data class CatalogState(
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

data class FilterState(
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
    ).size + if (searchQuery.isNotBlank()) 1 else 0
}

class CatalogViewModel(private val repository: ExerciseRepository) : ViewModel() {

    private val _catalog = MutableStateFlow(CatalogState())
    val catalog: StateFlow<CatalogState> = _catalog

    private val _filters = MutableStateFlow(FilterState())
    val filters: StateFlow<FilterState> = _filters

    private val _selectedExerciseId = MutableStateFlow<String?>(null)
    val selectedExerciseId: StateFlow<String?> = _selectedExerciseId

    private val _selectedTab = MutableStateFlow(CatalogTab.EXERCISES)
    val selectedTab: StateFlow<CatalogTab> = _selectedTab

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

    fun selectTab(tab: CatalogTab) {
        _selectedTab.value = tab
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
            searchQuery = "",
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
                _catalog.value = CatalogState(isLoading = true)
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
                _catalog.value = CatalogState(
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
                    error = "Failed to load exercises"
                )
            }
        }
    }

    fun loadMore() = loadExercises(reset = false)

    fun selectExercise(id: String?) {
        _selectedExerciseId.value = id
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CatalogViewModel(ExerciseRepository(TokenDataStore(context))) as T
        }
    }
}
