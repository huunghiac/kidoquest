package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.R
import com.example.kidoquest.home.AchievementsActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.theme.KidoQuestTheme

class CreateStoryActivity : ComponentActivity() {
    private val story by viewModels<PilotStoryViewModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidoQuestTheme {
                val state by story.state.collectAsState()
                val current = state
                if (current != null) {
                    PilotStoryScreen(current, onBack = { finish() }, onRetry = story::retry)
                } else CreateStoryScreen(
                    onBack = { finish() },
                    onCreate = { name, topic, goal ->
                        val theme = when (topic) {
                            R.string.topic_forest -> "forest"
                            R.string.topic_space -> "galaxy"
                            else -> null
                        }
                        if (BuildConfig.PILOT_URL.isNotBlank() && theme != null &&
                            goal == R.string.story_goal_help_friends
                        ) {
                            story.create(name, theme)
                        } else {
                            startActivity(Intent(this, StoryPlaybackActivity::class.java))
                        }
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
