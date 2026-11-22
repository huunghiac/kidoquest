package com.example.kidoquest.auth

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme

class ForgotPasswordActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                ForgotPasswordScreen(
                    onBackToLogin = { finish() },
                    onResetAttempt = {
                        Toast.makeText(
                            this,
                            R.string.auth_reset_not_connected,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }
}
