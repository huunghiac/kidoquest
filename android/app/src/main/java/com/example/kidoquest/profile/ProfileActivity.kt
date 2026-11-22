package com.example.kidoquest.profile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.theme.KidoQuestTheme

class ProfileActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val displayName = intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        setContent {
            KidoQuestTheme {
                ProfileScreen(
                    displayName = displayName,
                    email = email,
                    onBack = { finish() },
                    onLogout = { AuthActions.logout(this) }
                )
            }
        }
    }
}
