package com.example.kidoquest.story

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.R
import com.example.kidoquest.auth.AuthActions
import com.example.kidoquest.auth.AuthSessionStore
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.configureKidoSystemBars

class CreateStoryActivity : ComponentActivity() {
    private val story by viewModels<PilotStoryViewModel>()
    private var initialIdeaId: String? = null
    private var favoriteIds by mutableStateOf<Set<String>>(emptySet())
    private var favoritesOwner = "guest"
    companion object {
        const val EXTRA_SESSION_ID = "extra_session_id"
        const val EXTRA_SCENE_ID = "extra_scene_id"
        const val EXTRA_TEMPLATE_ID = "extra_template_id"
        const val EXTRA_STORY_IDEA_ID = "extra_story_idea_id"
    }

    override fun onResume() {
        super.onResume()
        favoritesOwner = AuthSessionStore(this).read()?.userId ?: "guest"
        favoriteIds = getSharedPreferences("library_local_favorites", MODE_PRIVATE)
            .getStringSet("user_$favoritesOwner", emptySet()).orEmpty().toSet()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureKidoSystemBars()
        initialIdeaId = intent.getStringExtra(EXTRA_STORY_IDEA_ID)?.takeIf { it.isNotBlank() }
        if (savedInstanceState == null) {
            val sessionId = intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }
            val sceneId = intent.getStringExtra(EXTRA_SCENE_ID)?.takeIf { it.isNotBlank() }
            val templateId = intent.getStringExtra(EXTRA_TEMPLATE_ID)?.takeIf { it.isNotBlank() }
            when {
                sessionId != null -> story.openSession(sessionId, sceneId)
                templateId != null -> {
                    val template = StoryTemplates.byId(templateId)
                    when {
                        template == null -> {
                            Toast.makeText(this, R.string.story_template_not_found, Toast.LENGTH_LONG).show()
                            finish()
                        }
                        BuildConfig.API_URL.isBlank() -> {
                            Toast.makeText(this, R.string.story_api_not_configured, Toast.LENGTH_LONG).show()
                            finish()
                        }
                        AuthSessionStore(this).read() == null -> {
                            AuthActions.openLogin(this)
                            finish()
                        }
                        else -> story.create(
                            name = template.characterName,
                            theme = template.themeId,
                            maxDepth = 3,
                            goalId = template.goalId,
                            storyTemplateId = template.id,
                            storyTitle = getString(template.titleRes),
                        )
                    }
                }
            }
        }
        setContent {
            KidoQuestTheme {
                val state by story.state.collectAsStateWithLifecycle()
                var showWhy by rememberSaveable { mutableStateOf(false) }
                var showJourney by rememberSaveable { mutableStateOf(false) }
                val current = state
                val storyAudioControls = rememberStoryPlaybackClient(enabled = current != null)
                fun backHome() {
                    startActivity(Intent(this@CreateStoryActivity, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    })
                    finish()
                }
                val journeyVisible = showJourney && current?.sceneId != null && !current.choicePending
                BackHandler(enabled = journeyVisible) { showJourney = false }
                LaunchedEffect(showWhy, current?.sceneId) {
                    if (showWhy && current?.sceneId != null) story.loadQuestions()
                }
                LaunchedEffect(current?.sessionExpired) {
                    if (current?.sessionExpired == true) {
                        AuthActions.openLogin(this@CreateStoryActivity, sessionExpired = true, expectedUserId = current.accountId)
                    }
                }
                if (journeyVisible) {
                    SavedJourneyScreen(
                        storyTitle = current.title ?: "Chuyến phiêu lưu của ${current.name}",
                        themeId = current.themeId,
                        rootSceneId = current.rootSceneId.orEmpty(),
                        currentSceneId = current.sceneId.orEmpty(),
                        scenes = current.scenes,
                        accountId = current.accountId,
                        sessionId = current.sessionId,
                        progressRevision = current.progressRevision,
                        usesAccount = current.usesAccount,
                        onBack = { showJourney = false },
                        onOpenScene = { sceneId ->
                            story.openSavedScene(sceneId)
                            showJourney = false
                        },
                        onTryChoice = { sceneId, choiceId ->
                            story.tryAlternative(sceneId, choiceId)
                            showJourney = false
                        },
                        onBackHome = ::backHome,
                    )
                } else if (current != null) {
                    PilotStoryScreen(
                        state = current,
                        onBack = { finish() },
                        onRetry = story::retry,
                        onChoose = story::choose,
                        onAutoPlayStarted = story::onAutoPlayStarted,
                        onOpenParent = story::openParent,
                        onOpenJourney = { showJourney = true },
                        onOpenWhy = { showWhy = true },
                        onBackHome = ::backHome,
                        otherPanelVisible = showWhy,
                        storyPlayback = storyAudioControls,
                        onSceneActionsShown = story::markSceneActionsShown,
                        autoShownSceneId = current.sceneId?.takeIf { story.hasShownSceneActions(it) },
                        onSessionExpired = {
                            AuthActions.openLogin(this@CreateStoryActivity, sessionExpired = true, expectedUserId = current.accountId)
                        },
                        isFavorite = current.sessionId in favoriteIds,
                        onToggleFavorite = {
                            current.sessionId?.let { sessionId ->
                                val updated = favoriteIds.toMutableSet()
                                if (!updated.add(sessionId)) updated.remove(sessionId)
                                favoriteIds = updated
                                getSharedPreferences("library_local_favorites", MODE_PRIVATE)
                                    .edit().putStringSet("user_$favoritesOwner", updated.toSet()).apply()
                            }
                        },
                    )
                } else {
                    CreateStoryScreen(
                        initialIdeaId = initialIdeaId,
                        onBack = { finish() },
                        onCreate = { name, topic, goal, length, customTopic, customGoal, ideaId ->
                            val theme = when (topic) {
                                R.string.topic_forest -> "forest"
                                R.string.topic_fantasy -> "fantasy"
                                R.string.topic_galaxy, R.string.topic_space -> "galaxy"
                                else -> null
                            }
                            val goalId = when (goal) {
                                R.string.story_goal_help_friends -> "help"
                                R.string.story_goal_sharing -> "sharing"
                                R.string.story_goal_honesty -> "honesty"
                                R.string.story_goal_ask_help -> "ask_help"
                                else -> null
                            }
                            when {
                                BuildConfig.API_URL.isBlank() ->
                                    Toast.makeText(this, R.string.story_api_not_configured, Toast.LENGTH_LONG).show()
                                AuthSessionStore(this).read() == null ->
                                    AuthActions.openLogin(this, sessionExpired = true)
                                theme != null && goalId != null ->
                                    story.create(
                                        name, theme, maxDepth = length, goalId = goalId,
                                        customTheme = customTopic,
                                        customGoal = customGoal,
                                        storyIdeaId = ideaId,
                                    )
                                else ->
                                    Toast.makeText(this, R.string.story_setup_not_supported, Toast.LENGTH_LONG).show()
                            }
                        },
                        onLibrary = {
                            startActivity(Intent(this, LibraryActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            })
                            finish()
                        },
                        onProfile = {
                            startActivity(Intent(this, ProfileActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            })
                            finish()
                        },
                    )
                }
                if (showWhy && current?.sceneId != null && current.accountId != null && !current.sessionExpired) {
                    ModalBottomSheet(
                        onDismissRequest = { showWhy = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    ) {
                        key(current.sessionId, current.sceneId) {
                            ActiveQuestionSheet(
                                activity = this@CreateStoryActivity,
                                story = story,
                                accountId = current.accountId,
                                sceneId = current.sceneId,
                                pauseStory = storyAudioControls::pause,
                                onClose = { showWhy = false },
                            )
                        }
                    }
                }
            }
        }
    }
}
