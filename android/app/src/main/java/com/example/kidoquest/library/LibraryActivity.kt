package com.example.kidoquest.library

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.home.AchievementsActivity
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.theme.KidoQuestTheme

class LibraryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = AuthSessionStore(this).read()
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        val displayName = session?.displayName?.ifBlank {
            email.substringBefore("@")
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        setContent {
            KidoQuestTheme {
                LibraryScreen(
                    onHome = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        finish()
                    },
                    onOpenStory = {
                        startActivity(Intent(this, CreateStoryActivity::class.java))
                    },
                    onAchievements = {
                        startActivity(Intent(this, AchievementsActivity::class.java))
                    },
                    onProfile = {
                        startActivity(Intent(this, ProfileActivity::class.java).apply {
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                    }
                )
            }
        }
    }
}
