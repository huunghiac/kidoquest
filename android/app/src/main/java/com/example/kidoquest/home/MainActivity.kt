package com.example.kidoquest.home

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.story.StoryPlaybackActivity
import com.example.kidoquest.theme.KidoQuestTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val displayName = intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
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
                        startActivity(Intent(this, StoryPlaybackActivity::class.java).apply {
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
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
