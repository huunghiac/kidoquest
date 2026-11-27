package com.example.kidoquest.home

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.theme.KidoQuestTheme

class MainActivity : ComponentActivity() {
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
                HomeScreen(
                    displayName = displayName,
                    onProfile = {
                        startActivity(Intent(this, ProfileActivity::class.java).apply {
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                    },
                    onCreateStory = {
                        startActivity(Intent(this, CreateStoryActivity::class.java))
                    },
                    onContinueJourney = {
                        startActivity(Intent(this, CreateStoryActivity::class.java))
                    },
                    onLibrary = {
                        startActivity(Intent(this, LibraryActivity::class.java).apply {
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                    },
                    onAchievements = {
                        startActivity(Intent(this, AchievementsActivity::class.java))
                    }
                )
            }
        }
    }
}
