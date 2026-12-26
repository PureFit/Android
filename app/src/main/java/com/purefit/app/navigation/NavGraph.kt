package com.purefit.app.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.purefit.app.MainViewModelHolder
import com.purefit.app.data.api.AuthEventBus
import com.purefit.app.ui.screens.auth.LoginScreen
import com.purefit.app.ui.screens.auth.RegisterScreen
import com.purefit.app.ui.screens.auth.WelcomeScreen
import com.purefit.app.ui.screens.main.MainScreen
import com.purefit.app.ui.screens.main.MainViewModel
import com.purefit.app.ui.screens.plan.BuildingScreen
import com.purefit.app.ui.screens.plan.PlanQuestionnaireScreen
import com.purefit.app.ui.screens.profile.AchievementsScreen
import com.purefit.app.ui.screens.profile.ProfileSetupScreen
import com.purefit.app.ui.screens.session.WorkoutSessionScreen
import com.purefit.app.ui.screens.sets.TrainingSetDetailScreen
import com.purefit.app.ui.screens.progress.RecoveryScreen
import com.purefit.app.ui.screens.social.UserPublicProfileScreen
import com.purefit.app.ui.screens.splash.SplashScreen
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val REGISTER = "register"
    const val LOGIN = "login"
    const val PROFILE_SETUP = "profile_setup"
    const val PLAN_QUESTIONNAIRE = "plan_questionnaire"
    const val PLAN_BUILDING = "plan_building"
    const val HOME = "home"
    const val ACHIEVEMENTS = "achievements"
    const val TRAINING_DETAIL = "training_set/{setId}?planTrainingId={planTrainingId}"
    const val WORKOUT_SESSION = "workout_session/{setId}?planTrainingId={planTrainingId}"
    const val READY_CHECK = "ready_check/{setId}?planTrainingId={planTrainingId}"
    const val USER_PROFILE = "user_profile/{userId}"
    const val RECOVERY = "recovery"
    fun trainingDetail(setId: String, planTrainingId: String? = null) =
        if (planTrainingId != null) "training_set/$setId?planTrainingId=$planTrainingId"
        else "training_set/$setId"
    fun workoutSession(setId: String, planTrainingId: String? = null) =
        if (planTrainingId != null) "workout_session/$setId?planTrainingId=$planTrainingId"
        else "workout_session/$setId"
    fun readyCheck(setId: String, planTrainingId: String? = null) =
        if (planTrainingId != null) "ready_check/$setId?planTrainingId=$planTrainingId"
        else "ready_check/$setId"
    fun userProfile(userId: String) = "user_profile/$userId"
}

@Composable
fun NavGraph() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(context))
    MainViewModelHolder.viewModel = mainViewModel

    LaunchedEffect(Unit) {
        AuthEventBus.sessionExpired.collect {
            navController.navigate(Routes.WELCOME) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val isGenerating       by mainViewModel.isGenerating.collectAsState()
    val isAnalyzing        by mainViewModel.isAnalyzing.collectAsState()
    val planStatus         by mainViewModel.planStatus.collectAsState()
    val isFailed           by mainViewModel.planGenerationFailed.collectAsState()
    val shouldShowBuilding by mainViewModel.shouldShowBuilding.collectAsState()
    val buildingScreenOpen by mainViewModel.buildingScreenOpen.collectAsState()
    val planRequestJson    by mainViewModel.planRequestJson.collectAsState()
    val cachedSkeletonWeeks by mainViewModel.cachedSkeletonWeeks.collectAsState()

    // Если план был готов до открытия приложения — навигируем на экран сборки
    LaunchedEffect(shouldShowBuilding) {
        if (shouldShowBuilding) {
            navController.navigate(Routes.PLAN_BUILDING) {
                launchSingleTop = true
            }
        }
    }

    // Плашка скрыта на экране сборки, видна на всех остальных экранах
    val pillVisible = !buildingScreenOpen && (isGenerating || isFailed ||
        (planStatus?.status == "Active" && shouldShowBuilding))

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = Routes.SPLASH) {

            composable(Routes.SPLASH) {
                SplashScreen(
                    onLoggedIn = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    },
                    onNeedsProfile = {
                        navController.navigate(Routes.PROFILE_SETUP) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    },
                    onNotLoggedIn = {
                        navController.navigate(Routes.WELCOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.WELCOME) {
                WelcomeScreen(
                    onNavigateToRegister = { navController.navigate(Routes.REGISTER) },
                    onNavigateToLogin = { navController.navigate(Routes.LOGIN) }
                )
            }

            composable(Routes.REGISTER) {
                RegisterScreen(
                    onNavigateToLogin = {
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.REGISTER) { inclusive = true }
                        }
                    },
                    onRegistered = {
                        navController.navigate(Routes.PROFILE_SETUP) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.LOGIN) {
                LoginScreen(
                    onNavigateToRegister = {
                        navController.navigate(Routes.REGISTER) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    },
                    onLoggedIn = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    },
                    onNeedsProfile = {
                        navController.navigate(Routes.PROFILE_SETUP) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.PROFILE_SETUP) {
                ProfileSetupScreen(
                    onProfileCompleted = {
                        navController.navigate(Routes.PLAN_QUESTIONNAIRE) {
                            popUpTo(Routes.PROFILE_SETUP) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.PLAN_QUESTIONNAIRE) {
                val isPro by mainViewModel.isPro.collectAsState()
                PlanQuestionnaireScreen(
                    isPro = isPro == true,
                    onDone = {
                        mainViewModel.onPlanCreationStarted()
                        navController.navigate(Routes.PLAN_BUILDING) {
                            popUpTo(Routes.PLAN_QUESTIONNAIRE) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onSkip = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.PLAN_QUESTIONNAIRE) { inclusive = true }
                        }
                    },
                    onGetCheckoutUrl = { priceId -> mainViewModel.getCheckoutUrl(priceId) }
                )
            }

            composable(Routes.PLAN_BUILDING) {
                BuildingScreen(
                    planStatus          = planStatus,
                    isGenerating        = isGenerating,
                    isAnalyzing         = isAnalyzing,
                    isFailed            = isFailed,
                    cachedSkeletonWeeks = cachedSkeletonWeeks,
                    onPlanReady = {
                        mainViewModel.onPlanOpened()
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.PLAN_BUILDING) { inclusive = true }
                        }
                    },
                    onRetry = {
                        mainViewModel.retryPlanCreation()
                    },
                    onMinimize = {
                        if (!navController.popBackStack()) {
                            navController.navigate(Routes.HOME) {
                                popUpTo(Routes.PLAN_BUILDING) { inclusive = true }
                            }
                        }
                    },
                    onBuildingOpened = { mainViewModel.onBuildingOpened() },
                    onBuildingClosed = { mainViewModel.onBuildingClosed() },
                    planAnswers = planRequestJson
                )
            }

            composable(Routes.HOME) {
                LaunchedEffect(Unit) {
                    mainViewModel.loadPlanStatus()
                    mainViewModel.loadSubscriptionStatus()
                }
                MainScreen(
                    viewModel = mainViewModel,
                    onCreatePlan = {
                        navController.navigate(Routes.PLAN_QUESTIONNAIRE)
                    },
                    onTrainingClick = { trainingId, planTrainingId ->
                        navController.navigate(Routes.trainingDetail(trainingId, planTrainingId))
                    },
                    onStartWorkout = { setId, planTrainingId ->
                        navController.navigate(Routes.readyCheck(setId, planTrainingId))
                    },
                    onViewUserProfile = { userId ->
                        navController.navigate(Routes.userProfile(userId))
                    },
                    onLogout = {
                        navController.navigate(Routes.WELCOME) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                )
            }

            composable(
                route = Routes.TRAINING_DETAIL,
                arguments = listOf(
                    navArgument("setId") { type = NavType.StringType },
                    navArgument("planTrainingId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val setId = backStackEntry.arguments?.getString("setId") ?: return@composable
                val planTrainingId = backStackEntry.arguments?.getString("planTrainingId")
                val sessionRefresh by backStackEntry.savedStateHandle
                    .getStateFlow<Long>("sessionRefresh", 0L)
                    .collectAsState()
                TrainingSetDetailScreen(
                    setId = setId,
                    planTrainingId = planTrainingId,
                    sessionRefreshTrigger = sessionRefresh,
                    onBack = { navController.popBackStack() },
                    onStartWorkout = { id, ptId ->
                        navController.navigate(Routes.readyCheck(id, ptId))
                    },
                    onViewProfile = { userId ->
                        navController.navigate(Routes.userProfile(userId))
                    }
                )
            }

            composable(
                route = Routes.USER_PROFILE,
                arguments = listOf(navArgument("userId") { type = NavType.StringType })
            ) { backStackEntry ->
                val userId = backStackEntry.arguments?.getString("userId") ?: return@composable
                UserPublicProfileScreen(
                    targetUserId = userId,
                    onBack = { navController.popBackStack() },
                    onTrainingClick = { setId, ptId ->
                        navController.navigate(Routes.trainingDetail(setId, ptId))
                    }
                )
            }

            // ── Ready check (pre-workout muscle recovery warning) ──────────────────
            composable(
                route = Routes.READY_CHECK,
                arguments = listOf(
                    navArgument("setId") { type = NavType.StringType },
                    navArgument("planTrainingId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val setId = backStackEntry.arguments?.getString("setId") ?: return@composable
                val planTrainingId = backStackEntry.arguments?.getString("planTrainingId")
                com.purefit.app.ui.screens.session.ReadyCheckScreen(
                    setId = setId,
                    onProceed = {
                        navController.navigate(Routes.workoutSession(setId, planTrainingId)) {
                            popUpTo(Routes.READY_CHECK) { inclusive = true }
                        }
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.RECOVERY) {
                RecoveryScreen(onBack = { navController.popBackStack() })
            }

            composable(
                route = Routes.WORKOUT_SESSION,
                arguments = listOf(
                    navArgument("setId") { type = NavType.StringType },
                    navArgument("planTrainingId") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { backStackEntry ->
                val setId = backStackEntry.arguments?.getString("setId") ?: return@composable
                val planTrainingId = backStackEntry.arguments?.getString("planTrainingId")
                WorkoutSessionScreen(
                    setId = setId,
                    planTrainingId = planTrainingId,
                    onFinish = {
                        mainViewModel.onWorkoutFinished()
                        navController.popBackStack(Routes.HOME, inclusive = false)
                    },
                    onAbandon = {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set("sessionRefresh", System.currentTimeMillis())
                        navController.popBackStack()
                    }
                )
            }
        }

        // ── Плашка сборки плана (поверх всех экранов) ────────────────────────────
        AnimatedVisibility(
            visible = pillVisible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 80.dp),   // выше нижней навигации (~80dp)
            enter = slideInVertically { it } + fadeIn(),
            exit  = slideOutVertically { it } + fadeOut()
        ) {
            BuildingPill(
                planStatus = planStatus,
                isGenerating = isGenerating,
                isFailed = isFailed,
                onClick = {
                    navController.navigate(Routes.PLAN_BUILDING) {
                        launchSingleTop = true
                    }
                }
            )
        }
    }
}

// ── Плашка сборки плана ───────────────────────────────────────────────────────

@Composable
private fun BuildingPill(
    planStatus: com.purefit.app.data.api.models.PlanStatusDto?,
    isGenerating: Boolean,
    isFailed: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current

    val isReady   = planStatus?.status == "Active"
    val bgColor   = if (isReady) Lime else if (isFailed) Color(0xFF3A1A1A) else colors.card
    val textColor = if (isReady) Color(0xFF12160A) else if (isFailed) Color(0xFFFF6B6B) else colors.onBackground

    val pillText = when {
        isFailed                        -> "Ошибка сборки"
        isReady                         -> "План готов"
        planStatus?.status == "ExercisesReady" -> "Финальная проверка..."
        planStatus?.status == "SkeletonReady"  -> "Подбираем упражнения..."
        isGenerating                    -> "Строим план..."
        else                            -> "Собираем план..."
    }

    Row(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .height(48.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Пульс-индикатор
        if (!isReady && !isFailed) {
            val pulse by rememberInfiniteTransitionAlpha()
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Lime.copy(alpha = pulse))
            )
            Spacer(Modifier.width(10.dp))
        }

        Text(
            text = pillText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = if (isReady) "Открыть →" else "Смотреть",
            fontSize = 12.sp,
            color = textColor.copy(alpha = 0.65f)
        )
    }
}

@Composable
private fun rememberInfiniteTransitionAlpha(): androidx.compose.runtime.State<Float> {
    val transition = rememberInfiniteTransition(label = "pill_pulse")
    return transition.animateFloat(
        initialValue = 0.3f,
        targetValue  = 1f,
        animationSpec = infiniteRepeatable(
            tween(800, easing = LinearEasing),
            RepeatMode.Reverse
        ),
        label = "pill_alpha"
    )
}
