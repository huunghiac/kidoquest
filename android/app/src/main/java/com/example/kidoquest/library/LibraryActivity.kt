package com.example.kidoquest.library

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
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.story.CreateStoryActivity
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars

class LibraryActivity : ComponentActivity() {
    private val library by viewModels<LibraryViewModel>()
    private var favoriteIds by mutableStateOf<Set<String>>(emptySet())
    private var favoritesOwner = "guest"

    override fun onResume() {
        super.onResume()
        favoritesOwner = AuthSessionStore(this).read()?.userId ?: "guest"
        favoriteIds = getSharedPreferences("library_local_favorites", MODE_PRIVATE)
            .getStringSet("user_$favoritesOwner", emptySet()).orEmpty().toSet()
    }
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
                    favoriteIds = favoriteIds,
                    onToggleFavorite = { id ->
                        val updated = favoriteIds.toMutableSet()
                        if (!updated.add(id)) updated.remove(id)
                        favoriteIds = updated
                        getSharedPreferences("library_local_favorites", MODE_PRIVATE)
                            .edit().putStringSet("user_$favoritesOwner", updated.toSet()).apply()
                    },
                    isLoading = state.loading,
                    loadError = state.error,
                    archived = state.archived,
                    onSetArchived = { sessionId -> library.setArchived(sessionId, !state.archived) },
                    onLoadMore = state.nextCursor?.let { { library.load(more = true) } },
                    onReload = { library.load() },
                )
            }
        }
    }
}
