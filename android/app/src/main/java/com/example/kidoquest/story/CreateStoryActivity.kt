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
import com.example.kidoquest.home.AchievementsActivity
import com.example.kidoquest.home.MainActivity
import com.example.kidoquest.library.LibraryActivity
import com.example.kidoquest.profile.ProfileActivity
import com.example.kidoquest.theme.KidoQuestTheme

class CreateStoryActivity : ComponentActivity() {
    private val story by viewModels<PilotStoryViewModel>()
    companion object {
        const val EXTRA_SESSION_ID = "extra_session_id"
    }
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intent.getStringExtra(EXTRA_SESSION_ID)?.takeIf { it.isNotBlank() }?.let(story::openSession)
        setContent {
            KidoQuestTheme {
                val state by story.state.collectAsStateWithLifecycle()
                val questions by story.questions.collectAsStateWithLifecycle()
                val questionSubmitting by story.questionSubmitting.collectAsStateWithLifecycle()
                var showWhy by rememberSaveable { mutableStateOf(false) }
                var showJourney by rememberSaveable { mutableStateOf(false) }
                val current = state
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
                        onBack = { showJourney = false },
                        onOpenScene = { sceneId ->
                            story.openSavedScene(sceneId)
                            showJourney = false
                        },
                        onTryChoice = { sceneId, choiceId ->
                            story.tryAlternative(sceneId, choiceId)
                            showJourney = false
                        },
                        onBackHome = {
                            startActivity(Intent(this@CreateStoryActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            })
                            finish()
                        },
                    )
                } else if (current != null) {
                    PilotStoryScreen(
                        state = current,
                        onBack = { finish() },
                        onRetry = story::retry,
                        onChoose = story::choose,
                        onOpenParent = story::openParent,
                        onOpenJourney = { showJourney = true },
                        onOpenWhy = { showWhy = true },
                        onSessionExpired = {
                            AuthActions.openLogin(this@CreateStoryActivity, sessionExpired = true, expectedUserId = current.accountId)
                        },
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
                if (showWhy && current?.sceneId != null) {
                    ModalBottomSheet(
                        onDismissRequest = { showWhy = false },
                        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    ) {
                        WhyQuestionSheetContent(
                            items = questions,
                            isSubmitting = questionSubmitting,
                            onClose = { showWhy = false },
                            onSubmitQuestion = story::askQuestion,
                        )
                    }
                }
            }
        }
    }
}
