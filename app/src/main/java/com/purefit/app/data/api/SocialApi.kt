package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.FriendDto
import com.purefit.app.data.api.models.FriendRequestDto
import com.purefit.app.data.api.models.SentFriendRequestDto
import com.purefit.app.data.api.models.LeaderboardEntryDto
import com.purefit.app.data.api.models.FriendActivityDto
import com.purefit.app.data.api.models.UserPublicProfileDto
import com.purefit.app.data.api.models.UserSearchResultDto
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

interface SocialApi {

    @GET("api/social/friends")
    suspend fun getFriends(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<FriendDto>>>

    @GET("api/social/friends/requests")
    suspend fun getPendingRequests(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<FriendRequestDto>>>

    @POST("api/social/friends/request/{addresseeId}")
    suspend fun sendFriendRequest(
        @Header("Authorization") bearer: String,
        @Path("addresseeId") addresseeId: String
    ): Response<BaseResponse<Boolean>>

    @GET("api/social/friends/requests/sent")
    suspend fun getOutgoingRequests(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<SentFriendRequestDto>>>

    @POST("api/social/friends/cancel/{friendshipId}")
    suspend fun cancelRequest(
        @Header("Authorization") bearer: String,
        @Path("friendshipId") friendshipId: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/social/friends/accept/{friendshipId}")
    suspend fun acceptRequest(
        @Header("Authorization") bearer: String,
        @Path("friendshipId") friendshipId: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/social/friends/decline/{friendshipId}")
    suspend fun declineRequest(
        @Header("Authorization") bearer: String,
        @Path("friendshipId") friendshipId: String
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/social/friends/{targetUserId}")
    suspend fun removeFriend(
        @Header("Authorization") bearer: String,
        @Path("targetUserId") targetUserId: String
    ): Response<BaseResponse<Boolean>>

    @GET("api/social/leaderboard/friends")
    suspend fun getFriendsLeaderboard(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<LeaderboardEntryDto>>>

    @GET("api/social/leaderboard/global")
    suspend fun getGlobalLeaderboard(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<LeaderboardEntryDto>>>

    @GET("api/social/search")
    suspend fun searchUsers(
        @Header("Authorization") bearer: String,
        @Query("username") username: String
    ): Response<BaseResponse<List<UserSearchResultDto>>>

    @GET("api/social/feed")
    suspend fun getFeed(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<FriendActivityDto>>>

    @GET("api/social/profile/{targetUserId}")
    suspend fun getPublicProfile(
        @Header("Authorization") bearer: String,
        @Path("targetUserId") targetUserId: String
    ): Response<BaseResponse<UserPublicProfileDto>>
}
