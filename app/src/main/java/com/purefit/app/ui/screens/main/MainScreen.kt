package com.purefit.app.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.data.api.models.AchievementDto
import kotlinx.coroutines.delay
import com.purefit.app.ui.screens.ai.AiTrainerScreen
import com.purefit.app.ui.screens.catalog.CatalogScreen
import com.purefit.app.ui.screens.home.HomeScreen
import com.purefit.app.ui.screens.paywall.PaywallScreen
import com.purefit.app.ui.screens.plan.TrainingPlanScreen
import com.purefit.app.ui.screens.profile.AchievementsScreen
import com.purefit.app.ui.screens.profile.ProfileScreen
import com.purefit.app.ui.screens.settings.SettingsScreen
import com.purefit.app.ui.screens.session.SessionHistoryScreen
import com.purefit.app.ui.screens.progress.ProgressScreen
import com.purefit.app.ui.screens.progress.RecoveryScreen
import com.purefit.app.R
import com.purefit.app.ui.screens.social.SocialScreen
import androidx.compose.ui.graphics.Color
import com.purefit.app.ui.theme.AnimatedGradientBackground
import com.purefit.app.ui.theme.DeepAnimatedBackground
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.ThemeManager
import com.purefit.app.ui.theme.ThemeMode

private data class BottomNavItem(val route: String, val labelResId: Int, val icon: ImageVector)

private val baseNavItems = listOf(
    BottomNavItem("Home",    R.string.main_tab_home,    Icons.Default.Home),
    BottomNavItem("Plan",    R.string.main_tab_plan,    Icons.Default.CalendarMonth),
    BottomNavItem("Catalog", R.string.main_tab_catalog, Icons.Default.FitnessCenter),
    BottomNavItem("AI",      R.string.main_tab_ai,      Icons.Default.SmartToy),
    BottomNavItem("Social",  R.string.main_tab_social,  Icons.Default.Group)
)

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onCreatePlan: () -> Unit = {},
    onTrainingClick: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onStartWorkout: (setId: String, planTrainingId: String?) -> Unit = { _, _ -> },
    onViewUserProfile: (userId: String) -> Unit = {},
    onLogout: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val themeMode by ThemeManager.mode.collectAsState()
    val isGradient = themeMode == ThemeMode.GRADIENT

    val hasPlan by viewModel.hasPlan.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val isPro by viewModel.isPro.collectAsState()
    val planGenerationFailed by viewModel.planGenerationFailed.collectAsState()

    val navItems = baseNavItems

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var openSetDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var lastOpenSetDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var setDetailRefreshTrigger by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(openSetDetailId) {
        if (openSetDetailId != null) lastOpenSetDetailId = openSetDetailId
        else if (lastOpenSetDetailId != null) setDetailRefreshTrigger++
    }
    var showProgress by rememberSaveable { mutableStateOf(false) }
    var showRecovery by rememberSaveable { mutableStateOf(false) }
    var showAchievements by rememberSaveable { mutableStateOf(false) }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var showPaywall by rememberSaveable { mutableStateOf(false) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Reload plan when switching to Plan tab
    var planRefreshKey by rememberSaveable { mutableStateOf(0) }
    val workoutFinishCount by viewModel.workoutFinishCount.collectAsState()

    // Reload plan when switching to Plan tab
    LaunchedEffect(selectedTab) {
        val planIdx = navItems.indexOfFirst { it.route == "Plan" }
        if (selectedTab == planIdx && planIdx >= 0) planRefreshKey++
    }
    // Reload plan after finishing a workout (even if already on Plan tab)
    LaunchedEffect(workoutFinishCount) {
        if (workoutFinishCount > 0) planRefreshKey++
    }

    // SignalR — показываем попап когда пришла ачивка (собирается в ViewModel, живёт вне навигации)
    val unlockedAchievement by viewModel.unlockedAchievement.collectAsState()
    LaunchedEffect(unlockedAchievement) {
        if (unlockedAchievement != null) {
            delay(4000)
            viewModel.clearAchievement()
        }
    }

    // Refresh Plan tab content whenever plan status changes (creation or deletion)
    LaunchedEffect(hasPlan) {
        if (hasPlan != null) planRefreshKey++
    }

    BackHandler(enabled = openSetDetailId != null) { openSetDetailId = null }
    BackHandler(enabled = showHistory) { showHistory = false }
    BackHandler(enabled = showAchievements && !showHistory) { showAchievements = false }
    BackHandler(enabled = showProgress && !showAchievements && !showHistory) { showProgress = false }
    BackHandler(enabled = showRecovery && !showProgress && !showAchievements && !showHistory) { showRecovery = false }
    BackHandler(enabled = showSettings && !showProgress && !showAchievements && !showHistory) { showSettings = false }
    BackHandler(enabled = showProfile && !showSettings && !showProgress && !showAchievements && !showHistory) { showProfile = false }

    Box(modifier = Modifier.fillMaxSize()) {
        // Gradient animated background — rendered once, shared across all tabs
        if (isGradient) {
            DeepAnimatedBackground(animate = true, modifier = Modifier.fillMaxSize())
        }
        Scaffold(
            containerColor = if (isGradient) Color.Transparent else colors.background,
            bottomBar = {
                NavigationBar(containerColor = colors.bottomBar, tonalElevation = 0.dp) {
                    navItems.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                val isProGated = item.route == "AI"
                                if (isProGated && isPro != true) {
                                    showPaywall = true
                                } else {
                                    selectedTab = index
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = stringResource(item.labelResId)) },
                            label = { Text(stringResource(item.labelResId), style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Lime,
                                selectedTextColor = Lime,
                                unselectedIconColor = colors.textHint,
                                unselectedTextColor = colors.textHint,
                                indicatorColor = colors.surfaceVariant
                            )
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                val currentRoute = navItems.getOrNull(selectedTab)?.route
                when (currentRoute) {
                    "Home"    -> HomeScreen(
                        showCreatePlan = hasPlan == false && !isGenerating && !planGenerationFailed,
                        isGenerating = isGenerating,
                        generationFailed = planGenerationFailed,
                        onDismissError = { viewModel.dismissGenerationError() },
                        onCreatePlan = { if (isPro != true) showPaywall = true else onCreatePlan() },
                        onNavigateToProgress = { showProgress = true },
                        onNavigateToRecovery = { showRecovery = true },
                        onNavigateToProfile = { showProfile = true },
                        onNavigateToWorkouts = { selectedTab = navItems.indexOfFirst { it.route == "Catalog" }.coerceAtLeast(0) },
                        onTrainingClick = onTrainingClick,
                        reloadTrigger = planRefreshKey
                    )
                    "Plan"    -> TrainingPlanScreen(
                        onTrainingClick = onTrainingClick,
                        onCreatePlan = { if (isPro != true) showPaywall = true else onCreatePlan() },
                        onPlanDeleted = { viewModel.loadPlanStatus() },
                        onGoHome = { selectedTab = 0 },
                        reloadTrigger = planRefreshKey
                    )
                    "Catalog" -> CatalogScreen(
                        onStartWorkout = onStartWorkout,
                        onViewProfile = onViewUserProfile,
                        onSetChanged = { planRefreshKey++ },
                        onOpenSet = { openSetDetailId = it },
                        setDetailRefreshTrigger = setDetailRefreshTrigger
                    )
                    "AI"      -> AiTrainerScreen()
                    "Social"  -> SocialScreen(
                        onViewProfile = onViewUserProfile,
                        onOpenSet = { openSetDetailId = it }
                    )
                }
            }
        }

        if (showProgress) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                ProgressScreen(onBack = { showProgress = false })
            }
        }

        if (showRecovery) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                RecoveryScreen(onBack = { showRecovery = false })
            }
        }

        if (showPaywall) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                PaywallScreen(
                    monthlyPriceId = com.purefit.app.BuildConfig.STRIPE_MONTHLY_PRICE_ID,
                    annualPriceId = com.purefit.app.BuildConfig.STRIPE_ANNUAL_PRICE_ID,
                    onGetCheckoutUrl = { priceId -> viewModel.getCheckoutUrl(priceId) },
                    onDismiss = {
                        showPaywall = false
                        viewModel.loadSubscriptionStatus()
                    }
                )
            }
        }

        if (showProfile) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                ProfileScreen(
                    onLogout = onLogout,
                    onViewAchievements = { showAchievements = true },
                    onViewHistory = { showHistory = true },
                    onNavigateToSettings = { showSettings = true }
                )
            }
        }

        if (showAchievements) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                AchievementsScreen(onBack = { showAchievements = false })
            }
        }

        if (showSettings) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                SettingsScreen(onBack = { showSettings = false })
            }
        }

        // History is opened from Profile — must render after Profile so it draws on top
        if (showHistory) {
            Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                SessionHistoryScreen(onBack = { showHistory = false })
            }
        }

        // ── Workout detail overlay (full-screen, covers bottom nav) ──────────
        AnimatedVisibility(
            visible = openSetDetailId != null,
            modifier = Modifier.fillMaxSize(),
            enter = slideInVertically(animationSpec = tween(360)) { it },
            exit  = slideOutVertically(animationSpec = tween(300)) { it }
        ) {
            lastOpenSetDetailId?.let { id ->
                Box(modifier = Modifier.fillMaxSize().background(colors.screenBackground)) {
                    com.purefit.app.ui.screens.sets.TrainingSetDetailScreen(
                        setId = id,
                        onBack = { openSetDetailId = null },
                        onStartWorkout = onStartWorkout,
                        onViewProfile  = onViewUserProfile
                    )
                }
            }
        }

        // Achievement unlock toast — поверх всего
        AnimatedVisibility(
            visible = unlockedAchievement != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            unlockedAchievement?.let { AchievementToast(it) }
        }
    }
}

@Composable
private fun AchievementToast(achievement: AchievementDto) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(achievement.iconEmoji ?: "🏆", fontSize = 32.sp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                stringResource(R.string.main_achievement_unlocked),
                fontSize = 11.sp,
                color = Lime,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                achievement.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground
            )
            Text(
                achievement.description,
                fontSize = 11.sp,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}
