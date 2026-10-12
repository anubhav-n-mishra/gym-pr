package com.gympr.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.TextSecondary

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

// Uses Icons from the material-icons-extended artifact (see build.gradle.kts.snippet).
private val navItems = listOf(
    NavItem(Routes.HOME, "Home", Icons.Filled.Home),
    NavItem(Routes.PROGRESS, "Progress", Icons.Filled.EmojiEvents),
    NavItem(Routes.GYMS, "Gyms", Icons.Filled.Place),
    NavItem(Routes.TRAIN, "Train", Icons.Filled.FitnessCenter),
    NavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings)
)

@Composable
fun GymprBottomNav(currentRoute: String?, onNavigate: (String) -> Unit) {
    NavigationBar(containerColor = Background) {
        navItems.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = { if (!selected) onNavigate(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label, style = MaterialTheme.typography.bodySmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = AccentLime,
                    selectedTextColor = AccentLime,
                    unselectedIconColor = TextSecondary,
                    unselectedTextColor = TextSecondary,
                    indicatorColor = Background
                )
            )
        }
    }
}
