package com.example.kidoquest.story

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthResult
import java.io.InterruptedIOException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class AnswerPlayback(val activeId: String? = null, val failedId: String? = null)

/** Foreground speech only. Does not register a MediaSession or write story progress. */
@OptIn(UnstableApi::class)
internal class AnswerAudioPlayer(context: Context, private val accountId: String) {
    private val repository = AuthRepository(context.applicationContext)
    private val baseUrl = BuildConfig.API_URL.trimEnd('/')
    private val mutableState = MutableStateFlow(AnswerPlayback())
    val state = mutableState.asStateFlow()
    private val player = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(context).setDataSourceFactory {
            StoryAudioDataSource(baseUrl,
                accessToken = { repository.currentSession()?.takeIf { it.userId == accountId }?.accessToken },
                refresh = { token -> refresh(token) },
            )
        })
        .setHandleAudioBecomingNoisy(true)
        .build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) mutableState.value = AnswerPlayback()
                }

                override fun onPlayerError(error: PlaybackException) {
                    mutableState.value = AnswerPlayback(failedId = currentMediaItem?.mediaId)
                }
            })
        }

    private fun refresh(token: String): String? {
        if (repository.currentSession()?.userId != accountId) return null
        return try {
            (runBlocking { repository.refreshSession(token) } as? AuthResult.Success)?.session
                ?.takeIf { it.userId == accountId }?.accessToken
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Answer playback cancelled").apply { initCause(error) }
        }
    }

    fun play(item: WhyQuestionItem) {
        val id = item.questionId ?: return
        val url = item.audioUrl ?: return
        if (baseUrl.isBlank() || repository.currentSession()?.userId != accountId ||
            !url.startsWith("/api/v1/sessions/") || !url.substringBeforeLast('.').endsWith("/questions/$id/audio")
        ) {
            mutableState.value = AnswerPlayback(failedId = id)
            return
        }
        stop()
        mutableState.value = AnswerPlayback(activeId = id)
        player.setMediaItem(MediaItem.Builder().setMediaId(id).setUri(baseUrl + url).build())
        player.prepare()
        player.play()
    }

    fun stop() {
        player.stop()
        player.clearMediaItems()
        mutableState.value = AnswerPlayback()
    }

    fun release() = player.release()
}