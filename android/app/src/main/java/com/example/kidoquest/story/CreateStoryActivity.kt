package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import com.example.kidoquest.home.AchievementsActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.theme.KidoQuestTheme

class CreateStoryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                CreateStoryScreen(
                    onBack = { finish() },
                    onCreate = {
                        startActivity(Intent(this, StoryPlaybackActivity::class.java))
                    },
                    onLibrary = {
                        startActivity(Intent(this, LibraryActivity::class.java))
                    },
                    onAchievements = {
                        startActivity(Intent(this, AchievementsActivity::class.java))
                    },
                    onProfile = {
                        startActivity(Intent(this, ProfileActivity::class.java))
                    }
                )
            }
        }
    }
}
