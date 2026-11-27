package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme
import kotlinx.coroutines.launch

class RegisterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val authRepository = AuthRepository(this)
        setContent {
            KidoQuestTheme {
                var isLoading by remember { mutableStateOf(false) }
                var serverError by remember { mutableStateOf<String?>(null) }

                RegisterScreen(
                    onOpenLogin = {
                        startActivity(Intent(this, LoginActivity::class.java))
                        finish()
                    },
                    onRegister = { name, email, password ->
                        isLoading = true
                        serverError = null
                        lifecycleScope.launch {
                            when (val result = authRepository.signup(name, email, password)) {
                                is AuthResult.Success -> AuthActions.openHome(this@RegisterActivity, result.session)
                                is AuthResult.Error -> {
                                    isLoading = false
                                    serverError = result.message
                                }
                            }
                        }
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
