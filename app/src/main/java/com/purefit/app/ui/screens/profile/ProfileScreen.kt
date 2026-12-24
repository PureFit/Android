package com.purefit.app.ui.screens.profile

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import com.purefit.app.R
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.data.local.LangDataStore
import com.purefit.app.ui.screens.auth.buildGoogleSignInClient
import com.purefit.app.ui.screens.auth.getCalendarConnectIntent
import com.purefit.app.ui.theme.*
import java.time.LocalDate
import java.time.Period
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    onLogout: () -> Unit = {},
    onViewAchievements: () -> Unit = {},
    onViewHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val viewModel: ProfileViewModel = viewModel(factory = ProfileViewModel.Factory(context))
    val profileState by viewModel.profileState.collectAsState()
    val colors = LocalAppColors.current

    var showLogoutDialog by remember { mutableStateOf(false) }
    val calendarState by viewModel.calendarState.collectAsState()

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            val serverAuthCode = account.serverAuthCode
            if (serverAuthCode != null) viewModel.connectGoogleCalendar(serverAuthCode)
        } catch (e: ApiException) { }
    }

    val workloadState by viewModel.workloadState.collectAsState()
    val achievementsState by viewModel.achievementsState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadProfile()
        viewModel.loadCalendarStatus()
        viewModel.loadWorkloadStats()
        viewModel.loadAchievements()
    }

    val accent = if (colors.isDark) Lime else LimeDark
    val profile = profileState.profile

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
    ) {
        // ── Hero ──────────────────────────────────────────────────────────────
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.07f), colors.background)
                    )
                )
                .statusBarsPadding()
        ) {
            // Logout button top-right
            IconButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 8.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.80f))
            ) {
                Icon(
                    Icons.Default.Logout,
                    contentDescription = "Logout",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            when {
                profileState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 56.dp, bottom = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Lime, modifier = Modifier.size(32.dp), strokeWidth = 2.dp)
                    }
                }
                profile != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 56.dp, bottom = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HeroAvatar(profile = profile, accent = accent, colors = colors)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            profile.username,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                        Spacer(Modifier.height(8.dp))
                        val levelColor = fitnessLevelColor(profile.fitnessLevel)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(levelColor.copy(alpha = 0.15f))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(
                                profile.fitnessLevel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = levelColor
                            )
                        }
                        Spacer(Modifier.height(22.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            HeroStat("%.1f".format(profile.weightKg), "kg", colors)
                            HeroStatDivider(colors)
                            HeroStat(profile.heightCm.toString(), "cm", colors)
                            HeroStatDivider(colors)
                            HeroStat(calculateAge(profile.dateOfBirth).toString(), stringResource(R.string.profile_unit_yrs), colors)
                        }
                    }
                }
            }
        }

        // ── Body ──────────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 32.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when {
                profileState.error != null -> {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(profileState.error!!, color = Error, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(16.dp))
                            TextButton(onClick = { viewModel.loadProfile() }) { Text(stringResource(R.string.profile_error_retry), color = Lime) }
                        }
                    }
                }
                profile != null -> {
                    // Sex + Fitness level grouped card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card)
                    ) {
                        SexRowInCard(profile.sex, colors)
                        HorizontalDivider(
                            color = colors.surfaceVariant,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        FitnessLevelRowInCard(profile.fitnessLevel, colors)
                    }

                    val bmi = profile.weightKg / ((profile.heightCm / 100.0) * (profile.heightCm / 100.0))
                    BmiCard(bmi = bmi, colors = colors)

                    MuscleWorkloadSection(state = workloadState, colors = colors)
                    AchievementsPreviewSection(
                        state = achievementsState,
                        colors = colors,
                        onViewAll = onViewAchievements
                    )

                    // Settings card: History + Theme toggle + Language
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.card)
                    ) {
                        HistoryRowInCard(colors = colors, onClick = onViewHistory)
                        HorizontalDivider(
                            color = colors.surfaceVariant,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        ThemeToggleRowInCard(colors = colors)
                        HorizontalDivider(
                            color = colors.surfaceVariant,
                            thickness = 1.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LanguageRowInCard(colors = colors)
                    }

                    GoogleCalendarSection(
                        state = calendarState,
                        colors = colors,
                        onConnect = { calendarLauncher.launch(getCalendarConnectIntent(context)) },
                        onDisconnect = { viewModel.disconnectGoogleCalendar() },
                        onToggle = { viewModel.toggleCalendar(it) }
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.profile_logout_title), color = colors.onBackground) },
            text = {
                Text(
                    stringResource(R.string.profile_logout_message),
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { showLogoutDialog = false; buildGoogleSignInClient(context).signOut(); viewModel.logout(onDone = onLogout) },
                    colors = ButtonDefaults.buttonColors(containerColor = Error)
                ) { Text(stringResource(R.string.profile_logout_button), color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.profile_logout_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

// ─── Hero helpers ─────────────────────────────────────────────────────────────

@Composable
private fun HeroAvatar(profile: ProfileDto, accent: Color, colors: AppColors) {
    var showFullscreen by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(100.dp)
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.18f))
            .border(3.dp, accent, CircleShape)
            .then(
                if (!profile.avatarUrl.isNullOrBlank())
                    Modifier.clickable { showFullscreen = true }
                else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!profile.avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = profile.avatarUrl,
                contentDescription = "Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = profile.username.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }

    if (showFullscreen && !profile.avatarUrl.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { showFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A0A0A).copy(alpha = 0.95f))
                    .clickable { showFullscreen = false },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                IconButton(
                    onClick = { showFullscreen = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun HeroStat(value: String, unit: String, colors: AppColors) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 20.dp)
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        Text(unit, fontSize = 12.sp, color = colors.textSecondary)
    }
}

@Composable
private fun HeroStatDivider(colors: AppColors) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(32.dp)
            .background(colors.surfaceVariant)
    )
}

private fun fitnessLevelColor(level: String): Color {
    val levels = listOf("Beginner", "Returning", "Intermediate", "Advanced", "Elite")
    return when (levels.indexOfFirst { it.equals(level, ignoreCase = true) }.coerceAtLeast(0)) {
        0 -> Color(0xFF4FC3F7)
        1 -> Color(0xFF4CAF50)
        2 -> Color(0xFFFFB300)
        3 -> Color(0xFFFF7043)
        4 -> Color(0xFFFF4D4D)
        else -> Lime
    }
}

// ─── Body info rows (flat, inside a shared card) ──────────────────────────────

@Composable
private fun SexRowInCard(sex: String, colors: AppColors) {
    val isMale = sex.equals("Man", ignoreCase = true)
    val label = if (isMale) stringResource(R.string.profile_sex_male) else stringResource(R.string.profile_sex_female)
    val color = if (isMale) Color(0xFF4FC3F7) else Color(0xFFFF80AB)
    val icon = if (isMale) "♂" else "♀"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.profile_sex_label), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(color.copy(alpha = 0.15f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(icon, color = color, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(label, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun FitnessLevelRowInCard(fitnessLevel: String, colors: AppColors) {
    val levels = listOf("Beginner", "Returning", "Intermediate", "Advanced", "Elite")
    val currentIndex = levels.indexOfFirst { it.equals(fitnessLevel, ignoreCase = true) }.coerceAtLeast(0)
    val levelColor = fitnessLevelColor(fitnessLevel)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.profile_fitness_level), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                levels.forEachIndexed { index, _ ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (index <= currentIndex) levelColor else colors.surfaceVariant)
                    )
                }
            }
            Text(fitnessLevel, style = MaterialTheme.typography.bodyMedium, color = levelColor, fontWeight = FontWeight.Medium)
        }
    }
}

// ─── Settings rows (flat, inside a shared card) ───────────────────────────────

@Composable
private fun HistoryRowInCard(colors: AppColors, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Lime.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.FitnessCenter, contentDescription = null, tint = Lime, modifier = Modifier.size(18.dp))
            }
            Text(stringResource(R.string.profile_history_label), color = colors.onBackground, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ThemeToggleRowInCard(colors: AppColors) {
    val isDark by ThemeManager.isDark.collectAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Lime.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                    contentDescription = null,
                    tint = Lime,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(stringResource(R.string.profile_dark_theme), color = colors.onBackground, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(
            checked = isDark,
            onCheckedChange = { ThemeManager.toggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0A0A),
                checkedTrackColor = Lime,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant
            )
        )
    }
}

@Composable
private fun LanguageRowInCard(colors: AppColors) {
    val context = LocalContext.current
    val langDataStore = remember { LangDataStore(context) }
    val currentLang by langDataStore.langFlow.collectAsState(initial = LangDataStore.DEFAULT_LANG)
    val scope = rememberCoroutineScope()

    val options = listOf(
        LangDataStore.LANG_SYSTEM to stringResource(R.string.profile_language_system),
        LangDataStore.LANG_RU to stringResource(R.string.profile_language_ru),
        LangDataStore.LANG_EN to stringResource(R.string.profile_language_en)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Lime.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Language,
                    contentDescription = null,
                    tint = Lime,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(stringResource(R.string.profile_language), color = colors.onBackground, style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (code, label) ->
                val isSelected = currentLang == code
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) Lime else colors.surfaceVariant)
                        .clickable {
                            scope.launch {
                                langDataStore.setLang(code)
                                (context as? Activity)?.recreate()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isSelected) Color(0xFF0A0A0A) else colors.textSecondary
                    )
                }
            }
        }
    }
}

// ─── BMI Card ─────────────────────────────────────────────────────────────────

@Composable
private fun BmiCard(bmi: Double, colors: AppColors) {
    val category = when { bmi < 18.5 -> stringResource(R.string.profile_bmi_underweight); bmi < 25.0 -> stringResource(R.string.profile_bmi_normal); bmi < 30.0 -> stringResource(R.string.profile_bmi_overweight); else -> stringResource(R.string.profile_bmi_obese) }
    val categoryColor = when { bmi < 18.5 -> Color(0xFF4FC3F7); bmi < 25.0 -> Color(0xFF4CAF50); bmi < 30.0 -> Color(0xFFFFB300); else -> Color(0xFFFF4D4D) }
    val position = ((bmi - 10.0) / 30.0).coerceIn(0.0, 1.0).toFloat()
    val gradientColors = listOf(Color(0xFF4FC3F7), Color(0xFF4CAF50), Color(0xFFFFB300), Color(0xFFFF4D4D))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.profile_bmi_label), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("%.1f".format(bmi), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onBackground)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(categoryColor.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(category, style = MaterialTheme.typography.labelSmall, color = categoryColor, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val barWidth = maxWidth
            Column {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Brush.horizontalGradient(gradientColors))
                    )
                    Box(
                        modifier = Modifier
                            .offset(x = barWidth * position - 6.dp)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(colors.onBackground)
                            .border(2.dp, categoryColor, CircleShape)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("10", "18.5", "25", "30", "40").forEach { label ->
                        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textHint, fontSize = 9.sp)
                    }
                }
            }
        }
    }
}

private fun calculateAge(dateOfBirth: String): Int {
    return try { Period.between(LocalDate.parse(dateOfBirth), LocalDate.now()).years } catch (e: Exception) { 0 }
}

// ─── Google Calendar Section ──────────────────────────────────────────────────

@Composable
private fun GoogleCalendarSection(
    state: CalendarState,
    colors: AppColors,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    Column {
        Text(
            stringResource(R.string.profile_integrations),
            style = MaterialTheme.typography.titleSmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp, start = 4.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.card)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (state.isConnected) Lime.copy(alpha = 0.15f) else colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = if (state.isConnected) Lime else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(stringResource(R.string.profile_google_calendar), style = MaterialTheme.typography.titleSmall, color = colors.onBackground)
                        Text(
                            text = when {
                                state.isLoading -> stringResource(R.string.profile_calendar_checking)
                                state.isConnected && state.isActive -> state.connectedEmail ?: stringResource(R.string.profile_calendar_connected)
                                state.isConnected && !state.isActive -> stringResource(R.string.profile_calendar_paused)
                                else -> stringResource(R.string.profile_calendar_not_connected)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.isConnected && state.isActive) Lime else colors.textSecondary
                        )
                        if (state.connectError != null) {
                            Text(state.connectError, style = MaterialTheme.typography.labelSmall, color = Error)
                        }
                    }
                }
                when {
                    state.isLoading || state.isConnecting ->
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Lime, strokeWidth = 2.dp)
                    state.isConnected -> Switch(
                        checked = state.isActive,
                        onCheckedChange = onToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF0A0A0A),
                            checkedTrackColor = Lime,
                            uncheckedThumbColor = colors.textSecondary,
                            uncheckedTrackColor = colors.surfaceVariant
                        )
                    )
                    else -> Button(
                        onClick = onConnect,
                        colors = ButtonDefaults.buttonColors(containerColor = Lime),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Text(stringResource(R.string.profile_calendar_connect), color = Color(0xFF0A0A0A), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (state.isConnected && !state.isLoading && !state.isConnecting) {
                TextButton(onClick = onDisconnect, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.profile_calendar_disconnect), color = Error, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

// ─── Muscle Workload Section ──────────────────────────────────────────────────

@Composable
private fun MuscleWorkloadSection(state: WorkloadUiState, colors: AppColors) {
    if (state.isLoading) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Lime, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        return
    }
    if (state.muscleStats.isEmpty()) return

    val accent = if (colors.isDark) Lime else LimeDark
    var expanded by remember { mutableStateOf(false) }
    var showRaw by remember { mutableStateOf(false) }

    val totalSessions = if (state.muscleStats.size > 1) state.muscleStats.maxOf { it.sessionCount } else state.muscleStats.firstOrNull()?.sessionCount ?: 0
    val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "chevron")

    Column(modifier = Modifier.fillMaxWidth()) {
        // ── Collapsible header ────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(if (expanded) RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 0.dp, bottomEnd = 0.dp) else RoundedCornerShape(18.dp))
                .background(colors.card)
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(stringResource(R.string.profile_muscle_workload), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                Text("$totalSessions ${stringResource(R.string.profile_sessions_tracked)}", fontSize = 11.sp, color = colors.textHint)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (expanded) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant)
                            .clickable { showRaw = !showRaw }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(if (showRaw) stringResource(R.string.profile_volume_pts) else "%", fontSize = 12.sp, color = accent, fontWeight = FontWeight.Bold)
                    }
                }
                Icon(
                    Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronRotation }
                )
            }
        }

        // ── Collapsible content ───────────────────────────────────────────────
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(colors.card)
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = colors.surfaceVariant, thickness = 1.dp)

                if (state.svgLoading) {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Lime, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    }
                } else if (state.muscleSvg != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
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
                                val dark = state.muscleSvg.replace("fill=\"#e0e0e0\"", "fill=\"#2d2d3a\"")
                                val html = """<!DOCTYPE html><html><head>
                                    <meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
                                    <style>* { -webkit-user-select:none; user-select:none; } html,body{margin:0;padding:0;background:transparent;} svg{width:100%;height:auto;display:block;}</style>
                                    </head><body>$dark</body></html>"""
                                wv.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                val sorted = if (showRaw) state.muscleStats.sortedByDescending { it.rawVolume } else state.muscleStats
                val top = sorted.take(6)
                val max = if (showRaw) top.firstOrNull()?.rawVolume?.takeIf { it > 0f } ?: 1f
                          else top.firstOrNull()?.percent?.takeIf { it > 0f } ?: 1f
                top.forEach { stat ->
                    val value = if (showRaw) stat.rawVolume else stat.percent
                    val fraction by animateFloatAsState((value / max).coerceIn(0f, 1f), tween(600), label = "bar_${stat.name}")
                    var pulsing by remember { mutableStateOf(false) }
                    val scale by animateFloatAsState(
                        targetValue = if (pulsing) 1.06f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        finishedListener = { if (pulsing) pulsing = false },
                        label = "pulse_${stat.name}"
                    )
                    Column(
                        modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale).clickable { pulsing = true },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                stat.name.lowercase().replaceFirstChar { it.uppercase() },
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (showRaw) "${"%.0f".format(stat.rawVolume)} ${stringResource(R.string.profile_volume_pts)}" else "${"%.1f".format(stat.percent)}%",
                                fontSize = 12.sp,
                                color = accent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(colors.surfaceVariant)) {
                            Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.4f)))))
                        }
                    }
                }
            }
        }
    }
}

// ─── Achievements Preview Section ─────────────────────────────────────────────

@Composable
private fun AchievementsPreviewSection(
    state: AchievementsUiState,
    colors: AppColors,
    onViewAll: () -> Unit
) {
    if (state.isLoading || state.achievements.isEmpty()) return

    val unlocked = state.achievements.filter { it.isUnlocked }
    val total    = state.achievements.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Lime, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.profile_achievements_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Lime.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("${unlocked.size}/$total", fontSize = 11.sp, color = Lime, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(
                modifier = Modifier.clickable(onClick = onViewAll),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.profile_achievements_view_all), fontSize = 12.sp, color = colors.textSecondary)
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.achievements.sortedByDescending { it.isUnlocked }, key = { it.id }) { achievement ->
                AchievementBubble(achievement = achievement, colors = colors)
            }
        }
    }
}

@Composable
private fun AchievementBubble(achievement: AchievementDto, colors: AppColors) {
    val isUnlocked = achievement.isUnlocked
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.width(64.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (isUnlocked) Lime.copy(alpha = 0.15f) else colors.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (isUnlocked) {
                Text(achievement.iconEmoji ?: "🏆", fontSize = 22.sp)
            } else {
                Text(achievement.iconEmoji ?: "🏆", fontSize = 22.sp, modifier = Modifier.graphicsLayer { alpha = 0.25f })
            }
        }
        Text(
            achievement.name,
            fontSize = 9.sp,
            color = if (isUnlocked) colors.onBackground else colors.textHint,
            fontWeight = if (isUnlocked) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
