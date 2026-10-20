package com.gympr.app.ui.screens.placeholder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.TextSecondary

/**
 * Stand-in for tabs not yet built (Diet, Nearby Gyms, Settings). Keeping
 * this as one reusable composable means the bottom nav and screen shell
 * stay consistent while those screens are still being designed/built —
 * swap each call site for a real screen as it's implemented.
 */
@Composable
fun PlaceholderScreen(title: String, currentRoute: String, onNavigate: (String) -> Unit) {
    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = currentRoute, onNavigate = onNavigate) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Text("$title — coming soon", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
