package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme
import kotlinx.coroutines.launch

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val authRepository = AuthRepository(this)
        val initialExpired = intent.getBooleanExtra(AuthActions.EXTRA_SESSION_EXPIRED, false)
        setContent {
            KidoQuestTheme {
                var isLoading by remember { mutableStateOf(false) }
                var serverError by remember {
                    mutableStateOf(
                        if (initialExpired) getString(R.string.auth_session_expired) else null,
                    )
                }

                LaunchedEffect(Unit) {
                    if (!initialExpired && authRepository.currentSession() != null && authRepository.isConfigured()) {
                        isLoading = true
                        when (val restored = authRepository.refreshSession()) {
                            is AuthResult.Success -> AuthActions.openHome(this@LoginActivity, restored.session)
                            is AuthResult.Error -> {
                                isLoading = false
                                serverError = if (restored.unauthorized) {
                                    getString(R.string.auth_session_expired)
                                } else {
                                    restored.message
                                }
                            }
                        }
                    }
                }

                LoginScreen(
                    onOpenRegister = {
                        startActivity(Intent(this, RegisterActivity::class.java))
                        finish()
                    },
                    onLogin = { email, password ->
                        isLoading = true
                        serverError = null
                        lifecycleScope.launch {
                            when (val result = authRepository.signin(email, password)) {
                                is AuthResult.Success -> AuthActions.openHome(this@LoginActivity, result.session)
                                is AuthResult.Error -> {
                                    isLoading = false
                                    serverError = result.message
                                }
                            }
                        }
                    },
                    onForgotPassword = {
                        startActivity(Intent(this, ForgotPasswordActivity::class.java))
                    },
                    onSocialLogin = {
                        Toast.makeText(
                            this,
                            R.string.auth_social_not_available,
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    isLoading = isLoading,
                    serverError = serverError,
                    onClearServerError = { serverError = null },
                )
            }
        }
    }
}
