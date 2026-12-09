package com.mindpulse.app.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mindpulse.app.R
import com.mindpulse.app.ui.components.MindPulseScreenBackdrop
import com.mindpulse.app.ui.screens.battles.BattlesScreen
import com.mindpulse.app.ui.screens.dashboard.DashboardScreen
import com.mindpulse.app.ui.screens.insights.InsightsScreen
import com.mindpulse.app.ui.screens.limits.LimitsScreen
import com.mindpulse.app.ui.screens.onboarding.OnboardingScreen
import com.mindpulse.app.ui.screens.permissions.PermissionsScreen
import com.mindpulse.app.ui.screens.settings.SettingsScreen
import com.mindpulse.app.ui.theme.MindPulseTheme

private object Routes {
    const val ONBOARDING = "onboarding"
    const val PERMISSIONS = "permissions"
    const val PERMISSIONS_FROM_SETTINGS = "permissions_settings"
    const val MAIN = "main"
    const val SETTINGS = "settings"
}

private enum class MainTab(
    val key: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("dashboard", "Home", Icons.Rounded.Home),
    LIMITS("limits", "Limits", Icons.Rounded.Shield),
    BATTLES("battles", "Battles", Icons.Rounded.EmojiEvents),
    INSIGHTS("insights", "Insights", Icons.Rounded.BarChart)
}

@Composable
fun MindPulseNavHost(
    onboardingCompleted: Boolean,
    initialTabKey: String?
) {
    val navController = rememberNavController()
    val startDestination = if (onboardingCompleted) Routes.MAIN else Routes.ONBOARDING

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideInHorizontally(initialOffsetX = { it / 8 }, animationSpec = tween(260)) +
                fadeIn(animationSpec = tween(220))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(180))
        },
        popEnterTransition = {
            slideInHorizontally(initialOffsetX = { -it / 8 }, animationSpec = tween(240)) +
                fadeIn(animationSpec = tween(200))
        },
        popExitTransition = {
            slideOutHorizontally(targetOffsetX = { it / 8 }, animationSpec = tween(220)) +
                fadeOut(animationSpec = tween(180))
        }
    ) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onFinished = {
                    navController.navigate(Routes.PERMISSIONS) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.PERMISSIONS) {
            PermissionsScreen(
                isFromSettings = false,
                onContinue = {
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.PERMISSIONS) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.PERMISSIONS_FROM_SETTINGS) {
            PermissionsScreen(
                isFromSettings = true,
                onContinue = { navController.popBackStack() }
            )
        }

        composable(Routes.MAIN) {
            MainShellScreen(
                initialTabKey = initialTabKey,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS_FROM_SETTINGS) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenPermissions = { navController.navigate(Routes.PERMISSIONS_FROM_SETTINGS) }
            )
        }
    }
}

@Composable
private fun MainShellScreen(
    initialTabKey: String?,
    onOpenSettings: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val colors = MindPulseTheme.colors
    var selectedTabIndex by rememberSaveable {
        val initialIdx = MainTab.entries.indexOfFirst { it.key == initialTabKey }.coerceAtLeast(0)
        mutableIntStateOf(initialIdx)
    }

    LaunchedEffect(initialTabKey) {
        val idx = MainTab.entries.indexOfFirst { it.key == initialTabKey }
        if (idx >= 0) {
            selectedTabIndex = idx
        }
    }

    val activeTab = MainTab.entries[selectedTabIndex]
    val backdropRes = when {
        colors.isDark -> R.drawable.bg_dashboard_dark
        activeTab == MainTab.BATTLES -> R.drawable.bg_battles_arena
        else -> R.drawable.bg_dashboard_light
    }

    MindPulseScreenBackdrop(backgroundRes = backdropRes) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    NavigationBar(
                        containerColor = colors.card.copy(alpha = 0.95f),
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTabIndex == index,
                                onClick = { selectedTabIndex = index },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = colors.cobalt,
                                    selectedTextColor = colors.cobalt,
                                    indicatorColor = colors.cobaltSoft,
                                    unselectedIconColor = colors.inkSecondary,
                                    unselectedTextColor = colors.inkSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Crossfade(
                    targetState = activeTab,
                    animationSpec = tween(durationMillis = 200),
                    label = "mainTabCrossfade"
                ) { currentTab ->
                    when (currentTab) {
                        MainTab.HOME -> DashboardScreen(
                            onOpenSettings = onOpenSettings,
                            onOpenPermissions = onOpenPermissions
                        )
                        MainTab.LIMITS -> LimitsScreen()
                        MainTab.BATTLES -> BattlesScreen()
                        MainTab.INSIGHTS -> InsightsScreen()
                    }
                }
            }
        }
    }
}
