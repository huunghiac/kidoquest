package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_login)

        val emailField = findViewById<EditText>(R.id.login_email)
        val passwordField = findViewById<EditText>(R.id.login_password)

        findViewById<View>(R.id.login_back).setOnClickListener { finish() }
        findViewById<View>(R.id.login_open_register).setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.login_submit).setOnClickListener {
            val email = emailField.text.toString().trim()
            val password = passwordField.text.toString()

            when {
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    emailField.error = getString(R.string.error_invalid_email)
                password.isBlank() ->
                    passwordField.error = getString(R.string.error_required_password)
                else -> AuthActions.login(this, email)
            }
        }
    }
}
