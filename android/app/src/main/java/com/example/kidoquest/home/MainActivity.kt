package com.example.kidoquest.home

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        val displayName = intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        val greetingName = displayName.ifBlank { getString(R.string.default_greeting_name) }
        findViewById<TextView>(R.id.home_user_name).text = "$greetingName!"
        findViewById<TextView>(R.id.profile_button).text =
            greetingName.firstOrNull()?.uppercaseChar()?.toString()
                ?: getString(R.string.default_avatar_letter)

        findViewById<View>(R.id.profile_button).setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java).apply {
                putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                putExtra(AuthActions.EXTRA_EMAIL, email)
            })
        }
        findViewById<View>(R.id.nav_create).setOnClickListener {
            startActivity(Intent(this, CreateStoryActivity::class.java))
        }
        findViewById<View>(R.id.nav_library).setOnClickListener {
            startActivity(Intent(this, LibraryActivity::class.java))
        }
    }
}
