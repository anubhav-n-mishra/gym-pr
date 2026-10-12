package com.gympr.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gympr.app.navigation.Routes
import com.gympr.app.ui.components.GymprBottomNav
import com.gympr.app.ui.theme.AccentLime
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.TextPrimary
import com.gympr.app.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    onNavigate: (String) -> Unit,
    userName: String = "",
    userRole: String = ""
) {
    Scaffold(
        containerColor = Background,
        bottomBar = { GymprBottomNav(currentRoute = Routes.SETTINGS, onNavigate = onNavigate) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .padding(padding)
                .padding(20.dp)
        ) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            if (userName.isNotBlank()) {
                Text(
                    text = userName,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(top = 16.dp)
                )
                Text(
                    text = if (userRole == "OWNER") "Gym owner account" else "Member account",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            // Real account/notification settings go here later — this is
            // intentionally the only working control for now.
            Button(
                onClick = onLogout,
                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = Background),
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            ) {
                Text("Log out", fontWeight = FontWeight.Bold)
            }
        }
    }
}
