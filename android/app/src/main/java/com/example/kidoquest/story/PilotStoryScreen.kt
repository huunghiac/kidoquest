package com.example.kidoquest.story

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.StorySceneBanner
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.InterruptedIOException

@Composable
fun PilotStoryScreen(
    state: PilotStoryState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit = {},
    onOpenParent: () -> Unit = {},
    audioToken: () -> String? = { null },
    refreshAudioToken: suspend (String) -> String? = { null },
) {
    val scroll = rememberScrollState()
    LaunchedEffect(state.sceneId) { scroll.scrollTo(0) }
    Column(
        Modifier.fillMaxSize()
            .background(KidoCream)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        PilotStoryTopBar(onBack)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp),
        ) {
            PilotStoryIllustration(
                title = state.title ?: "Chuyến phiêu lưu của ${state.name}",
                themeId = state.themeId,
                depth = state.depth,
                maxDepth = state.maxDepth,
            )
            if (state.parentSceneId != null) {
                TextButton(onClick = onOpenParent, enabled = !state.choicePending) {
                    Text("Về cảnh trước")
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    "Chuyến phiêu lưu của ${state.name}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = KidoInk,
                )
                if (state.text == null && state.error == null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text("Đang viết truyện…")
                        }
                    }
                }
                state.text?.let { story ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    ) {
                        Text(
                            text = story,
                            modifier = Modifier.padding(18.dp),
                            color = KidoInk,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.25f),
                        )
                    }
                }
                if (state.isEnding) {
                    Text("Hành trình đã kết thúc", style = MaterialTheme.typography.titleMedium, color = KidoGreen)
                } else if (state.choices.isNotEmpty()) {
                    Text("Hai lựa chọn cho cảnh này", style = MaterialTheme.typography.titleMedium, color = KidoInk)
                    state.choices.forEachIndexed { index, choice ->
                        if (state.usesAccount) {
                            Button(
                                onClick = { onChoose(choice.id) },
                                enabled = !state.choicePending && !state.sessionExpired,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                            ) {
                                Text("${index + 1}. ${choice.label}")
                            }
                        } else {
                            Text("${index + 1}. ${choice.label}", color = KidoInk)
                        }
                    }
                }
                if (state.choicePending) {
                    Text("Đang mở cảnh…", color = KidoBlue)
                }
                state.error?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                if (state.canRetry) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text("Thử lại")
                    }
                }
            }
        }
        if (!state.choicePending) {
            when {
                state.audioUrl != null -> PilotAudio(
                    state.audioUrl, state.usesAccount, audioToken, refreshAudioToken,
                )
                state.audioPending -> AudioPendingCard()
                state.textSavedAudioDeferred -> TextSavedAudioDeferredCard()
            }
        }
    }
}

@Composable
private fun TextSavedAudioDeferredCard() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Text(
            text = stringResource(R.string.story_text_saved_audio_pending),
            modifier = Modifier.padding(16.dp),
            color = KidoBlue,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun PilotStoryTopBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF42BDEB), Color(0xFF9BE6EF), Color(0xFF62C56F)),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onBack,
            contentPadding = ButtonDefaults.ContentPadding,
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.9f),
                contentColor = KidoInk,
            ),
        ) {
            Text(stringResource(R.string.back_button))
        }
        Spacer(Modifier.weight(1f))
        Text(
            "KIDOQUEST",
            color = KidoInk,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PilotStoryIllustration(title: String, themeId: String?, depth: Int, maxDepth: Int) {
    StorySceneBanner(
        title = title,
        themeId = themeId,
        progressLabel = "Cảnh $depth / $maxDepth",
        goalLabel = stringResource(R.string.story_goal_help_short),
        overrideCoverRes = if (themeId == null) R.drawable.cover_turtle_journey else null,
    )
}

@Composable
private fun AudioPendingCard() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp))
            Text("Đang tạo giọng đọc…", color = KidoBlue)
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PilotAudio(
    url: String,
    usesAccount: Boolean,
    audioToken: () -> String?,
    refreshAudioToken: suspend (String) -> String?,
) {
    if (LocalInspectionMode.current) {
        PilotAudioCard(
            playing = false,
            positionMs = 32_000L,
            durationMs = 120_000L,
            speedLabel = "1.0x",
            playerAvailable = true,
            error = null,
            onPlayPause = {},
            onRewind = {},
            onSeek = {},
            onSpeed = {},
        )
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(url) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    var positionMs by remember(url) { mutableLongStateOf(0L) }
    var durationMs by remember(url) { mutableLongStateOf(0L) }
    var speedIndex by remember(url) { mutableStateOf(1) }
    val speeds = listOf(0.8f, 1f, 1.2f)
    val speedLabels = listOf("0.8x", "1.0x", "1.2x")

    DisposableEffect(url, context, lifecycle) {
        val audio = ExoPlayer.Builder(context.applicationContext).build()
        audio.setAudioAttributes(AudioAttributes.DEFAULT, true)
        val item = MediaItem.fromUri(url)
        if (usesAccount) {
            val source = DataSource.Factory {
                StoryAudioDataSource(url, audioToken) { failedToken ->
                    // Media3 calls DataSource.open on its loader thread.
                    try {
                        runBlocking { refreshAudioToken(failedToken) }
                    } catch (error: InterruptedException) {
                        throw InterruptedIOException("Audio request was cancelled").apply { initCause(error) }
                    }
                }
            }
            audio.setMediaSource(ProgressiveMediaSource.Factory(source).createMediaSource(item))
        } else {
            audio.setMediaItem(item)
        }
        audio.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) Log.i("KidoQuestPilot", "MP3 playback started")
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val duration = audio.duration
                if (duration != C.TIME_UNSET) durationMs = duration.coerceAtLeast(0L)
                positionMs = audio.currentPosition.coerceAtLeast(0L)
                if (playbackState == Player.STATE_ENDED) playing = false
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        })
        player = audio
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) audio.pause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player = null
            audio.release()
        }
    }

    LaunchedEffect(player, playing) {
        val audio = player ?: return@LaunchedEffect
        while (playing) {
            val duration = audio.duration
            if (duration != C.TIME_UNSET) durationMs = duration.coerceAtLeast(0L)
            positionMs = audio.currentPosition.coerceAtLeast(0L)
            delay(500L)
        }
    }

    PilotAudioCard(
        playing = playing,
        positionMs = positionMs,
        durationMs = durationMs,
        speedLabel = speedLabels[speedIndex],
        playerAvailable = player != null,
        error = if (failed) "Chưa phát được MP3. Bấm Phát để thử lại." else null,
        onPlayPause = {
            player?.let { audio ->
                if (playing) {
                    audio.pause()
                } else {
                    failed = false
                    if (audio.playbackState == Player.STATE_ENDED) audio.seekTo(0)
                    if (audio.playbackState == Player.STATE_IDLE) audio.prepare()
                    audio.play()
                }
            }
        },
        onRewind = {
            player?.let { audio ->
                audio.seekTo((audio.currentPosition - 10_000L).coerceAtLeast(0L))
            }
        },
        onSeek = { fraction ->
            if (durationMs > 0) {
                val target = (fraction * durationMs).toLong().coerceIn(0L, durationMs)
                player?.seekTo(target)
                positionMs = target
            }
        },
        onSpeed = {
            speedIndex = (speedIndex + 1) % speeds.size
            player?.setPlaybackParameters(PlaybackParameters(speeds[speedIndex]))
        },
    )
}

@Composable
private fun PilotAudioCard(
    playing: Boolean,
    positionMs: Long,
    durationMs: Long,
    speedLabel: String,
    playerAvailable: Boolean,
    error: String?,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onSeek: (Float) -> Unit,
    onSpeed: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                "Nghe truyện",
                color = KidoBlue,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Slider(
                value = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                onValueChange = onSeek,
                enabled = playerAvailable && durationMs > 0,
                modifier = Modifier.fillMaxWidth().height(36.dp),
                colors = SliderDefaults.colors(
                    thumbColor = KidoGreen,
                    activeTrackColor = KidoGreen,
                    inactiveTrackColor = KidoGreenLight,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatPlaybackTime(positionMs), style = MaterialTheme.typography.labelSmall)
                Text(formatPlaybackTime(durationMs), style = MaterialTheme.typography.labelSmall)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRewind, enabled = playerAvailable) {
                    Text("↶ 10 giây", color = KidoBlue)
                }
                Button(
                    onClick = onPlayPause,
                    enabled = playerAvailable,
                    modifier = Modifier.size(width = 112.dp, height = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                ) {
                    Text(if (playing) "Tạm dừng" else "Phát")
                }
                TextButton(onClick = onSpeed, enabled = playerAvailable) {
                    Text(speedLabel, color = KidoBlue)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

private fun formatPlaybackTime(milliseconds: Long): String {
    val totalSeconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
}

@Preview(showBackground = true)
@Composable
private fun PilotStoryScreenPreview() {
    KidoQuestTheme {
        PilotStoryScreen(
            state = PilotStoryState(
                name = "Bé Na",
                text = "Ngày xửa ngày xưa, trong một khu rừng xanh tươi có một chú thỏ nhỏ xinh xắn tên là Na...",
                choices = listOf(
                    StoryChoice("left", "Đi theo lối mòn bên trái"),
                    StoryChoice("right", "Khám phá hang động bí ẩn bên phải"),
                ),
                audioUrl = "https://example.com/audio.mp3",
            ),
            onBack = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Đang tạo truyện", showBackground = true)
@Composable
private fun PilotStoryLoadingPreview() {
    KidoQuestTheme {
        PilotStoryScreen(
            state = PilotStoryState(name = "Bé Na"),
            onBack = {},
            onRetry = {},
        )
    }
}

@Preview(name = "Lỗi có thể thử lại", showBackground = true)
@Composable
private fun PilotStoryRetryPreview() {
    KidoQuestTheme {
        PilotStoryScreen(
            state = PilotStoryState(
                name = "Bé Na",
                text = "Na tìm thấy một chiếc chìa khóa nhỏ dưới gốc cây.",
                choices = listOf(StoryChoice("box", "Mở chiếc hộp gỗ"), StoryChoice("owl", "Hỏi bác cú mèo")),
                error = "Chưa tạo được giọng đọc. Hãy thử lại.",
                canRetry = true,
            ),
            onBack = {},
            onRetry = {},
        )
    }
}
