package com.example.kidoquest.auth

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.EditText
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R

class RegisterActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_register)

        val nameField = findViewById<EditText>(R.id.register_name)
        val emailField = findViewById<EditText>(R.id.register_email)
        val passwordField = findViewById<EditText>(R.id.register_password)
        val confirmPasswordField = findViewById<EditText>(R.id.register_password_confirm)

        findViewById<View>(R.id.register_back).setOnClickListener { finish() }
        findViewById<View>(R.id.register_open_login).setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
        findViewById<View>(R.id.register_submit).setOnClickListener {
            val name = nameField.text.toString().trim()
            val email = emailField.text.toString().trim()
            val password = passwordField.text.toString()
            val confirmPassword = confirmPasswordField.text.toString()

            when {
                name.isBlank() ->
                    nameField.error = getString(R.string.error_required_name)
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() ->
                    emailField.error = getString(R.string.error_invalid_email)
                password.length < 8 ->
                    passwordField.error = getString(R.string.error_short_password)
                password != confirmPassword ->
                    confirmPasswordField.error = getString(R.string.error_password_mismatch)
                else -> AuthActions.register(this, name, email)
            }
        }
    }
}
