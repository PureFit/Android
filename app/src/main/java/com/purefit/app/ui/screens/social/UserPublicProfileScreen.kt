package com.purefit.app.ui.screens.social

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.purefit.app.R
import com.purefit.app.data.api.models.UserPublicProfileDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.SocialRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Lime
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import com.purefit.app.ui.theme.LimeDark
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ── ViewModel ─────────────────────────────────────────────────────────────────

class UserPublicProfileViewModel(
    private val targetUserId: String,
    private val repo: SocialRepository,
    private val setRepo: TrainingSetRepository,
    private val exerciseRepo: ExerciseRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _profile = MutableStateFlow<UserPublicProfileDto?>(null)
    val profile: StateFlow<UserPublicProfileDto?> = _profile

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _isMe = MutableStateFlow(false)
    val isMe: StateFlow<Boolean> = _isMe

    private val _muscleSvg = MutableStateFlow<String?>(null)
    val muscleSvg: StateFlow<String?> = _muscleSvg

    private val _svgLoading = MutableStateFlow(false)
    val svgLoading: StateFlow<Boolean> = _svgLoading

    init {
        viewModelScope.launch {
            val currentUserId = tokenDataStore.getUserId()
            _isMe.value = currentUserId != null && currentUserId == targetUserId
        }
        load()
    }

    private fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            val p = repo.getPublicProfile(targetUserId)
            _profile.value = p
            _isLoading.value = false

            val muscleStats = p?.workloadStats?.filter { it.category == "Muscle" } ?: emptyList()
            if (muscleStats.isNotEmpty()) {
                _svgLoading.value = true
                val percentMap = muscleStats.associate { it.name to it.percent }
                _muscleSvg.value = exerciseRepo.getMuscleSvgByPercentages(percentMap)
                _svgLoading.value = false
            }
        }
    }

    fun sendFriendRequest() {
        viewModelScope.launch {
            if (repo.sendFriendRequest(targetUserId)) {
                _profile.value = _profile.value?.copy(friendshipStatus = "Pending", isRequester = true)
            }
        }
    }

    fun removeFriend() {
        viewModelScope.launch {
            if (repo.removeFriend(targetUserId)) {
                _profile.value = _profile.value?.copy(friendshipStatus = null)
            }
        }
    }

    fun voteSet(setId: String, isLike: Boolean) {
        viewModelScope.launch {
            setRepo.voteSet(setId, isLike)
            _profile.value = _profile.value?.let { p ->
                p.copy(publicSets = p.publicSets.map { set ->
                    if (set.id != setId) set
                    else set.applyVoteToggle(isLike)
                })
            }
        }
    }

    class Factory(private val targetUserId: String, private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return UserPublicProfileViewModel(
                targetUserId,
                SocialRepository(tokenDataStore),
                TrainingSetRepository(tokenDataStore),
                ExerciseRepository(tokenDataStore),
                tokenDataStore
            ) as T
        }
    }
}

private fun TrainingSetDto.applyVoteToggle(isLike: Boolean): TrainingSetDto {
    return when {
        userVote == (if (isLike) "Like" else "Dislike") ->
            copy(userVote = null, likesCount = if (isLike) likesCount - 1 else likesCount, dislikesCount = if (!isLike) dislikesCount - 1 else dislikesCount)
        userVote == null ->
            copy(userVote = if (isLike) "Like" else "Dislike", likesCount = if (isLike) likesCount + 1 else likesCount, dislikesCount = if (!isLike) dislikesCount + 1 else dislikesCount)
        else ->
            copy(userVote = if (isLike) "Like" else "Dislike",
                likesCount    = if (isLike) likesCount + 1 else likesCount - 1,
                dislikesCount = if (!isLike) dislikesCount + 1 else dislikesCount - 1)
    }
}

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun UserPublicProfileScreen(
    targetUserId: String,
    onBack: () -> Unit = {},
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val vm: UserPublicProfileViewModel = viewModel(
        factory = UserPublicProfileViewModel.Factory(targetUserId, context)
    )
    val colors = LocalAppColors.current
    val profile by vm.profile.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val isMe by vm.isMe.collectAsState()
    val muscleSvg by vm.muscleSvg.collectAsState()
    val svgLoading by vm.svgLoading.collectAsState()
    var showRaw by remember { mutableStateOf(false) }
    var showMuscleMap by remember { mutableStateOf(false) }
    val accent = if (colors.isDark) Lime else LimeDark

    val profileForMap = profile
    if (showMuscleMap && profileForMap != null) {
        val statsForMap = profileForMap.workloadStats.filter { it.category == "Muscle" }
        if (statsForMap.isNotEmpty()) {
            com.purefit.app.ui.components.MuscleMapSheet(
                data = com.purefit.app.ui.components.MuscleMapData.Load(
                    percentages = statsForMap.associate { it.name to it.percent },
                    subtitle = profileForMap.username,
                    svg = muscleSvg
                ),
                onDismiss = { showMuscleMap = false }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            profile == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.profile_user_not_found), color = colors.textSecondary, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.profile_user_not_exist), color = colors.textHint, fontSize = 13.sp)
                }
            }
            else -> {
                val p = profile!!
                val unlocked = p.achievements.filter { it.isUnlocked }
                val muscleStats = p.workloadStats
                    .filter { it.category == "Muscle" }
                    .sortedByDescending { if (showRaw) it.rawVolume else it.percent }

                LazyColumn(modifier = Modifier.fillMaxSize()) {

                    // ── Hero ──────────────────────────────────────────────────
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.06f), colors.background)
                                    )
                                )
                                .statusBarsPadding()
                                .padding(top = 56.dp, bottom = 32.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                // Avatar
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(CircleShape)
                                        .border(3.dp, accent, CircleShape)
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!p.avatarUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = p.avatarUrl,
                                            contentDescription = p.username,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Text(
                                            p.username.take(1).uppercase(),
                                            fontSize = 36.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accent
                                        )
                                    }
                                }

                                Text(
                                    p.username,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onBackground
                                )

                                // Friend action (hide when viewing own profile)
                                if (!isMe) when (p.friendshipStatus) {
                                    null -> Button(
                                        onClick = vm::sendFriendRequest,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp), tint = Color(0xFF0A0A0A))
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.profile_add_friend), color = Color(0xFF0A0A0A), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    }
                                    "Pending" -> if (p.isRequester) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(colors.surfaceVariant)
                                                .padding(horizontal = 20.dp, vertical = 10.dp)
                                        ) {
                                            Text(stringResource(R.string.profile_request_sent), color = colors.textSecondary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                    "Accepted" -> OutlinedButton(
                                        onClick = vm::removeFriend,
                                        shape = RoundedCornerShape(50),
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, accent),
                                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                                    ) {
                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp), tint = accent)
                                        Spacer(Modifier.width(6.dp))
                                        Text(stringResource(R.string.profile_friends), color = accent, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    }
                                }

                                // Quick stats
                                val totalPts = p.workloadStats.filter { it.category == "Muscle" }.sumOf { it.rawVolume.toDouble() }.toFloat()
                                val statsItems = buildList {
                                    if (totalPts > 0f) add(Pair("%.0f".format(totalPts), "pts"))
                                    if (unlocked.isNotEmpty()) add(Pair(unlocked.size.toString(), "Achievements"))
                                    if (p.publicSets.isNotEmpty()) add(Pair(p.publicSets.size.toString(), "Public Sets"))
                                }
                                if (statsItems.isNotEmpty()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.card.copy(alpha = 0.7f))
                                            .padding(horizontal = 24.dp, vertical = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        statsItems.forEachIndexed { idx, (value, label) ->
                                            if (idx > 0) Box(modifier = Modifier.width(1.dp).height(32.dp).background(colors.surfaceVariant))
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(value, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
                                                Text(label, fontSize = 11.sp, color = colors.textSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Achievements ──────────────────────────────────────────
                    if (unlocked.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
                                PubSectionHeader(stringResource(R.string.profile_achievements), "${unlocked.size}/${p.achievements.size}", accent, colors)
                                Spacer(Modifier.height(12.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(unlocked, key = { it.id }) { ach ->
                                        Column(
                                            modifier = Modifier
                                                .width(76.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(colors.card)
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(ach.iconEmoji ?: "🏆", fontSize = 28.sp)
                                            Text(
                                                ach.name,
                                                fontSize = 9.sp,
                                                color = colors.onBackground,
                                                maxLines = 2,
                                                lineHeight = 12.sp,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ── Muscle Load ───────────────────────────────────────────
                    if (muscleStats.isNotEmpty()) {
                        item {
                            val maxVal = (if (showRaw) muscleStats.firstOrNull()?.rawVolume else muscleStats.firstOrNull()?.percent)
                                ?.takeIf { it > 0f } ?: 1f
                            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 20.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PubSectionHeader(stringResource(R.string.profile_muscle_load), null, accent, colors)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(colors.surfaceVariant)
                                            .clickable { showRaw = !showRaw }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(if (showRaw) "pts" else "%", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))

                                // SVG visualization
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(280.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.card)
                                        .clickable { if (muscleSvg != null) showMuscleMap = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        svgLoading -> CircularProgressIndicator(color = Lime, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                                        muscleSvg != null -> AndroidView(
                                            factory = { ctx ->
                                                android.webkit.WebView(ctx).apply {
                                                    settings.javaScriptEnabled = true
                                                    settings.loadWithOverviewMode = true
                                                    settings.useWideViewPort = true
                                                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                                                    isHorizontalScrollBarEnabled = false
                                                    isVerticalScrollBarEnabled = false
                                                }
                                            },
                                            update = { wv ->
                                                val dark = muscleSvg!!.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                                                val html = """<!DOCTYPE html><html><head>
                                                    <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                                    <style>* { -webkit-user-select:none; user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}</style>
                                                    </head><body>$dark</body></html>"""
                                                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                            },
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    if (muscleSvg != null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(8.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(colors.cardButton),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.OpenInFull,
                                                contentDescription = null,
                                                tint = colors.onBackground,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(colors.card)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    muscleStats.forEach { stat ->
                                        PubStatBar(stat, showRaw, maxVal, accent, colors)
                                    }
                                }
                            }
                        }
                    }

                    // ── Public Sets ───────────────────────────────────────────
                    if (p.publicSets.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 4.dp)) {
                                PubSectionHeader(stringResource(R.string.profile_public_workouts), p.publicSets.size.toString(), accent, colors)
                            }
                        }
                        items(p.publicSets, key = { it.id }) { set ->
                            PubSetCard(
                                set = set,
                                accent = accent,
                                colors = colors,
                                onClick = { onTrainingClick(set.id, null) },
                                onVote = { isLike -> vm.voteSet(set.id, isLike) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(40.dp)) }
                }
            }
        }

        // Fixed back button
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.surface.copy(alpha = 0.80f))
        ) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = colors.onBackground, modifier = Modifier.size(20.dp))
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

@Composable
private fun PubSetCard(
    set: TrainingSetDto,
    accent: Color,
    colors: AppColors,
    onClick: () -> Unit,
    onVote: (Boolean) -> Unit
) {
    val exerciseCount = set.setBlocks.sumOf { it.exerciseEntries.size }
    val blockCount    = set.setBlocks.size
    val likedByMe     = set.userVote == "Like"
    val dislikedByMe  = set.userVote == "Dislike"

    Column(
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(top = 10.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top row: icon + name + chevron
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FitnessCenter, null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(set.name, color = colors.onBackground, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!set.description.isNullOrBlank()) {
                    Text(set.description, fontSize = 12.sp, color = colors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Icon(Icons.Default.ChevronRight, null, tint = colors.textHint, modifier = Modifier.size(18.dp))
        }

        // Tags row
        val tags = listOfNotNull(set.trainingType, set.bodyPartFocus)
        if (tags.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(tag, fontSize = 11.sp, color = accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Stats + like/dislike row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Stat chips
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                PubStatChip("${set.totalSessionsCount} runs", colors)
                if (blockCount > 0) PubStatChip("$blockCount blocks", colors)
                if (exerciseCount > 0) PubStatChip("$exerciseCount exercises", colors)
            }
            // Like / dislike
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (likedByMe) accent.copy(alpha = 0.18f) else colors.surfaceVariant)
                        .clickable { onVote(true) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.ThumbUp, null, tint = if (likedByMe) accent else colors.textSecondary, modifier = Modifier.size(14.dp))
                    Text("${set.likesCount}", fontSize = 12.sp, color = if (likedByMe) accent else colors.textSecondary, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (dislikedByMe) colors.onBackground.copy(alpha = 0.15f) else colors.surfaceVariant)
                        .clickable { onVote(false) }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.ThumbDown, null, tint = if (dislikedByMe) colors.onBackground else colors.textSecondary, modifier = Modifier.size(14.dp))
                    Text("${set.dislikesCount}", fontSize = 12.sp, color = if (dislikedByMe) colors.onBackground else colors.textSecondary, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun PubStatChip(label: String, colors: AppColors) {
    Text(label, fontSize = 11.sp, color = colors.textHint)
}

@Composable
private fun PubSectionHeader(title: String, badge: String?, accent: Color, colors: AppColors) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        if (badge != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(0.15f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(badge, fontSize = 11.sp, color = accent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PubStatBar(stat: WorkloadStatDto, showRaw: Boolean, max: Float, accent: Color, colors: AppColors) {
    val value = if (showRaw) stat.rawVolume else stat.percent
    val label = if (showRaw) "${"%.0f".format(value)} pts" else "${"%.1f".format(value)}%"
    val fraction by animateFloatAsState((value / max).coerceIn(0f, 1f), tween(500), label = "bar_${stat.name}")
    var pulsing by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pulsing) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        finishedListener = { if (pulsing) pulsing = false },
        label = "pulse_${stat.name}"
    )
    Column(
        modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale).clickable { pulsing = true },
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stat.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(colors.surfaceVariant)) {
            Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(Brush.horizontalGradient(listOf(accent, accent.copy(0.45f)))))
        }
    }
}
