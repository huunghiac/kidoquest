package com.example.kidoquest.story

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoQuestTheme
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

internal object StoryPlaybackSpeed {
    data class Option(val value: Float, val label: String)

    val options = listOf(
        Option(0.5f, "0.5×"), Option(0.75f, "0.75×"), Option(1f, "1×"),
        Option(1.25f, "1.25×"), Option(1.5f, "1.5×"), Option(1.75f, "1.75×"), Option(2f, "2×"),
    )
    private const val PREFERENCES = "story_playback_settings"
    private const val KEY_SPEED = "speed"

    fun read(context: Context): Float {
        val speed = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .getFloat(KEY_SPEED, 1f)
        return options.firstOrNull { it.value == speed }?.value ?: 1f
    }

    fun save(context: Context, speed: Float) {
        if (options.none { it.value == speed }) return
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
            .edit().putFloat(KEY_SPEED, speed).apply()
    }
}

internal data class StoryPlaybackSnapshot(
    val connected: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val sceneLabel: String = "",
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val error: String? = null,
    val progressError: String? = null,
    val sessionExpired: Boolean = false,
)

internal data class StoryPlaybackQueueItem(
    val url: String,
    val mediaId: String,
    val title: String,
    val sceneLabel: String,
)

internal class StoryPlaybackClient(context: Context) {
    private val appContext = context.applicationContext
    private val clientScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableSnapshot = MutableStateFlow(StoryPlaybackSnapshot())
    val snapshot = mutableSnapshot.asStateFlow()
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var released = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            updateSnapshot(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            mutableSnapshot.value = mutableSnapshot.value.copy(
                error = "Chưa phát được giọng đọc. Hãy thử phát lại.",
            )
        }
    }

    fun connect() {
        if (controllerFuture != null || released) return
        clientScope.launch {
            PlaybackSyncStatus.progressError.collect { error ->
                mutableSnapshot.value = mutableSnapshot.value.copy(progressError = error)
            }
        }
        clientScope.launch {
            PlaybackSyncStatus.sessionExpired.collect { expired ->
                mutableSnapshot.value = mutableSnapshot.value.copy(sessionExpired = expired)
            }
        }
        val token = SessionToken(appContext, ComponentName(appContext, StoryPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (released) return@addListener
                try {
                    val connectedController = future.get()
                    controller = connectedController
                    connectedController.addListener(playerListener)
                    updateSnapshot(connectedController)
                } catch (error: ExecutionException) {
                    mutableSnapshot.value = mutableSnapshot.value.copy(
                        error = error.cause?.message ?: "Không kết nối được trình phát.",
                    )
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                    mutableSnapshot.value = mutableSnapshot.value.copy(
                        error = "Kết nối trình phát đã bị gián đoạn.",
                    )
                } catch (cancelled: CancellationException) {
                    if (!released) {
                        mutableSnapshot.value = mutableSnapshot.value.copy(
                            error = "Không thể kết nối với trình phát.",
                        )
                    }
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    fun release() {
        if (released) return
        released = true
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        clientScope.cancel()
    }

    fun setStory(
        url: String,
        mediaId: String,
        title: String,
        sceneLabel: String,
        startPositionMs: Long,
    ) {
        val mediaController = controller ?: return
        val current = mediaController.currentMediaItem
        if (current?.mediaId.matchesStoryMedia(mediaId) && current?.localConfiguration?.uri?.toString() == url) return
        mediaController.pause()
        val item = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(url)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(sceneLabel)
                    .build(),
            )
            .build()
        mediaController.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        mediaController.prepare()
        updateSnapshot(mediaController)
    }

    fun setStoryQueue(items: List<StoryPlaybackQueueItem>) {
        val mediaController = controller ?: return
        if (items.isEmpty()) return
        val playlist = items.map { item ->
            MediaItem.Builder()
                .setMediaId(item.mediaId)
                .setUri(item.url)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.sceneLabel)
                        .build(),
                )
                .build()
        }
        mediaController.setMediaItems(playlist, 0, 0L)
        mediaController.prepare()
        mediaController.play()
        updateSnapshot(mediaController)
    }

    fun playPause() {
        val mediaController = controller ?: return
        if (mediaController.playWhenReady && mediaController.playerError == null &&
            mediaController.playbackState != Player.STATE_ENDED
        ) {
            mediaController.pause()
        } else {
            play()
        }
    }

    fun play() {
        val mediaController = controller ?: return
        if (mediaController.playbackState == Player.STATE_ENDED) mediaController.seekTo(0L)
        if (mediaController.playbackState == Player.STATE_IDLE) mediaController.prepare()
        mediaController.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun replay() {
        controller?.seekTo(0L)
        play()
    }

    fun clearOtherStory(mediaId: String) {
        val mediaController = controller ?: return
        val currentId = mediaController.currentMediaItem?.mediaId ?: return
        if (currentId.matchesStoryMedia(mediaId)) return
        mediaController.pause()
        mediaController.clearMediaItems()
    }

    fun seekTo(positionMs: Long) {
        val mediaController = controller ?: return
        val duration = mediaController.duration
        val maximum = duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0L)
        val requestedPosition = positionMs.coerceAtLeast(0L)
        mediaController.seekTo(maximum?.let { requestedPosition.coerceAtMost(it) } ?: requestedPosition)
        updateSnapshot(mediaController)
    }

    fun seekBackTenSeconds() {
        val mediaController = controller ?: return
        seekTo(mediaController.currentPosition - 10_000L)
    }

    fun setSpeed(speed: Float) {
        val mediaController = controller ?: return
        if (StoryPlaybackSpeed.options.none { it.value == speed }) return
        mediaController.setPlaybackParameters(PlaybackParameters(speed))
        StoryPlaybackSpeed.save(appContext, speed)
        updateSnapshot(mediaController)
    }

    fun refreshSnapshot() {
        controller?.let(::updateSnapshot)
    }

    private fun updateSnapshot(player: Player) {
        val item = player.currentMediaItem
        mutableSnapshot.value = mutableSnapshot.value.copy(
            connected = true,
            mediaId = item?.mediaId,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            sceneLabel = item?.mediaMetadata?.artist?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playerError == null,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            isEnded = player.playbackState == Player.STATE_ENDED,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0L) ?: 0L,
            speed = player.playbackParameters.speed,
            error = if (player.playerError == null) null else mutableSnapshot.value.error,
            progressError = PlaybackSyncStatus.progressError.value,
            sessionExpired = PlaybackSyncStatus.sessionExpired.value,
        )
    }
}

@Composable
internal fun rememberStoryPlaybackClient(enabled: Boolean = true): StoryPlaybackClient {
    val appContext = LocalContext.current.applicationContext
    val client = remember(appContext) { StoryPlaybackClient(appContext) }
    DisposableEffect(client) {
        onDispose(client::release)
    }
    LaunchedEffect(client, enabled) {
        if (enabled) client.connect()
    }
    return client
}

@Composable
internal fun StoryPlaybackMiniPlayer(modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) return
    val context = LocalContext.current
    val client = rememberStoryPlaybackClient()
    val playback by client.snapshot.collectAsStateWithLifecycle()
    LaunchedEffect(client, playback.isPlaying) {
        while (playback.isPlaying) {
            delay(500L)
            client.refreshSnapshot()
        }
    }
    StoryPlaybackMiniPlayerContent(
        playback = playback,
        onPlayPause = client::playPause,
        onSeek = client::seekTo,
        onOpen = playback.mediaId?.toStoryPlaybackDestination()?.let { destination ->
            {
                context.startActivity(
                    Intent(context, CreateStoryActivity::class.java)
                        .putExtra(CreateStoryActivity.EXTRA_SESSION_ID, destination.sessionId)
                        .putExtra(CreateStoryActivity.EXTRA_SCENE_ID, destination.sceneId),
                )
            }
        },
        modifier = modifier,
    )
}

@Composable
internal fun StoryPlaybackMiniPlayerContent(
    playback: StoryPlaybackSnapshot,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onOpen: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (!playback.connected || playback.mediaId == null) return
    val progressError = playback.progressError
    val playButtonDescription = stringResource(
        if (playback.playWhenReady) R.string.playback_pause else R.string.playback_play,
    )
    val openDescription = stringResource(R.string.playback_open_story)

    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .then(if (onOpen != null) Modifier.clickable(onClickLabel = openDescription, onClick = onOpen) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.size(48.dp).semantics {
                        contentDescription = playButtonDescription
                    },
                ) {
                    if (playback.playWhenReady) {
                        Icon(painterResource(R.drawable.ic_pause), contentDescription = null, tint = KidoGreen)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = KidoGreen)
                    }
                }
                Text(
                    text = playback.title,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = formatPlaybackTime(playback.positionMs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (playback.durationMs > 0L) {
                StorySeekBar(
                    mediaId = playback.mediaId,
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeek = onSeek,
                    modifier = Modifier.padding(horizontal = 14.dp),
                )
            }
        }
        val status = playback.error ?: progressError ?: if (playback.isBuffering) {
            stringResource(R.string.playback_buffering)
        } else {
            null
        }
        if (status != null) {
            Text(
                text = status,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                color = if (playback.error != null || progressError != null) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
internal fun StorySeekBar(
    mediaId: String?,
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var scrubFraction by remember(mediaId, durationMs) { mutableStateOf<Float?>(null) }
    val fraction = scrubFraction ?: if (durationMs > 0) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val seekDescription = stringResource(R.string.playback_seek_description)
    val seekPosition = stringResource(
        R.string.playback_seek_position,
        formatPlaybackTime(scrubFraction?.let { (it * durationMs).roundToLong() } ?: positionMs),
        formatPlaybackTime(durationMs),
    )
    Slider(
        value = fraction,
        onValueChange = { scrubFraction = it },
        onValueChangeFinished = {
            scrubFraction?.let { onSeek((it * durationMs).roundToLong()) }
            scrubFraction = null
        },
        enabled = enabled && durationMs > 0,
        modifier = modifier.fillMaxWidth().height(48.dp).semantics {
            contentDescription = seekDescription
            stateDescription = seekPosition
        },
        colors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = KidoGreen,
            activeTrackColor = KidoGreen,
        ),
    )
}

internal fun String?.matchesStoryMedia(other: String): Boolean =
    if (this?.startsWith("kidoquest:") == true && other.startsWith("kidoquest:")) {
        substringBeforeLast(':') == other.substringBeforeLast(':')
    } else {
        this == other
    }

internal data class StoryPlaybackDestination(val sessionId: String, val sceneId: String)

internal fun String.toStoryPlaybackDestination(): StoryPlaybackDestination? {
    val parts = split(':')
    if (parts.size != 5 || parts[0] != "kidoquest" || parts[1].isBlank() ||
        parts[2].isBlank() || parts[3].isBlank() || parts[4].toIntOrNull() == null
    ) return null
    return StoryPlaybackDestination(sessionId = parts[2], sceneId = parts[3])
}

internal fun storyMediaId(
    accountId: String?,
    sessionId: String?,
    sceneId: String?,
    revision: Int,
    usesAccount: Boolean,
): String =
    if (usesAccount && !accountId.isNullOrBlank() && !sessionId.isNullOrBlank() && !sceneId.isNullOrBlank()) {
        "kidoquest:$accountId:$sessionId:$sceneId:$revision"
    } else {
        "pilot:${sceneId.orEmpty()}"
    }

internal fun formatPlaybackTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}

@Preview(showBackground = true)
@Composable
private fun RememberStoryPlaybackClientPreview() {
    KidoQuestTheme {
        val client = rememberStoryPlaybackClient(enabled = false)
        val snapshot by client.snapshot.collectAsStateWithLifecycle()
        Text(
            text = "Story Playback Client (Connected: ${snapshot.connected})",
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun StoryPlaybackMiniPlayerPreview() {
    KidoQuestTheme {
        StoryPlaybackMiniPlayerContent(
            playback = StoryPlaybackSnapshot(
                connected = true,
                mediaId = "sample_story_1",
                title = "Chuyến phiêu lưu của chú thỏ Na",
                isPlaying = true,
                playWhenReady = true,
                positionMs = 45_000L,
                durationMs = 120_000L,
            ),
            onPlayPause = {},
            onSeek = {},
        )
    }
}
