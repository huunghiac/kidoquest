package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.home.AchievementsActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.theme.KidoQuestTheme

class StoryPlaybackActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val displayName = intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        val email = intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        setContent {
            KidoQuestTheme {
                StoryPlaybackHost(
                    displayName = displayName,
                    onHome = { finish() },
                    onLibrary = {
                        startActivity(Intent(this, LibraryActivity::class.java).apply {
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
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
