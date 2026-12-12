package com.example.kidoquest.ui

import androidx.activity.ComponentActivity
import androidx.core.view.WindowInsetsControllerCompat

/** Keep system icons readable over the app's light surfaces after edge-to-edge is enabled. */
fun ComponentActivity.configureKidoSystemBars() {
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
}
