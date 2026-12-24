package com.purefit.app.ui.screens.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.FriendDto
import com.purefit.app.data.api.models.FriendRequestDto
import com.purefit.app.data.api.models.SentFriendRequestDto
import com.purefit.app.data.api.models.LeaderboardEntryDto
import com.purefit.app.data.api.models.UserSearchResultDto
import coil.compose.AsyncImage
import com.purefit.app.ui.theme.Lime
import com.purefit.app.R
import com.purefit.app.ui.theme.LocalAppColors

@Composable
fun SocialScreen(
    onViewProfile: (userId: String) -> Unit = {}
) {
    val context = LocalContext.current
    val vm: SocialViewModel = viewModel(factory = SocialViewModel.Factory(context))
    val colors = LocalAppColors.current

    val friends by vm.friends.collectAsState()
    val pendingRequests by vm.pendingRequests.collectAsState()
    val sentRequests by vm.sentRequests.collectAsState()
    val friendsLeaderboard by vm.friendsLeaderboard.collectAsState()
    val globalLeaderboard by vm.globalLeaderboard.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.social_tab_friends),
        stringResource(R.string.social_tab_leaderboard),
        stringResource(R.string.social_tab_search)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 8.dp)
        ) {
            Text(stringResource(R.string.social_title), style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text(stringResource(R.string.social_subtitle), style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            tabs.forEachIndexed { i, label ->
                val selected = selectedTab == i
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Lime else colors.surfaceVariant)
                        .clickable { selectedTab = i }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) colors.background else colors.textSecondary
                    )
                }
                if (i < tabs.lastIndex) Spacer(Modifier.width(8.dp))
            }
        }

        Spacer(Modifier.height(16.dp))

        when (selectedTab) {
            0 -> FriendsTab(
                friends = friends,
                pendingRequests = pendingRequests,
                sentRequests = sentRequests,
                isLoading = isLoading,
                onViewProfile = onViewProfile,
                onAccept = vm::acceptRequest,
                onDecline = vm::declineRequest,
                onCancel = vm::cancelRequest,
                onRemove = vm::removeFriend
            )
            1 -> LeaderboardTab(
                friendsBoard = friendsLeaderboard,
                globalBoard = globalLeaderboard,
                onViewProfile = onViewProfile
            )
            2 -> SearchTab(
                query = searchQuery,
                onQueryChange = { vm.searchQuery.value = it },
                results = searchResults,
                onViewProfile = onViewProfile,
                onSendRequest = vm::sendFriendRequest
            )
        }
    }
}

@Composable
private fun FriendsTab(
    friends: List<FriendDto>,
    pendingRequests: List<FriendRequestDto>,
    sentRequests: List<SentFriendRequestDto>,
    isLoading: Boolean,
    onViewProfile: (String) -> Unit,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    val colors = LocalAppColors.current

    if (isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Lime)
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
    ) {
        if (pendingRequests.isNotEmpty()) {
            item {
                Text(stringResource(R.string.social_incoming_requests), fontSize = 13.sp, color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
            }
            items(pendingRequests, key = { it.friendshipId }) { req ->
                FriendRequestRow(req, onAccept, onDecline)
                Spacer(Modifier.height(8.dp))
            }
            item { Spacer(Modifier.height(4.dp)) }
        }

        if (sentRequests.isNotEmpty()) {
            item {
                Text(stringResource(R.string.social_sent_requests), fontSize = 13.sp, color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
            }
            items(sentRequests, key = { it.friendshipId }) { req ->
                SentRequestRow(req, onCancel)
                Spacer(Modifier.height(8.dp))
            }
            item { Spacer(Modifier.height(4.dp)) }
        }

        if (friends.isEmpty() && pendingRequests.isEmpty() && sentRequests.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 64.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("👥", fontSize = 48.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.social_no_friends), color = colors.onBackground, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.social_no_friends_hint), color = colors.textSecondary, fontSize = 13.sp)
                    }
                }
            }
        } else if (friends.isNotEmpty()) {
            item {
                Text("${stringResource(R.string.social_friends_count)} (${friends.size})", fontSize = 13.sp, color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
            }
            items(friends, key = { it.userId }) { friend ->
                FriendRow(friend, onViewProfile, onRemove)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun FriendRow(
    friend: FriendDto,
    onViewProfile: (String) -> Unit,
    onRemove: (String) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { onViewProfile(friend.userId) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(friend.username, friend.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Text(friend.username, modifier = Modifier.weight(1f),
            color = colors.onBackground, fontWeight = FontWeight.Medium)
        IconButton(onClick = { onRemove(friend.userId) }) {
            Icon(Icons.Default.PersonRemove, contentDescription = stringResource(R.string.social_remove_friend), tint = colors.textSecondary)
        }
    }
}

@Composable
private fun FriendRequestRow(
    req: FriendRequestDto,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(req.requesterUsername, req.requesterAvatarUrl)
        Spacer(Modifier.width(12.dp))
        Text(req.requesterUsername, modifier = Modifier.weight(1f),
            color = colors.onBackground, fontWeight = FontWeight.Medium)
        IconButton(onClick = { onAccept(req.friendshipId) }) {
            Icon(Icons.Default.Check, contentDescription = stringResource(R.string.social_accept_request), tint = Lime)
        }
        IconButton(onClick = { onDecline(req.friendshipId) }) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.social_decline_request), tint = colors.textSecondary)
        }
    }
}

@Composable
private fun SentRequestRow(
    req: SentFriendRequestDto,
    onCancel: (String) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(req.addresseeUsername, req.addresseeAvatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(req.addresseeUsername, color = colors.onBackground, fontWeight = FontWeight.Medium)
            Text(stringResource(R.string.social_request_sent), fontSize = 12.sp, color = colors.textSecondary)
        }
        IconButton(onClick = { onCancel(req.friendshipId) }) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.social_cancel_request), tint = colors.textSecondary)
        }
    }
}

@Composable
private fun LeaderboardTab(
    friendsBoard: List<LeaderboardEntryDto>,
    globalBoard: List<LeaderboardEntryDto>,
    onViewProfile: (String) -> Unit
) {
    val colors = LocalAppColors.current
    var showFriends by remember { mutableStateOf(true) }
    val board = if (showFriends) friendsBoard else globalBoard

    Column(Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(horizontal = 16.dp)) {
            FilterChip(
                selected = showFriends,
                onClick = { showFriends = true },
                label = { Text(stringResource(R.string.social_filter_friends)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Lime,
                    selectedLabelColor = colors.background
                )
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = !showFriends,
                onClick = { showFriends = false },
                label = { Text(stringResource(R.string.social_filter_global)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Lime,
                    selectedLabelColor = colors.background
                )
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
        ) {
            items(board, key = { it.userId }) { entry ->
                LeaderboardRow(entry, onViewProfile)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LeaderboardRow(
    entry: LeaderboardEntryDto,
    onViewProfile: (String) -> Unit
) {
    val colors = LocalAppColors.current
    val medalColor = when (entry.rank) {
        1 -> Color(0xFFFFD700)
        2 -> Color(0xFFC0C0C0)
        3 -> Color(0xFFCD7F32)
        else -> colors.textHint
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { onViewProfile(entry.userId) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("#${entry.rank}", fontSize = 15.sp, fontWeight = FontWeight.Bold,
            color = medalColor, modifier = Modifier.width(36.dp))
        AvatarCircle(entry.username, entry.avatarUrl, size = 36)
        Spacer(Modifier.width(12.dp))
        Text(entry.username, modifier = Modifier.weight(1f),
            color = colors.onBackground, fontWeight = FontWeight.Medium)
        Text("${entry.totalVolume.toInt()} ${stringResource(R.string.social_points)}", fontSize = 13.sp, color = colors.textSecondary)
    }
}

@Composable
private fun SearchTab(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<UserSearchResultDto>,
    onViewProfile: (String) -> Unit,
    onSendRequest: (String) -> Unit
) {
    val colors = LocalAppColors.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint,
                modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onBackground),
                cursorBrush = SolidColor(Lime),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(stringResource(R.string.social_search_placeholder), color = colors.textHint,
                        style = MaterialTheme.typography.bodyMedium)
                    inner()
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(results, key = { it.userId }) { user ->
                SearchResultRow(user, onViewProfile, onSendRequest)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    user: UserSearchResultDto,
    onViewProfile: (String) -> Unit,
    onSendRequest: (String) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { onViewProfile(user.userId) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(user.username, user.avatarUrl)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(user.username, color = colors.onBackground, fontWeight = FontWeight.Medium)
            when (user.friendshipStatus) {
                "Accepted" -> Text(stringResource(R.string.social_filter_friends), fontSize = 12.sp, color = Lime)
                "Pending" -> Text(
                    if (user.isRequester) stringResource(R.string.social_request_sent) else stringResource(R.string.social_wants_to_be_friends),
                    fontSize = 12.sp, color = colors.textSecondary
                )
            }
        }
        if (user.friendshipStatus == null) {
            IconButton(onClick = { onSendRequest(user.userId) }) {
                Icon(Icons.Default.PersonAdd, contentDescription = stringResource(R.string.social_add_friend), tint = Lime)
            }
        }
    }
}

@Composable
private fun AvatarCircle(name: String, avatarUrl: String? = null, size: Int = 40) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(colors.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        } else {
            Text(
                name.take(1).uppercase(),
                color = Lime,
                fontWeight = FontWeight.Bold,
                fontSize = (size * 0.38f).sp
            )
        }
    }
}
