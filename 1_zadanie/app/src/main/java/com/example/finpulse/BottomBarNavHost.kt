package com.example.finpulse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.finpulse.feature.analytics.AnalyticsScreen
import com.example.finpulse.feature.budgets.BudgetsScreen
import com.example.finpulse.feature.dashboard.DashboardScreen
import com.example.finpulse.feature.settings.SettingsScreen
import com.example.finpulse.feature.transactions.AddTransactionSheet
import com.example.finpulse.feature.transactions.TransactionsListScreen

private enum class BottomNavItem(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Главная", Icons.Default.Home),
    BUDGETS("budgets", "Бюджеты", Icons.Default.Star),
    ANALYTICS("analytics", "Аналитика", Icons.Default.Info),
    SETTINGS("settings", "Настройки", Icons.Default.Settings)
}

@Composable
fun BottomBarNavHost(
    biometricEnabled: Boolean,
    onToggleBiometric: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var showAddSheet by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            if (currentRoute != "transactions_list") {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = Color(0xFFE0E0E0))
                    NavigationBar(
                        containerColor = Color.White,
                        tonalElevation = 0.dp
                    ) {
                        BottomNavItem.entries.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.route,
                                onClick = {
                                    if (currentRoute != item.route) {
                                        navController.navigate(item.route) {
                                            popUpTo(BottomNavItem.DASHBOARD.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color(0xFF1976D2),
                                    selectedTextColor = Color(0xFF1976D2),
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = Color.Gray,
                                    unselectedTextColor = Color.Gray
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavItem.DASHBOARD.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(BottomNavItem.DASHBOARD.route) {
                DashboardScreen(
                    onOpenAddTransaction = { showAddSheet = true },
                    onOpenAllTransactions = { navController.navigate("transactions_list") }
                )
            }
            composable("transactions_list") {
                TransactionsListScreen(onBack = { navController.popBackStack() })
            }
            composable(BottomNavItem.BUDGETS.route) {
                BudgetsScreen()
            }
            composable(BottomNavItem.ANALYTICS.route) {
                AnalyticsScreen()
            }
            composable(BottomNavItem.SETTINGS.route) {
                SettingsScreen(
                    biometricEnabled = biometricEnabled,
                    onToggleBiometric = onToggleBiometric
                )
            }
        }
    }

    if (showAddSheet) {
        AddTransactionSheet(onDismiss = { showAddSheet = false })
    }
}