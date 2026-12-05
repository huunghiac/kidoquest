package com.example.kidoquest.profile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.theme.KidoQuestTheme

class ProfileActivity : ComponentActivity() {
    private val profile by viewModels<ProfileViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = AuthSessionStore(this).read()
        val displayName = session?.displayName?.ifBlank {
            intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        setContent {
            KidoQuestTheme {
                val authState by profile.authState.collectAsStateWithLifecycle()
                LaunchedEffect(authState.logoutCompleted) {
                    if (authState.logoutCompleted) {
                        authState.logoutWarning?.let { warning ->
                            android.widget.Toast.makeText(
                                this@ProfileActivity,
                                warning,
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                        AuthActions.openLogin(this@ProfileActivity)
                    }
                }
                ProfileScreen(
                    displayName = displayName,
                    email = email,
                    isConnected = session != null,
                    isLoggingOut = authState.isLoggingOut,
                    onBack = { finish() },
                    onLogout = profile::logout,
                )
            }
        }
    }
}
