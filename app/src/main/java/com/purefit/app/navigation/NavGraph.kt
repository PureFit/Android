package com.purefit.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.purefit.app.data.api.AuthEventBus
import com.purefit.app.ui.screens.auth.LoginScreen
import com.purefit.app.ui.screens.auth.RegisterScreen
import com.purefit.app.ui.screens.auth.WelcomeScreen
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.purefit.app.ui.screens.main.MainScreen
import com.purefit.app.ui.screens.main.MainViewModel
import com.purefit.app.ui.screens.plan.PlanQuestionnaireScreen
import com.purefit.app.ui.screens.profile.ProfileSetupScreen
import com.purefit.app.ui.screens.profile.AchievementsScreen
import com.purefit.app.ui.screens.session.WorkoutSessionScreen
import com.purefit.app.ui.screens.sets.TrainingSetDetailScreen
import com.purefit.app.ui.screens.social.UserPublicProfileScreen
import com.purefit.app.ui.screens.splash.SplashScreen
import com.purefit.app.MainViewModelHolder

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val REGISTER = "register"
    const val LOGIN = "login"
    const val PROFILE_SETUP = "profile_setup"
    const val PLAN_QUESTIONNAIRE = "plan_questionnaire"
    const val HOME = "home"
    const val ACHIEVEMENTS = "achievements"
    const val TRAINING_DETAIL = "training_set/{setId}?planTrainingId={planTrainingId}"
    const val WORKOUT_SESSION = "workout_session/{setId}?planTrainingId={planTrainingId}"
    const val USER_PROFILE = "user_profile/{userId}"
    fun trainingDetail(setId: String, planTrainingId: String? = null) =
        if (planTrainingId != null) "training_set/$setId?planTrainingId=$planTrainingId"
        else "training_set/$setId"
    fun workoutSession(setId: String, planTrainingId: String? = null) =
        if (planTrainingId != null) "workout_session/$setId?planTrainingId=$planTrainingId"
        else "workout_session/$setId"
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
            PlanQuestionnaireScreen(
                onDone = {
                    mainViewModel.onPlanCreationStarted()
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.PLAN_QUESTIONNAIRE) { inclusive = true }
                    }
                },
                onSkip = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.PLAN_QUESTIONNAIRE) { inclusive = true }
                    }
                }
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
                    navController.navigate(Routes.workoutSession(setId, planTrainingId))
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
                    navController.navigate(Routes.workoutSession(id, ptId))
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
}
