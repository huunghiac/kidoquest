package com.example.kidoquest.home

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.library.LibraryViewModel
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.theme.KidoQuestTheme

class MainActivity : ComponentActivity() {
    private val library by viewModels<LibraryViewModel>()

    override fun onResume() {
        super.onResume()
        library.load()
    }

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
                val libraryState by library.state.collectAsStateWithLifecycle()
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
                    latestStory = libraryState.stories.firstOrNull(),
                    onContinueJourney = { sessionId ->
                        startActivity(Intent(this, CreateStoryActivity::class.java).apply {
                            putExtra(CreateStoryActivity.EXTRA_SESSION_ID, sessionId)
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
