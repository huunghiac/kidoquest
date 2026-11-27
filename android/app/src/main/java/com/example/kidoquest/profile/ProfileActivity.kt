package com.example.kidoquest.profile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.theme.KidoQuestTheme
import kotlinx.coroutines.launch

class ProfileActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = AuthSessionStore(this).read()
        val authRepository = AuthRepository(this)
        val displayName = session?.displayName?.ifBlank {
            intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        setContent {
            KidoQuestTheme {
                var loggingOut by remember { mutableStateOf(false) }
                ProfileScreen(
                    displayName = displayName,
                    email = email,
                    isConnected = session != null,
                    isLoggingOut = loggingOut,
                    onBack = { finish() },
                    onLogout = {
                        if (loggingOut) return@ProfileScreen
                        loggingOut = true
                        lifecycleScope.launch {
                            authRepository.logout()
                            AuthActions.openLogin(this@ProfileActivity)
                        }
                    },
                )
            }
        }
    }
}
