package com.example.kidoquest.profile

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthActions

class ProfileActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_profile)

        val displayName = intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()

        findViewById<TextView>(R.id.profile_name).text =
            displayName.ifBlank { getString(R.string.default_profile_name) }
        findViewById<TextView>(R.id.profile_email).text =
            email.ifBlank { getString(R.string.default_profile_email) }

        findViewById<View>(R.id.profile_back).setOnClickListener { finish() }
        findViewById<View>(R.id.profile_logout).setOnClickListener {
            AuthActions.logout(this)
        }
    }
}
