package com.example.kidoquest.story

import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

@Composable
fun PilotStoryScreen(state: PilotStoryState, onBack: () -> Unit, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("Quay lại") }
        Text("Chuyến phiêu lưu của ${state.name}", style = MaterialTheme.typography.headlineSmall)
        if (state.text == null && state.error == null) {
            CircularProgressIndicator()
            Text("Đang viết truyện…")
        }
        state.text?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        if (state.audioPending) Text("Đang tạo giọng đọc…")
        state.audioUrl?.let { PilotAudio(it) }
        if (state.choices.isNotEmpty()) {
            Text("Hai lựa chọn cho cảnh này", style = MaterialTheme.typography.titleMedium)
            state.choices.forEachIndexed { index, choice -> Text("${index + 1}. $choice") }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (state.canRetry) Button(onClick = onRetry) { Text(if (state.text == null) "Thử lại" else "Thử lại giọng đọc") }
    }
}

@Composable
private fun PilotAudio(url: String) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var player by remember(url) { mutableStateOf<ExoPlayer?>(null) }
    var playing by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }
    DisposableEffect(url, context, lifecycle) {
        val audio = ExoPlayer.Builder(context.applicationContext).build()
        audio.setAudioAttributes(AudioAttributes.DEFAULT, true)
        audio.setMediaItem(MediaItem.fromUri(url))
        audio.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) Log.i("KidoQuestPilot", "MP3 playback started")
            }
            override fun onPlayerError(error: PlaybackException) { failed = true }
        })
        player = audio
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) audio.pause() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            player = null
            audio.release()
        }
    }
    Button(enabled = player != null, onClick = {
        player?.let { audio ->
            if (audio.playWhenReady && audio.playbackState != Player.STATE_ENDED && !failed) audio.pause()
            else {
                failed = false
                if (audio.playbackState == Player.STATE_ENDED) audio.seekTo(0)
                if (audio.playbackState == Player.STATE_IDLE) audio.prepare()
                audio.play()
            }
        }
    }) { Text(if (playing) "Tạm dừng" else "Phát") }
    if (failed) Text("Chưa phát được MP3. Bấm Phát để thử lại.", color = MaterialTheme.colorScheme.error)
}