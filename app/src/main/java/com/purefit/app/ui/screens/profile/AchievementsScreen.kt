package com.purefit.app.ui.screens.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.purefit.app.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors

@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val state by viewModel.achievementsState.collectAsState()

    LaunchedEffect(Unit) { viewModel.loadAchievements() }

    val colors = LocalAppColors.current
    val unlocked = state.achievements.filter { it.isUnlocked }
    val locked   = state.achievements.filter { !it.isUnlocked }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = null, tint = colors.onBackground)
            }
            Text(
                stringResource(R.string.achievements_title),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.padding(start = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            if (!state.isLoading) {
                Text(
                    "${unlocked.size} / ${state.achievements.size}",
                    fontSize = 13.sp,
                    color = Lime,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
        }

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            state.achievements.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.achievements_no_achievements), color = colors.textHint, fontSize = 14.sp)
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (unlocked.isNotEmpty()) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            SectionLabel("${stringResource(R.string.achievements_unlocked)} · ${unlocked.size}")
                        }
                        items(unlocked, key = { it.id }) { achievement ->
                            AchievementCard(achievement = achievement, index = unlocked.indexOf(achievement))
                        }
                    }
                    if (locked.isNotEmpty()) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            SectionLabel("${stringResource(R.string.achievements_locked)} · ${locked.size}")
                        }
                        items(locked, key = { it.id }) { achievement ->
                            AchievementCard(achievement = achievement, index = locked.indexOf(achievement))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = LocalAppColors.current.textSecondary,
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun AchievementCard(achievement: AchievementDto, index: Int) {
    val colors = LocalAppColors.current
    val isUnlocked = achievement.isUnlocked

    val alpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 300, delayMillis = (index.coerceAtMost(8) * 50)),
        label = "alpha_$index"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp)
            .graphicsLayer { this.alpha = alpha },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Emoji / lock icon
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (isUnlocked) Lime.copy(alpha = 0.15f) else colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (isUnlocked && !achievement.iconEmoji.isNullOrBlank()) {
                Text(achievement.iconEmoji, fontSize = 28.sp)
            } else if (isUnlocked) {
                Text("🏆", fontSize = 28.sp)
            } else {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = colors.textHint,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Text(
            achievement.name,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isUnlocked) colors.onBackground else colors.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            achievement.description,
            fontSize = 11.sp,
            color = colors.textHint,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        if (isUnlocked && achievement.achievedAt != null) {
            Text(
                formatAchievementDate(achievement.achievedAt),
                fontSize = 10.sp,
                color = Lime.copy(alpha = 0.8f),
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun formatAchievementDate(isoDate: String): String {
    return try {
        val ldt = java.time.LocalDateTime.parse(isoDate)
        val formatter = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)
        ldt.format(formatter)
    } catch (e: Exception) {
        isoDate.take(10)
    }
}
