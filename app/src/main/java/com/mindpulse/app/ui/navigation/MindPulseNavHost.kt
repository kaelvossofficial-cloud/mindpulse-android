package com.mindpulse.app.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
        startDestination = startDestination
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

    Scaffold(
        containerColor = colors.canvas,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = colors.card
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (MainTab.entries[selectedTabIndex]) {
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
