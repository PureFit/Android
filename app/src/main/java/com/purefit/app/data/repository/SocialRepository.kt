package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.FriendDto
import com.purefit.app.data.api.models.FriendRequestDto
import com.purefit.app.data.api.models.SentFriendRequestDto
import com.purefit.app.data.api.models.FriendActivityDto
import com.purefit.app.data.api.models.LeaderboardEntryDto
import com.purefit.app.data.api.models.UserPublicProfileDto
import com.purefit.app.data.api.models.UserSearchResultDto
import com.purefit.app.data.local.TokenDataStore

class SocialRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String {
        val token = tokenDataStore.getAccessToken() ?: ""
        return "Bearer $token"
    }

    suspend fun getFriends(): List<FriendDto> = try {
        val r = ApiClient.socialApi.getFriends(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun getPendingRequests(): List<FriendRequestDto> = try {
        val r = ApiClient.socialApi.getPendingRequests(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun getOutgoingRequests(): List<SentFriendRequestDto> = try {
        val r = ApiClient.socialApi.getOutgoingRequests(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun cancelRequest(friendshipId: String): Boolean = try {
        val r = ApiClient.socialApi.cancelRequest(bearer(), friendshipId)
        r.isSuccessful && r.body()?.success == true
    } catch (e: Exception) { false }

    suspend fun sendFriendRequest(addresseeId: String): Boolean = try {
        val r = ApiClient.socialApi.sendFriendRequest(bearer(), addresseeId)
        r.isSuccessful && r.body()?.success == true
    } catch (e: Exception) { false }

    suspend fun acceptRequest(friendshipId: String): Boolean = try {
        val r = ApiClient.socialApi.acceptRequest(bearer(), friendshipId)
        r.isSuccessful && r.body()?.success == true
    } catch (e: Exception) { false }

    suspend fun declineRequest(friendshipId: String): Boolean = try {
        val r = ApiClient.socialApi.declineRequest(bearer(), friendshipId)
        r.isSuccessful && r.body()?.success == true
    } catch (e: Exception) { false }

    suspend fun removeFriend(targetUserId: String): Boolean = try {
        val r = ApiClient.socialApi.removeFriend(bearer(), targetUserId)
        r.isSuccessful && r.body()?.success == true
    } catch (e: Exception) { false }

    suspend fun getFriendsLeaderboard(): List<LeaderboardEntryDto> = try {
        val r = ApiClient.socialApi.getFriendsLeaderboard(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun getGlobalLeaderboard(): List<LeaderboardEntryDto> = try {
        val r = ApiClient.socialApi.getGlobalLeaderboard(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun searchUsers(username: String): List<UserSearchResultDto> = try {
        val r = ApiClient.socialApi.searchUsers(bearer(), username)
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun getFeed(): List<FriendActivityDto> = try {
        val r = ApiClient.socialApi.getFeed(bearer())
        if (r.isSuccessful) r.body()?.data ?: emptyList() else emptyList()
    } catch (e: Exception) { emptyList() }

    suspend fun getPublicProfile(targetUserId: String): UserPublicProfileDto? = try {
        val r = ApiClient.socialApi.getPublicProfile(bearer(), targetUserId)
        if (r.isSuccessful) r.body()?.data else null
    } catch (e: Exception) { null }
}
