package com.example.kidoquest.story

import android.content.SharedPreferences
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.kidoquest.BuildConfig
import com.example.kidoquest.auth.AuthRepository
import com.example.kidoquest.auth.AuthResult
import com.example.kidoquest.auth.AuthSessionStore
import java.io.InterruptedIOException
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.math.abs

@androidx.annotation.OptIn(UnstableApi::class)
class StoryPlaybackService : MediaSessionService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var progressWriter: PlaybackProgressWriter
    private lateinit var authRepository: AuthRepository
    private lateinit var authSessionStore: AuthSessionStore
    private val currentAccountId = AtomicReference<String?>(null)
    private var progressItem: ProgressItem? = null
    private var lastPositionMs = 0L
    private var lastQueuedPositionMs = -1L
    private var progressTicker: Job? = null
    private val authSessionListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        serviceScope.launch { clearPlaybackForAccountMismatch() }
    }

    override fun onCreate() {
        super.onCreate()
        authRepository = AuthRepository(applicationContext)
        val sourceFactory = DataSource.Factory {
            StoryAudioDataSource(
                apiBaseUrl = BuildConfig.API_URL,
                accessToken = {
                    authRepository.currentSession()
                        ?.takeIf { it.userId == currentAccountId.get() }
                        ?.accessToken
                },
                refresh = refresh@{ failedToken ->
                    try {
                        val expectedAccountId = currentAccountId.get() ?: return@refresh null
                        when (val result = runBlocking { authRepository.refreshSession(failedToken) }) {
                            is AuthResult.Success -> {
                                if (result.session.userId != expectedAccountId) return@refresh null
                                PlaybackSyncStatus.sessionExpired.value = false
                                result.session.accessToken.takeIf { it != failedToken }
                            }
                            is AuthResult.Error -> {
                                if (result.unauthorized) PlaybackSyncStatus.sessionExpired.value = true
                                null
                            }
                        }
                    } catch (cancelled: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw InterruptedIOException("Audio request was cancelled").apply {
                            initCause(cancelled)
                        }
                    } catch (cancelled: CancellationException) {
                        throw InterruptedIOException("Audio request was cancelled").apply {
                            initCause(cancelled)
                        }
                    }
                },
            )
        }
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(sourceFactory))
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.setPlaybackParameters(PlaybackParameters(StoryPlaybackSpeed.read(this)))
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            true,
        )
        player.addListener(createPlayerListener())
        progressWriter = PlaybackProgressWriter(authRepository, serviceScope)
        mediaSession = MediaSession.Builder(this, player).build()
        authSessionStore = AuthSessionStore(applicationContext)
        authSessionStore.registerListener(authSessionListener)
        progressTicker = serviceScope.launch {
            while (isActive) {
                delay(PROGRESS_CHECK_INTERVAL_MS)
                if (clearPlaybackForAccountMismatch()) continue
                lastPositionMs = player.currentPosition.coerceAtLeast(0L)
                enqueueCurrentProgress(force = false)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        progressTicker?.cancel()
        if (::authSessionStore.isInitialized) {
            authSessionStore.unregisterListener(authSessionListener)
        }
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createPlayerListener() = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val previous = progressItem
            if (previous != null && previous.mediaId != mediaItem?.mediaId) {
                progressWriter.enqueue(previous.snapshot(lastPositionMs, isSceneTransition = false))
            }

            progressItem = mediaItem.toProgressItem()
            currentAccountId.set(progressItem?.accountId)
            if (progressItem != null && authRepository.currentSession()?.userId == progressItem?.accountId) {
                PlaybackSyncStatus.sessionExpired.value = false
            }
            lastPositionMs = player.currentPosition.coerceAtLeast(0L)
            lastQueuedPositionMs = -1L
            enqueueCurrentProgress(force = true, isSceneTransition = true)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val mediaChanged = oldPosition.mediaItem?.mediaId != newPosition.mediaItem?.mediaId
            lastPositionMs = if (mediaChanged) {
                oldPosition.positionMs.coerceAtLeast(0L)
            } else {
                newPosition.positionMs.coerceAtLeast(0L)
            }
            if (!mediaChanged && reason == Player.DISCONTINUITY_REASON_SEEK) {
                enqueueCurrentProgress(force = true)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            lastPositionMs = player.currentPosition.coerceAtLeast(0L)
            if (!isPlaying) enqueueCurrentProgress(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            lastPositionMs = player.currentPosition.coerceAtLeast(0L)
            if (playbackState == Player.STATE_ENDED) enqueueCurrentProgress(force = true)
        }
    }

    private fun enqueueCurrentProgress(
        force: Boolean,
        isSceneTransition: Boolean = false,
    ) {
        val item = progressItem ?: return
        val currentPosition = player.currentPosition.coerceAtLeast(0L)
        lastPositionMs = currentPosition
        if (!force && lastQueuedPositionMs >= 0L &&
            abs(currentPosition - lastQueuedPositionMs) < PROGRESS_INTERVAL_MS
        ) {
            return
        }

        progressWriter.enqueue(item.snapshot(currentPosition, isSceneTransition))
        lastQueuedPositionMs = currentPosition
    }

    private fun clearPlaybackForAccountMismatch(): Boolean {
        val activeItem = progressItem ?: return false
        if (authRepository.currentSession()?.userId == activeItem.accountId) return false
        player.pause()
        player.clearMediaItems()
        progressItem = null
        currentAccountId.set(null)
        PlaybackSyncStatus.progressError.value = null
        return true
    }

    private data class ProgressItem(
        val mediaId: String,
        val accountId: String,
        val sessionId: String,
        val sceneId: String,
        val revision: Int,
    ) {
        fun snapshot(positionMs: Long, isSceneTransition: Boolean) = PlaybackProgressSnapshot(
            sessionId = sessionId,
            accountId = accountId,
            sceneId = sceneId,
            positionMs = positionMs,
            revision = revision,
            isSceneTransition = isSceneTransition,
        )
    }

    private fun MediaItem?.toProgressItem(): ProgressItem? {
        val parts = this?.mediaId?.split(':') ?: return null
        if (parts.size != 5 || parts[0] != MEDIA_ID_PREFIX) return null
        val revision = parts[4].toIntOrNull() ?: return null
        return ProgressItem(
            mediaId = mediaId,
            accountId = parts[1],
            sessionId = parts[2],
            sceneId = parts[3],
            revision = revision,
        )
    }

    private companion object {
        const val MEDIA_ID_PREFIX = "kidoquest"
        const val PROGRESS_INTERVAL_MS = 10_000L
        const val PROGRESS_CHECK_INTERVAL_MS = 2_000L
    }
}
