package com.purefit.app.ui.screens.social

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.FriendActivityDto
import com.purefit.app.data.api.models.FriendDto
import com.purefit.app.data.api.models.FriendRequestDto
import com.purefit.app.data.api.models.SentFriendRequestDto
import com.purefit.app.data.api.models.LeaderboardEntryDto
import com.purefit.app.data.api.models.UserSearchResultDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.SocialRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

class SocialViewModel(
    private val repo: SocialRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId: StateFlow<String?> = _currentUserId

    private val _friends = MutableStateFlow<List<FriendDto>>(emptyList())
    val friends: StateFlow<List<FriendDto>> = _friends

    private val _pendingRequests = MutableStateFlow<List<FriendRequestDto>>(emptyList())
    val pendingRequests: StateFlow<List<FriendRequestDto>> = _pendingRequests

    private val _sentRequests = MutableStateFlow<List<SentFriendRequestDto>>(emptyList())
    val sentRequests: StateFlow<List<SentFriendRequestDto>> = _sentRequests

    private val _friendsLeaderboard = MutableStateFlow<List<LeaderboardEntryDto>>(emptyList())
    val friendsLeaderboard: StateFlow<List<LeaderboardEntryDto>> = _friendsLeaderboard

    private val _globalLeaderboard = MutableStateFlow<List<LeaderboardEntryDto>>(emptyList())
    val globalLeaderboard: StateFlow<List<LeaderboardEntryDto>> = _globalLeaderboard

    private val _searchResults = MutableStateFlow<List<UserSearchResultDto>>(emptyList())
    val searchResults: StateFlow<List<UserSearchResultDto>> = _searchResults

    private val _feed = MutableStateFlow<List<FriendActivityDto>>(emptyList())
    val feed: StateFlow<List<FriendActivityDto>> = _feed

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    val searchQuery = MutableStateFlow("")

    init {
        loadAll()
        observeSearch()
        viewModelScope.launch { _currentUserId.value = tokenDataStore.getUserId() }
    }

    fun loadAll() {
        viewModelScope.launch {
            _isLoading.value = true
            _friends.value = repo.getFriends()
            _pendingRequests.value = repo.getPendingRequests()
            _sentRequests.value = repo.getOutgoingRequests()
            _friendsLeaderboard.value = repo.getFriendsLeaderboard()
            _globalLeaderboard.value = repo.getGlobalLeaderboard()
            _feed.value = repo.getFeed()
            _isLoading.value = false
        }
    }

    @OptIn(FlowPreview::class)
    private fun observeSearch() {
        viewModelScope.launch {
            searchQuery.debounce(400).collect { q ->
                if (q.length >= 2) {
                    _searchResults.value = repo.searchUsers(q)
                } else {
                    _searchResults.value = emptyList()
                }
            }
        }
    }

    fun sendFriendRequest(addresseeId: String) {
        viewModelScope.launch {
            if (repo.sendFriendRequest(addresseeId)) {
                _searchResults.value = _searchResults.value.map {
                    if (it.userId == addresseeId) it.copy(friendshipStatus = "Pending", isRequester = true)
                    else it
                }
            }
        }
    }

    fun acceptRequest(friendshipId: String) {
        viewModelScope.launch {
            if (repo.acceptRequest(friendshipId)) {
                loadAll()
            }
        }
    }

    fun declineRequest(friendshipId: String) {
        viewModelScope.launch {
            if (repo.declineRequest(friendshipId)) {
                _pendingRequests.value = _pendingRequests.value.filter { it.friendshipId != friendshipId }
            }
        }
    }

    fun cancelRequest(friendshipId: String) {
        viewModelScope.launch {
            if (repo.cancelRequest(friendshipId)) {
                _sentRequests.value = _sentRequests.value.filter { it.friendshipId != friendshipId }
            }
        }
    }

    fun removeFriend(targetUserId: String) {
        viewModelScope.launch {
            if (repo.removeFriend(targetUserId)) {
                _friends.value = _friends.value.filter { it.userId != targetUserId }
                loadAll()
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val store = TokenDataStore(context)
            return SocialViewModel(SocialRepository(store), store) as T
        }
    }
}
