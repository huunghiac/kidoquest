package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.theme.KidoQuestTheme

class RegisterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                RegisterScreen(
                    onBack = { finish() },
                    onOpenLogin = {
                        startActivity(Intent(this, LoginActivity::class.java))
                        finish()
                    },
                    onRegister = { name, email -> AuthActions.register(this, name, email) }
                )
            }
        }
    }
}
