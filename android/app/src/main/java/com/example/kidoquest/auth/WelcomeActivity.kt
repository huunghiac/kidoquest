package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.theme.KidoQuestTheme

class WelcomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                WelcomeScreen(
                    onLogin = { startActivity(Intent(this, LoginActivity::class.java)) },
                    onRegister = { startActivity(Intent(this, RegisterActivity::class.java)) }
                )
            }
        }
    }
}
