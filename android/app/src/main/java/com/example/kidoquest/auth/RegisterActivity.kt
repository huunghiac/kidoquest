package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme

class RegisterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                RegisterScreen(
                    onOpenLogin = {
                        startActivity(Intent(this, LoginActivity::class.java))
                        finish()
                    },
                    onRegister = { name, email -> AuthActions.register(this, name, email) },
                    onSocialLogin = {
                        Toast.makeText(
                            this,
                            R.string.auth_social_not_available,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }
}
