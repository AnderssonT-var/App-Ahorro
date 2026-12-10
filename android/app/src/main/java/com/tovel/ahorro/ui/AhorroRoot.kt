package com.tovel.ahorro.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tovel.ahorro.ui.about.AboutScreen
import com.tovel.ahorro.ui.badges.BadgesScreen
import com.tovel.ahorro.ui.detail.GoalDetailScreen
import com.tovel.ahorro.ui.home.HomeScreen
import com.tovel.ahorro.ui.lock.LockScreen
import com.tovel.ahorro.ui.navigation.AboutRoute
import com.tovel.ahorro.ui.navigation.BadgesRoute
import com.tovel.ahorro.ui.navigation.DetailRoute
import com.tovel.ahorro.ui.navigation.HomeRoute
import com.tovel.ahorro.ui.navigation.OnboardingRoute
import com.tovel.ahorro.ui.navigation.ProRoute
import com.tovel.ahorro.ui.navigation.SettingsRoute
import com.tovel.ahorro.ui.navigation.SharedCreateRoute
import com.tovel.ahorro.ui.navigation.SharedDetailRoute
import com.tovel.ahorro.ui.navigation.WizardRoute
import com.tovel.ahorro.ui.onboarding.OnboardingScreen
import com.tovel.ahorro.ui.pro.ProScreen
import com.tovel.ahorro.ui.settings.SettingsScreen
import com.tovel.ahorro.ui.shared.SharedCreateScreen
import com.tovel.ahorro.ui.shared.SharedDetailScreen
import com.tovel.ahorro.ui.splash.IntroAnimation
import com.tovel.ahorro.ui.theme.AhorroTheme
import com.tovel.ahorro.ui.theme.LocalReduceMotion
import com.tovel.ahorro.ui.theme.Motion
import com.tovel.ahorro.ui.wizard.GoalWizardScreen

@Composable
fun AhorroRoot(state: AppState, viewModel: MainViewModel) {
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    AhorroTheme(mode = state.themeMode, accent = state.accent, font = state.font) {
        val navController = rememberNavController()
        // El destino inicial se fija una sola vez: si cambiara al terminar la bienvenida,
        // el NavHost reiniciaría la pila y se perdería la pantalla recién abierta.
        val startDestination: Any = remember { if (state.onboardingDone) HomeRoute else OnboardingRoute }
        val reduce = LocalReduceMotion.current
        val duration = if (reduce) 0 else Motion.MEDIUM
        // Animación de entrada: solo al abrir la app en frío (no al rotar la pantalla).
        var showIntro by rememberSaveable { mutableStateOf(true) }
        val pendingGoal by viewModel.pendingGoal.collectAsStateWithLifecycle()
        LaunchedEffect(pendingGoal) {
            val id = pendingGoal ?: return@LaunchedEffect
            if (state.onboardingDone) navController.navigate(DetailRoute(id)) { launchSingleTop = true }
            viewModel.consumePendingGoal()
        }
        val pendingShared by viewModel.pendingSharedGoal.collectAsStateWithLifecycle()
        LaunchedEffect(pendingShared) {
            val id = pendingShared ?: return@LaunchedEffect
            if (state.onboardingDone) navController.navigate(SharedDetailRoute(id)) { launchSingleTop = true }
            viewModel.consumePendingShared()
        }
        Box(Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                enterTransition = { fadeIn(tween(duration)) + slideInHorizontally(tween(duration)) { it / 12 } },
                exitTransition = { fadeOut(tween(duration)) },
                popEnterTransition = { fadeIn(tween(duration)) },
                popExitTransition = { fadeOut(tween(duration)) + slideOutHorizontally(tween(duration)) { it / 12 } },
            ) {
                composable<OnboardingRoute> {
                    OnboardingScreen(
                        onFinished = { createGoal ->
                            navController.navigate(HomeRoute) { popUpTo(OnboardingRoute) { inclusive = true } }
                            if (createGoal) navController.navigate(WizardRoute())
                        },
                    )
                }
                composable<HomeRoute> {
                    HomeScreen(
                        onOpenGoal = { navController.navigate(DetailRoute(it)) },
                        onCreateGoal = { navController.navigate(WizardRoute()) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                        onOpenPro = { navController.navigate(ProRoute(it)) },
                        onOpenShared = { navController.navigate(SharedDetailRoute(it)) },
                        onCreateShared = { navController.navigate(SharedCreateRoute) },
                        onOpenBadges = { navController.navigate(BadgesRoute) },
                    )
                }
                composable<BadgesRoute> { BadgesScreen(onBack = { navController.popBackStack() }) }
                composable<SharedCreateRoute> {
                    SharedCreateScreen(
                        onClose = { navController.popBackStack() },
                        onCreated = { id ->
                            navController.popBackStack()
                            navController.navigate(SharedDetailRoute(id, invite = true))
                        },
                    )
                }
                composable<SharedDetailRoute> { entry ->
                    SharedDetailScreen(
                        onBack = { navController.popBackStack() },
                        showInviteFirst = entry.toRoute<SharedDetailRoute>().invite,
                    )
                }
                composable<WizardRoute> { entry ->
                    val route = entry.toRoute<WizardRoute>()
                    GoalWizardScreen(
                        onClose = { navController.popBackStack() },
                        onSaved = { id ->
                            navController.popBackStack()
                            if (route.goalId == -1L) navController.navigate(DetailRoute(id))
                        },
                        onOpenPro = { navController.navigate(ProRoute(it)) },
                    )
                }
                composable<DetailRoute> {
                    GoalDetailScreen(
                        onBack = { navController.popBackStack() },
                        onEdit = { id -> navController.navigate(WizardRoute(id)) },
                        onOpenGoal = { id -> navController.navigate(DetailRoute(id)) { popUpTo<HomeRoute>() } },
                        onOpenPro = { navController.navigate(ProRoute(it)) },
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onOpenPro = { navController.navigate(ProRoute(it)) },
                        onOpenAbout = { navController.navigate(AboutRoute) },
                    )
                }
                composable<ProRoute> { ProScreen(onBack = { navController.popBackStack() }) }
                composable<AboutRoute> { AboutScreen(onBack = { navController.popBackStack() }) }
            }
            AnimatedVisibility(visible = locked && state.biometricEnabled && state.isPro, enter = fadeIn(), exit = fadeOut()) {
                LockScreen(onUnlocked = viewModel::unlock)
            }
            if (showIntro) IntroAnimation(onFinished = { showIntro = false })
        }
    }
}
