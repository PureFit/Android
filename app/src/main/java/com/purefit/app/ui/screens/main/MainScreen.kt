package com.purefit.app.ui.screens.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.purefit.app.ui.screens.ai.AiTrainerScreen
import com.purefit.app.ui.screens.catalog.CatalogScreen
import com.purefit.app.ui.screens.home.HomeScreen
import com.purefit.app.ui.screens.profile.ProfileScreen
import com.purefit.app.ui.screens.progress.ProgressScreen
import com.purefit.app.ui.theme.Black
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.Surface
import com.purefit.app.ui.theme.SurfaceVariant
import com.purefit.app.ui.theme.TextHint

private data class BottomNavItem(
    val label: String,
    val icon: ImageVector
)

private val navItems = listOf(
    BottomNavItem("Home", Icons.Default.Home),
    BottomNavItem("Progress", Icons.Default.ShowChart),
    BottomNavItem("Catalog", Icons.Default.FitnessCenter),
    BottomNavItem("AI", Icons.Default.SmartToy),
    BottomNavItem("Profile", Icons.Default.Person)
)

@Composable
fun MainScreen(onLogout: () -> Unit = {}) {
    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = Black,
        bottomBar = {
            NavigationBar(
                containerColor = Surface,
                tonalElevation = 0.dp
            ) {
                navItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label
                            )
                        },
                        label = {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Lime,
                            selectedTextColor = Lime,
                            unselectedIconColor = TextHint,
                            unselectedTextColor = TextHint,
                            indicatorColor = SurfaceVariant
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
            when (selectedTab) {
                0 -> HomeScreen()
                1 -> ProgressScreen()
                2 -> CatalogScreen()
                3 -> AiTrainerScreen()
                4 -> ProfileScreen(onLogout = onLogout)
            }
        }
    }
}
