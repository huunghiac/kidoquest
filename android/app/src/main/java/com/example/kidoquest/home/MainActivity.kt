package com.example.kidoquest.home

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.library.LibraryViewModel
import com.example.kidoquest.profile.AvatarPresets
import com.example.kidoquest.profile.AvatarSelection
import com.example.kidoquest.profile.AvatarStore
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.story.StoryIdeasActivity
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars

class MainActivity : ComponentActivity() {
    private val library by viewModels<LibraryViewModel>()
    private var currentAvatar by mutableStateOf<AvatarSelection>(AvatarPresets.default)
    private var currentDisplayName by mutableStateOf("")

    override fun onResume() {
        super.onResume()
        library.load()
        val session = AuthSessionStore(this).read()
        currentAvatar = AvatarStore(this).read(session?.userId)
        currentDisplayName = session?.displayName?.ifBlank { session.email.substringBefore("@") }
            ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        val session = AuthSessionStore(this).read()
        currentAvatar = AvatarStore(this).read(session?.userId)
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        currentDisplayName = session?.displayName?.ifBlank {
            email.substringBefore("@")
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        setContent {
            KidoQuestTheme {
                val libraryState by library.state.collectAsStateWithLifecycle()
                HomeScreen(
                    displayName = currentDisplayName,
                    avatar = currentAvatar,
                    onProfile = {
                        startActivity(Intent(this, ProfileActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, currentDisplayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                    },
                    onCreateStory = {
                        startActivity(Intent(this, CreateStoryActivity::class.java))
                    },
                    onStartSampleStory = { templateId ->
                        startActivity(
                            Intent(this, CreateStoryActivity::class.java)
                                .putExtra(CreateStoryActivity.EXTRA_TEMPLATE_ID, templateId),
                        )
                    },
                    onExploreStoryIdeas = { startActivity(Intent(this, StoryIdeasActivity::class.java)) },
                    onStartStoryIdea = { ideaId ->
                        startActivity(Intent(this, CreateStoryActivity::class.java)
                            .putExtra(CreateStoryActivity.EXTRA_STORY_IDEA_ID, ideaId))
                    },
                    journeys = libraryState.stories,
                    onContinueJourney = { sessionId ->
                        startActivity(Intent(this, CreateStoryActivity::class.java).apply {
                            putExtra(CreateStoryActivity.EXTRA_SESSION_ID, sessionId)
                        })
                    },
                    onLibrary = {
                        startActivity(Intent(this, LibraryActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, currentDisplayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                    },
                )
            }
        }
    }
}
