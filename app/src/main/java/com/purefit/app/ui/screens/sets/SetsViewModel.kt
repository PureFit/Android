package com.purefit.app.ui.screens.sets

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.CreateSetRequest
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SetsTab { BROWSE, MINE, PLAN }

data class PlanSetItem(
    val set: TrainingSetDto,
    val isCompleted: Boolean,
    val startPlannedDate: String,
    val planTrainingId: String,
    val completedSessionId: String? = null
)

data class SetsState(
    val sets: List<TrainingSetDto> = emptyList(),
    val baseSets: List<TrainingSetDto> = emptyList(),   // app-owned sets (no creator), only for BROWSE
    val isLoading: Boolean = false,
    val totalCount: Int = 0,
    val page: Int = 1,
    val hasMore: Boolean = false,
    val error: String? = null
)

class SetsViewModel(
    private val repository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val planRepository: PlanRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId

    private val _tab = MutableStateFlow(SetsTab.BROWSE)
    val tab: StateFlow<SetsTab> = _tab

    private val _state = MutableStateFlow(SetsState())
    val state: StateFlow<SetsState> = _state

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _selectedTrainingType = MutableStateFlow<String?>(null)
    val selectedTrainingType: StateFlow<String?> = _selectedTrainingType

    private val _selectedBodyPartFocus = MutableStateFlow<String?>(null)
    val selectedBodyPartFocus: StateFlow<String?> = _selectedBodyPartFocus

    private val _selectedSetId = MutableStateFlow<String?>(null)
    val selectedSetId: StateFlow<String?> = _selectedSetId

    private val _planItems = MutableStateFlow<List<PlanSetItem>>(emptyList())
    val planItems: StateFlow<List<PlanSetItem>> = _planItems

    // setId -> resolved exercise image URLs (for GIF cycler, fallback when set has no imageUrl)
    private val _exerciseImages = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val exerciseImages: StateFlow<Map<String, List<String>>> = _exerciseImages

    private var searchDebounce: Job? = null
    private var planSetIds: Set<String> = emptySet()

    init {
        viewModelScope.launch {
            val userIdDeferred = async { tokenDataStore.getUserId() }
            val plan = planRepository.getPlan()
            planSetIds = plan?.weeks
                ?.flatMap { it.planTrainings }
                ?.mapNotNull { it.trainingSet?.id }
                ?.toSet() ?: emptySet()
            _currentUserId.value = userIdDeferred.await()
            loadSets(reset = true)
        }
    }

    fun selectTab(tab: SetsTab) {
        _tab.value = tab
        loadSets(reset = true)
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        searchDebounce?.cancel()
        searchDebounce = viewModelScope.launch {
            delay(400)
            loadSets(reset = true)
        }
    }

    fun selectTrainingType(type: String?) {
        _selectedTrainingType.value = type
        loadSets(reset = true)
    }

    fun selectBodyPartFocus(focus: String?) {
        _selectedBodyPartFocus.value = focus
        loadSets(reset = true)
    }

    fun loadSets(reset: Boolean = false) {
        if (_tab.value == SetsTab.PLAN) { loadPlanSets(); return }

        val current = _state.value
        if (!reset && !current.hasMore) return
        if (!reset && current.isLoading) return

        val page = if (reset) 1 else current.page + 1

        viewModelScope.launch {
            _state.value = if (reset) SetsState(isLoading = true) else current.copy(isLoading = true)

            val isBrowse = _tab.value == SetsTab.BROWSE
            val result = repository.getSets(
                onlyMine = if (_tab.value == SetsTab.MINE) true else null,
                searchQuery = _searchQuery.value.takeIf { it.isNotBlank() },
                trainingType = _selectedTrainingType.value,
                bodyPartFocus = _selectedBodyPartFocus.value,
                sortByPopularity = if (isBrowse) true else null,
                page = page,
                pageSize = 20
            )

            if (result != null) {
                val filtered = result.items.filter { it.id !in planSetIds }
                if (isBrowse) {
                    // Split: base sets (no creator) vs popular public (has creator)
                    val base = filtered.filter { it.createdByUserId == null }
                    val popular = filtered.filter { it.createdByUserId != null }
                    val existingBase = if (reset) emptyList() else current.baseSets
                    val existingPopular = if (reset) emptyList() else current.sets
                    val newBase = existingBase + base
                    val newPopular = existingPopular + popular
                    _state.value = SetsState(
                        sets = newPopular,
                        baseSets = newBase,
                        totalCount = result.totalCount,
                        page = page,
                        hasMore = result.items.size >= 20,
                        isLoading = false
                    )
                    resolveExerciseImages(filtered)
                } else {
                    val existing = if (reset) emptyList() else current.sets
                    val newSets = existing + filtered
                    _state.value = SetsState(
                        sets = newSets,
                        totalCount = result.totalCount,
                        page = page,
                        hasMore = result.items.size >= 20,
                        isLoading = false
                    )
                    resolveExerciseImages(filtered)
                }
            } else {
                _state.value = _state.value.copy(isLoading = false, error = "Failed to load")
            }
        }
    }

    private fun loadPlanSets() {
        viewModelScope.launch {
            _state.value = SetsState(isLoading = true)
            _planItems.value = emptyList()

            val plan = planRepository.getPlan()
            val allTrainings = plan?.weeks
                ?.flatMap { it.planTrainings }
                ?.filter { it.trainingSet != null } ?: emptyList()

            planSetIds = allTrainings.mapNotNull { it.trainingSet?.id }.toSet()

            if (allTrainings.isEmpty()) {
                _state.value = SetsState(isLoading = false)
                return@launch
            }

            val items = allTrainings.mapNotNull { training ->
                val set = repository.getSetById(training.trainingSet!!.id) ?: return@mapNotNull null
                PlanSetItem(
                    set = set,
                    isCompleted = training.isCompleted,
                    startPlannedDate = training.startPlannedDate,
                    planTrainingId = training.id,
                    completedSessionId = training.completedSessionId
                )
            }

            _planItems.value = items
            _state.value = SetsState(sets = items.map { it.set }, totalCount = items.size, hasMore = false, isLoading = false)
            resolveExerciseImages(items.map { it.set })
        }
    }

    // For sets without imageUrl, resolve exercise GIF URLs for the cycler
    private fun resolveExerciseImages(sets: List<TrainingSetDto>) {
        // First: use exerciseImageUrl fields already populated on entries (detail-loaded sets)
        val fromEntries = sets.associate { set ->
            val images = set.setBlocks
                .sortedBy { it.order }
                .flatMap { it.exerciseEntries.sortedBy { e -> e.order } }
                .mapNotNull { it.exerciseImageUrl?.takeIf { url -> url.isNotBlank() } }
                .distinct()
                .take(6)
            set.id to images
        }.filter { it.value.isNotEmpty() }
        if (fromEntries.isNotEmpty()) {
            _exerciseImages.value = _exerciseImages.value + fromEntries
        }

        // Then: fetch via API for sets still without images (list-API sets without inline exerciseImageUrl)
        val toFetch = sets.filter { set ->
            set.imageUrl.isNullOrBlank() &&
            _exerciseImages.value[set.id].isNullOrEmpty() &&
            fromEntries[set.id].isNullOrEmpty()
        }.map { set ->
            val exerciseIds = set.setBlocks
                .sortedBy { it.order }
                .flatMap { it.exerciseEntries.sortedBy { e -> e.order } }
                .take(3)
                .map { it.exerciseId }
            set.id to exerciseIds
        }
        if (toFetch.isEmpty()) return

        viewModelScope.launch {
            val resolved = mutableMapOf<String, List<String>>()
            toFetch.forEach { (setId, exerciseIds) ->
                val images = exerciseIds.mapNotNull { id ->
                    exerciseRepository.getExerciseById(id)?.gifUrl?.takeIf { it.isNotBlank() }
                }
                if (images.isNotEmpty()) resolved[setId] = images
            }
            if (resolved.isNotEmpty()) {
                _exerciseImages.value = _exerciseImages.value + resolved
            }
        }
    }

    fun loadMore() = loadSets(reset = false)

    fun createSet(name: String, description: String?, imageUrl: String?, trainingType: String?, bodyPartFocus: String?, isPublic: Boolean) {
        viewModelScope.launch {
            repository.createSet(
                CreateSetRequest(
                    name = name,
                    description = description.takeIf { it?.isNotBlank() == true },
                    imageUrl = imageUrl.takeIf { it?.isNotBlank() == true },
                    setAccessType = if (isPublic) "Public" else "Private",
                    trainingType = trainingType,
                    bodyPartFocus = bodyPartFocus
                )
            )
            _tab.value = SetsTab.MINE
            loadSets(reset = true)
        }
    }

    fun voteSet(setId: String, isLike: Boolean) {
        viewModelScope.launch {
            val set = (_state.value.sets + _state.value.baseSets).firstOrNull { it.id == setId } ?: return@launch
            val currentVote = set.userVote
            val toggleOff = (isLike && currentVote == "Like") || (!isLike && currentVote == "Dislike")
            val newVote = if (toggleOff) null else if (isLike) "Like" else "Dislike"

            fun update(list: List<TrainingSetDto>) = list.map { s ->
                if (s.id != setId) s else s.copy(
                    userVote = newVote,
                    likesCount = when {
                        isLike && !toggleOff -> s.likesCount + 1
                        isLike && toggleOff  -> (s.likesCount - 1).coerceAtLeast(0)
                        currentVote == "Like" -> (s.likesCount - 1).coerceAtLeast(0)
                        else -> s.likesCount
                    },
                    dislikesCount = when {
                        !isLike && !toggleOff    -> s.dislikesCount + 1
                        !isLike && toggleOff     -> (s.dislikesCount - 1).coerceAtLeast(0)
                        currentVote == "Dislike" -> (s.dislikesCount - 1).coerceAtLeast(0)
                        else -> s.dislikesCount
                    }
                )
            }
            _state.value = _state.value.copy(
                sets     = update(_state.value.sets),
                baseSets = update(_state.value.baseSets)
            )

            if (toggleOff) repository.unvoteSet(setId)
            else repository.voteSet(setId, isLike)
        }
    }

    fun deleteSet(setId: String) {
        viewModelScope.launch {
            repository.deleteSet(setId)
            loadSets(reset = true)
        }
    }

    fun openSet(setId: String) { _selectedSetId.value = setId }
    fun closeSet() { _selectedSetId.value = null }

    fun refreshAfterEdit() { loadSets(reset = true) }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return SetsViewModel(
                TrainingSetRepository(tokenDataStore),
                ExerciseRepository(tokenDataStore),
                PlanRepository(tokenDataStore),
                tokenDataStore
            ) as T
        }
    }
}
