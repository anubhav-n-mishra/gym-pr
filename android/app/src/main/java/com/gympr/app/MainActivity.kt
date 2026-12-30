package com.gympr.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.gympr.app.navigation.GymprNavGraph
import com.gympr.app.ui.theme.Background
import com.gympr.app.ui.theme.GymprTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Apps targeting Android 15+ draw edge to edge. The app is always dark, so ask for
        // light status/navigation bar icons whatever the phone's own theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            GymprTheme {
                Surface(
                    // imePadding: lift everything above the on-screen keyboard
                    modifier = Modifier.fillMaxSize().imePadding(),
                    color = Background
                ) {
                    if (BuildConfig.API_URL.isBlank()) {
                        androidx.compose.material3.Text("Service unavailable. This build has no server configured.")
                    } else {
                        GymprNavGraph()
                    }
                }
            }
        }
    }
}