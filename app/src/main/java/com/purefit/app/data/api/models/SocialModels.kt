package com.purefit.app.data.api.models

data class FriendDto(
    val userId: String,
    val username: String,
    val avatarUrl: String?
)

data class FriendRequestDto(
    val friendshipId: String,
    val requesterId: String,
    val requesterUsername: String,
    val requesterAvatarUrl: String?,
    val createdAt: String
)

data class SentFriendRequestDto(
    val friendshipId: String,
    val addresseeId: String,
    val addresseeUsername: String,
    val addresseeAvatarUrl: String?,
    val createdAt: String
)

data class LeaderboardEntryDto(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val totalVolume: Float,
    val rank: Int
)

data class UserSearchResultDto(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val friendshipStatus: String?,   // null | "Pending" | "Accepted"
    val isRequester: Boolean,
    val friendshipId: String?
)

data class FriendActivityDto(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val setId: String?,
    val setName: String?,
    val setImageUrl: String?,
    val bodyPartFocus: String?,
    val exerciseCount: Int,
    val isPublicSet: Boolean,
    val occurredAt: String
)

data class UserPublicProfileDto(
    val userId: String,
    val username: String,
    val avatarUrl: String?,
    val publicSets: List<TrainingSetDto>,
    val achievements: List<AchievementDto>,
    val workloadStats: List<WorkloadStatDto>,
    val friendshipStatus: String?,
    val isRequester: Boolean,
    val friendshipId: String?
)
