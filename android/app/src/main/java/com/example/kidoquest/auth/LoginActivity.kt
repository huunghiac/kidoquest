package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.theme.KidoQuestTheme

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                LoginScreen(
                    onBack = { finish() },
                    onOpenRegister = {
                        startActivity(Intent(this, RegisterActivity::class.java))
                        finish()
                    },
                    onLogin = { email -> AuthActions.login(this, email) }
                )
            }
        }
    }
}
