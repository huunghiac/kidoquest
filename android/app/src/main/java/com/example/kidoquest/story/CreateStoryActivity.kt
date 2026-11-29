package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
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
                val state by story.state.collectAsStateWithLifecycle()
                val current = state
                LaunchedEffect(current?.sessionExpired) {
                    if (current?.sessionExpired == true) {
                        AuthActions.openLogin(this@CreateStoryActivity, sessionExpired = true)
                    }
                }
                if (current != null) {
                    PilotStoryScreen(
                        state = current,
                        onBack = { finish() },
                        onRetry = story::retry,
                        onChoose = story::choose,
                        onOpenParent = story::openParent,
                        audioToken = story::audioToken,
                        refreshAudioToken = story::refreshAudioToken,
                    )
                } else {
                    CreateStoryScreen(
                        onBack = { finish() },
                        onCreate = { name, topic, goal, length ->
                            val theme = when (topic) {
                                R.string.topic_forest -> "forest"
                                R.string.topic_fantasy -> "fantasy"
                                R.string.topic_galaxy, R.string.topic_space -> "galaxy"
                                else -> null
                            }
                            val hasSession = AuthSessionStore(this@CreateStoryActivity).read() != null
                            val apiReady = hasSession && BuildConfig.API_URL.isNotBlank()
                            val pilotReady = !hasSession && BuildConfig.PILOT_URL.isNotBlank() &&
                                (theme == "forest" || theme == "galaxy")
                            when {
                                theme != null && goal == R.string.story_goal_help_friends && (apiReady || pilotReady) ->
                                    story.create(name, theme, maxDepth = length)
                                !apiReady && BuildConfig.PILOT_URL.isBlank() ->
                                    Toast.makeText(this, R.string.pilot_api_not_configured, Toast.LENGTH_LONG).show()
                                else ->
                                    Toast.makeText(this, R.string.pilot_setup_not_supported, Toast.LENGTH_LONG).show()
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
                        },
                    )
                }
            }
        }
    }
}
