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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.data.api.models.FriendActivityDto
import com.purefit.app.data.api.models.FriendDto
import com.purefit.app.data.api.models.FriendRequestDto
import com.purefit.app.data.api.models.LeaderboardEntryDto
import com.purefit.app.data.api.models.SentFriendRequestDto
import com.purefit.app.data.api.models.UserSearchResultDto
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

@Composable
fun SocialScreen(
    onViewProfile: (userId: String) -> Unit = {},
    onOpenSet: (setId: String) -> Unit = {}
) {
    val context = LocalContext.current
    val vm: SocialViewModel = viewModel(factory = SocialViewModel.Factory(context))
    val colors = LocalAppColors.current

    val friends by vm.friends.collectAsState()
    val pendingRequests by vm.pendingRequests.collectAsState()
    val sentRequests by vm.sentRequests.collectAsState()
    val friendsLeaderboard by vm.friendsLeaderboard.collectAsState()
    val globalLeaderboard by vm.globalLeaderboard.collectAsState()
    val feed by vm.feed.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()
    val currentUserId by vm.currentUserId.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }  // 0=Друзья 1=Все 2=Поиск
    var showSearch by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
    ) {
        // ── Шапка ───────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Друзья",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .clickable { showSearch = !showSearch },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Search, contentDescription = "Поиск", tint = colors.onBackground, modifier = Modifier.size(20.dp))
            }
        }

        // ── Табы ─────────────────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillTab(label = "Друзья", selected = selectedTab == 0) { selectedTab = 0; showSearch = false }
            Spacer(Modifier.width(8.dp))
            PillTab(label = "Все", selected = selectedTab == 1) { selectedTab = 1; showSearch = false }
            Spacer(Modifier.weight(1f))
            Text(
                text = daysUntilSundayText(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        Spacer(Modifier.height(16.dp))

        if (showSearch) {
            SearchPanel(
                query = searchQuery,
                onQueryChange = { vm.searchQuery.value = it },
                results = searchResults,
                onViewProfile = onViewProfile,
                onSendRequest = vm::sendFriendRequest,
                onClose = { showSearch = false }
            )
        } else if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
        } else {
            val board = if (selectedTab == 0) friendsLeaderboard else globalLeaderboard
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Staggered top cards
                if (board.isNotEmpty()) {
                    item { StaggeredLeaderboard(board.take(2), currentUserId, onViewProfile) }
                }
                // Rest of leaderboard (rank 3+)
                if (board.size > 2) {
                    item {
                        Text(
                            text = "Очки начисляются за выполненные тренировки и рекорды.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                    items(board.drop(2), key = { it.userId }) { entry ->
                        LeaderboardListRow(entry, currentUserId, onViewProfile, Modifier.padding(horizontal = 24.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                } else {
                    item {
                        Text(
                            text = "Очки начисляются за выполненные тренировки и рекорды.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                }

                // Friend requests (only in Друзья tab)
                if (selectedTab == 0 && (pendingRequests.isNotEmpty() || sentRequests.isNotEmpty())) {
                    item {
                        Text(
                            "Заявки",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                    items(pendingRequests, key = { "req_${it.friendshipId}" }) { req ->
                        FriendRequestRow(req, vm::acceptRequest, vm::declineRequest, Modifier.padding(horizontal = 24.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                    items(sentRequests, key = { "sent_${it.friendshipId}" }) { req ->
                        SentRequestRow(req, vm::cancelRequest, Modifier.padding(horizontal = 24.dp))
                        Spacer(Modifier.height(8.dp))
                    }
                }

                // Activity feed (only in Друзья tab)
                if (selectedTab == 0 && feed.isNotEmpty()) {
                    item {
                        Text(
                            "Что нового",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                    items(feed, key = { "${it.userId}_${it.occurredAt}" }) { activity ->
                        ActivityFeedItem(
                            activity = activity,
                            onViewProfile = { onViewProfile(activity.userId) },
                            onOpenSet = { activity.setId?.let { onOpenSet(it) } },
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun PillTab(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.onBackground else colors.card)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) colors.background else colors.textSecondary
        )
    }
}

@Composable
private fun StaggeredLeaderboard(entries: List<LeaderboardEntryDto>, currentUserId: String?, onViewProfile: (String) -> Unit) {
    if (entries.isEmpty()) return
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.Top
    ) {
        // First card (lime, bigger)
        LeaderboardBigCard(
            entry = entries[0],
            isMe = entries[0].userId == currentUserId,
            isLime = true,
            onClick = { onViewProfile(entries[0].userId) },
            modifier = Modifier.weight(1.1f)
        )
        if (entries.size > 1) {
            Spacer(Modifier.width(12.dp))
            // Second card (dark, offset down)
            LeaderboardBigCard(
                entry = entries[1],
                isMe = entries[1].userId == currentUserId,
                isLime = false,
                onClick = { onViewProfile(entries[1].userId) },
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 24.dp)
            )
        }
    }
}

@Composable
private fun LeaderboardBigCard(
    entry: LeaderboardEntryDto,
    isMe: Boolean,
    isLime: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val bg = if (isLime) Lime else colors.card
    val textColor = if (isLime) Color.Black else colors.onBackground
    val subtextColor = if (isLime) Color.Black.copy(alpha = 0.6f) else colors.textSecondary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        // Rank top-right
        Text(
            text = "${entry.rank}",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        Column(modifier = Modifier.align(Alignment.TopStart)) {
            AvatarCircle(name = entry.username, avatarUrl = entry.avatarUrl, size = 44, isLime = isLime)
        }
        Column(modifier = Modifier.align(Alignment.BottomStart).padding(top = 60.dp)) {
            Text(
                text = entry.totalVolume.toInt().toString(),
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 48.sp),
                fontWeight = FontWeight.ExtraBold,
                color = textColor
            )
            Text(
                text = if (isMe) "Ты" else entry.username,
                style = MaterialTheme.typography.bodyMedium,
                color = subtextColor
            )
        }
    }
}

@Composable
private fun LeaderboardListRow(
    entry: LeaderboardEntryDto,
    currentUserId: String?,
    onViewProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val isMe = entry.userId == currentUserId
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .clickable { onViewProfile(entry.userId) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "#${entry.rank}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
            modifier = Modifier.width(32.dp)
        )
        AvatarCircle(entry.username, entry.avatarUrl, size = 36)
        Spacer(Modifier.width(12.dp))
        Text(
            if (isMe) "Ты" else entry.username,
            modifier = Modifier.weight(1f),
            color = if (isMe) Lime else colors.onBackground,
            fontWeight = FontWeight.Medium
        )
        Text("${entry.totalVolume.toInt()} очков", fontSize = 13.sp, color = colors.textSecondary)
    }
}

@Composable
private fun ActivityFeedItem(
    activity: FriendActivityDto,
    onViewProfile: () -> Unit,
    onOpenSet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current

    if (activity.setName == null) {
        // Simple text row
        Row(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.card)
                .clickable(onClick = onViewProfile)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarCircle(activity.username, activity.avatarUrl, size = 36)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(activity.username, fontWeight = FontWeight.SemiBold, color = colors.onBackground, fontSize = 14.sp)
                Text("Новая тренировка, ${timeAgo(activity.occurredAt)}", color = colors.textSecondary, fontSize = 12.sp)
            }
        }
    } else {
        // Rich card
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.card)
                .padding(12.dp)
        ) {
            // User row — tapping avatar/name opens profile (min 48dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onViewProfile),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvatarCircle(activity.username, activity.avatarUrl, size = 32)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(activity.username, fontWeight = FontWeight.SemiBold, color = colors.onBackground, fontSize = 13.sp)
                    Text(timeAgo(activity.occurredAt), color = colors.textSecondary, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            // Set row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = activity.isPublicSet, onClick = onOpenSet),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (!activity.setImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = activity.setImageUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                        )
                    } else {
                        Text(activity.setName.take(1).uppercase(), color = Lime, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(activity.setName, fontWeight = FontWeight.SemiBold, color = colors.onBackground, fontSize = 14.sp)
                    val subtitle = buildString {
                        activity.bodyPartFocus?.let { append(it) }
                        if (activity.exerciseCount > 0) {
                            if (isNotEmpty()) append(", ")
                            append("${activity.exerciseCount} упражнений")
                        }
                    }
                    if (subtitle.isNotEmpty()) {
                        Text(subtitle, color = colors.textSecondary, fontSize = 12.sp)
                    }
                }
                if (activity.isPublicSet) {
                    Text("›", color = colors.textSecondary, fontSize = 20.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            // Action buttons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceVariant)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(16.dp))
                        Text("Поддержать", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onBackground)
                    }
                }
                if (activity.isPublicSet) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceVariant)
                            .clickable(onClick = onOpenSet)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Попробовать", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.onBackground)
                    }
                }
            }
        }
    }
}

@Composable
private fun FriendRequestRow(
    req: FriendRequestDto,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarCircle(req.requesterUsername, req.requesterAvatarUrl)
        Spacer(Modifier.width(12.dp))
        Text(req.requesterUsername, modifier = Modifier.weight(1f), color = colors.onBackground, fontWeight = FontWeight.Medium)
        TextButton(onClick = { onDecline(req.friendshipId) }) {
            Text("Отклонить", color = colors.textSecondary, fontSize = 13.sp)
        }
        TextButton(onClick = { onAccept(req.friendshipId) }) {
            Text("Принять", color = Lime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SentRequestRow(
    req: SentFriendRequestDto,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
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
            Text("Заявка отправлена", fontSize = 12.sp, color = colors.textSecondary)
        }
        TextButton(onClick = { onCancel(req.friendshipId) }) {
            Text("Отменить", color = colors.textSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun SearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<UserSearchResultDto>,
    onViewProfile: (String) -> Unit,
    onSendRequest: (String) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalAppColors.current
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textHint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onBackground),
                cursorBrush = SolidColor(Lime),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Найти пользователя...", color = colors.textHint, style = MaterialTheme.typography.bodyMedium)
                    inner()
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            items(results, key = { it.userId }) { user ->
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
                            "Accepted" -> Text("В друзьях", fontSize = 12.sp, color = Lime)
                            "Pending" -> Text(if (user.isRequester) "Заявка отправлена" else "Хочет дружить", fontSize = 12.sp, color = colors.textSecondary)
                        }
                    }
                    if (user.friendshipStatus == null) {
                        TextButton(onClick = { onSendRequest(user.userId) }) {
                            Text("+ Добавить", color = Lime, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
internal fun AvatarCircle(name: String, avatarUrl: String? = null, size: Int = 40, isLime: Boolean = false) {
    val colors = LocalAppColors.current
    val bg = if (isLime) Color.Black.copy(alpha = 0.2f) else colors.surfaceVariant
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(bg),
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
                color = if (isLime) Color.White else Lime,
                fontWeight = FontWeight.Bold,
                fontSize = (size * 0.38f).sp
            )
        }
    }
}

private fun daysUntilSundayText(): String {
    val today = LocalDate.now()
    val nextSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, nextSunday).toInt()
    return when (days) {
        0 -> "до воскресенья"
        1 -> "1 день до воскресенья"
        else -> "$days дней до воскресенья"
    }
}

private fun timeAgo(isoDate: String): String {
    return try {
        val dt = java.time.OffsetDateTime.parse(isoDate)
        val now = java.time.OffsetDateTime.now()
        val hours = java.time.temporal.ChronoUnit.HOURS.between(dt, now)
        when {
            hours < 1 -> "только что"
            hours < 24 -> "$hours ч. назад"
            hours < 48 -> "вчера"
            else -> "${hours / 24} дн. назад"
        }
    } catch (e: Exception) { "" }
}
