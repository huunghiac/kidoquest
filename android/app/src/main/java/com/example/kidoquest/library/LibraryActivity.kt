package com.example.kidoquest.library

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
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars

class LibraryActivity : ComponentActivity() {
    private val library by viewModels<LibraryViewModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        library.load()
        val session = AuthSessionStore(this).read()
        val email = session?.email ?: intent.getStringExtra(AuthActions.EXTRA_EMAIL).orEmpty()
        val displayName = session?.displayName?.ifBlank {
            email.substringBefore("@")
        } ?: intent.getStringExtra(AuthActions.EXTRA_DISPLAY_NAME).orEmpty()
        setContent {
            KidoQuestTheme {
                val state by library.state.collectAsStateWithLifecycle()
                LibraryScreen(
                    onHome = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                        finish()
                    },
                    onOpenStory = { sessionId ->
                        startActivity(Intent(this, CreateStoryActivity::class.java).apply {
                            putExtra(CreateStoryActivity.EXTRA_SESSION_ID, sessionId)
                        })
                    },
                    onProfile = {
                        startActivity(Intent(this, ProfileActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(AuthActions.EXTRA_DISPLAY_NAME, displayName)
                            putExtra(AuthActions.EXTRA_EMAIL, email)
                        })
                        finish()
                    },
                    stories = state.stories,
                    isLoading = state.loading,
                    loadError = state.error,
                    archived = state.archived,
                    onToggleArchive = { library.load(archived = !state.archived) },
                    onSetArchived = { sessionId -> library.setArchived(sessionId, !state.archived) },
                    onLoadMore = state.nextCursor?.let { { library.load(more = true) } },
                    onReload = { library.load() },
                )
            }
        }
    }
}
