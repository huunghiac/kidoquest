package com.example.kidoquest.ui

import androidx.activity.ComponentActivity
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Context
import android.graphics.Color
import android.os.Build

/** Keep system icons readable over the app's light surfaces after edge-to-edge is enabled. */
fun ComponentActivity.configureKidoSystemBars(darkMode: Boolean? = null) {
    val isDark = darkMode ?: getSharedPreferences("kidoquest_profile_settings", Context.MODE_PRIVATE)
        .getBoolean("dark_mode", false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = !isDark
        isAppearanceLightNavigationBars = !isDark
    }
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        window.navigationBarColor = if (isDark) Color.rgb(18, 26, 32) else Color.rgb(251, 247, 236)
    }
}
