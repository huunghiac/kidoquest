package com.example.kidoquest.story

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

@Composable
internal fun ActiveQuestionSheet(
    activity: Activity,
    story: PilotStoryViewModel,
    accountId: String,
    sceneId: String,
    pauseStory: () -> Unit,
    onClose: () -> Unit,
) {
    val items by story.questions.collectAsStateWithLifecycle()
    val submitting by story.questionSubmitting.collectAsStateWithLifecycle()
    val autoReadId by story.autoReadAnswer.collectAsStateWithLifecycle()
    val player = remember(accountId, sceneId) { AnswerAudioPlayer(activity, accountId) }
    val playback by player.state.collectAsStateWithLifecycle()
    val voice = remember(activity, sceneId) { QuestionVoiceInput(activity) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val voiceAction = rememberQuestionVoiceAction(activity, voice) {
        story.clearAutoReadAnswer()
        pauseStory()
        player.stop()
    }
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                story.clearAutoReadAnswer()
                player.stop()
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            story.clearAutoReadAnswer()
            player.release()
        }
    }
    items.forEach { item ->
        val id = item.questionId
        if (id != null && item.audioStatus == AnswerAudioStatus.PENDING) key(id) {
            LaunchedEffect(id, lifecycle) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { story.watchAnswerAudio(id) }
            }
        }
    }
    val ready = items.firstOrNull { it.questionId == autoReadId && it.audioStatus == AnswerAudioStatus.READY }
    LaunchedEffect(ready, voice.listening, voice.processing) {
        if (ready != null && !voice.listening && !voice.processing && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            story.clearAutoReadAnswer()
            pauseStory()
            player.play(ready)
        }
    }
    WhyQuestionSheetContent(
        items = items,
        isSubmitting = submitting,
        onClose = onClose,
        onSubmitQuestion = { story.clearAutoReadAnswer(); story.askQuestion(it) },
        voiceAvailable = voice.available,
        voiceListening = voice.listening,
        voiceProcessing = voice.processing,
        voiceMessage = voice.message,
        voiceDraft = voice.draft,
        onVoiceDraftApplied = voice::clearDraft,
        onVoiceClick = voiceAction,
        activeAnswerId = playback.activeId,
        failedAnswerId = playback.failedId,
        onAnswerAudio = {
            story.clearAutoReadAnswer()
            if (it.questionId == playback.activeId) player.stop()
            else {
                pauseStory()
                player.play(it)
            }
        },
        onRetryAnswerAudio = story::retryAnswerAudio,
    )
}