package com.example.kidoquest.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.ui.StorySceneBanner
import java.util.Locale

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun PilotStoryScreen(
    state: PilotStoryState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit = {},
    onOpenParent: () -> Unit = {},
    onOpenJourney: () -> Unit = {},
    onOpenWhy: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
) {
    val scroll = key(state.sceneId) { rememberScrollState() }
    val preview = LocalInspectionMode.current
    val playbackClient = rememberStoryPlaybackClient(enabled = !preview)
    val playback by playbackClient.snapshot.collectAsStateWithLifecycle()
    var showChoicesSheet by rememberSaveable(state.sceneId) { mutableStateOf(false) }
    val mediaId = storyMediaId(state.accountId, state.sessionId, state.sceneId, state.progressRevision, state.usesAccount)
    LaunchedEffect(playback.connected, mediaId, state.sceneId, state.audioUrl) {
        if (playback.connected && state.sceneId != null && state.audioUrl == null) {
            playbackClient.clearOtherStory(mediaId)
        }
    }
    val sceneAudioEnded = state.audioUrl != null &&
        playback.mediaId.matchesStoryMedia(mediaId) && playback.isEnded
    val choicesUnlocked = sceneAudioEnded || (state.audioUrl == null && !state.audioPending)
    LaunchedEffect(state.sceneId, sceneAudioEnded, state.choices) {
        if (sceneAudioEnded && state.choices.isNotEmpty()) showChoicesSheet = true
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = KidoCream,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { PilotStoryTopBar(onBack) },
    ) { contentPadding ->
      Column(
        Modifier.fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp),
      ) {
        Spacer(Modifier.height(10.dp))
        PilotStoryIllustration(
            title = state.title ?: "Chuyến phiêu lưu của ${state.name}",
            themeId = state.themeId,
            goalId = state.goalId,
            depth = state.depth,
            maxDepth = state.maxDepth,
        )
        if (state.parentSceneId != null) {
            TextButton(onClick = onOpenParent, enabled = !state.choicePending) {
                Text("Về cảnh trước")
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
                if (state.text == null && state.error == null) {
                    Card(
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Text(if (state.choicePending) "Đang mở cảnh…" else "Đang viết truyện…")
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
                if (state.audioUrl != null) {
                    PilotAudio(
                        client = playbackClient,
                        playback = playback,
                        url = state.audioUrl,
                        mediaId = mediaId,
                        storyTitle = state.title ?: "Chuyến phiêu lưu của ${state.name}",
                        depth = state.depth,
                        restoredPositionMs = state.progressPositionMs,
                        onSessionExpired = onSessionExpired,
                    )
                } else if (state.audioPending) {
                    AudioPendingCard()
                } else if (state.textSavedAudioDeferred) {
                    TextSavedAudioDeferredCard()
                }
                if (state.isEnding) {
                    Text("Hành trình đã kết thúc", style = MaterialTheme.typography.titleMedium, color = KidoGreen)
                } else if (state.choices.isNotEmpty() && choicesUnlocked) {
                    Text("Hai lựa chọn đã sẵn sàng.", style = MaterialTheme.typography.titleMedium, color = KidoInk)
                    Button(
                        onClick = { showChoicesSheet = true },
                        enabled = !state.choicePending && !state.sessionExpired,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                    ) {
                        Text("Xem hai lựa chọn")
                    }
                } else if (state.choices.isNotEmpty() && !choicesUnlocked) {
                    Text(
                        if (state.audioPending) {
                            "Hai lựa chọn sẽ hiện sau khi nghe xong cảnh."
                        } else {
                            "Nghe hết cảnh để mở hai lựa chọn."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = KidoBlue,
                    )
                }
                if (state.choicePending && state.text != null) {
                    Row(
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Đang mở cảnh…", color = KidoBlue)
                    }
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
        if (state.usesAccount && state.sceneId != null) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onOpenJourney, enabled = !state.choicePending) {
                    Text("Xem hành trình")
                }
                TextButton(onClick = onOpenWhy, enabled = !state.choicePending) {
                    Text("Vì sao?")
                }
            }
        }
      }
    }
    if (showChoicesSheet && choicesUnlocked && !state.isEnding && state.choices.isNotEmpty()) {
        ModalBottomSheet(
            onDismissRequest = { showChoicesSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Bé muốn câu chuyện tiếp tục thế nào?",
                    color = KidoInk,
                    style = MaterialTheme.typography.titleMedium,
                )
                state.choices.forEachIndexed { index, choice ->
                    Button(
                        onClick = {
                            showChoicesSheet = false
                            onChoose(choice.id)
                        },
                        enabled = !state.choicePending && !state.sessionExpired,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Text("${index + 1}. ${choice.label}")
                    }
                }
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
            .statusBarsPadding()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0xFF42BDEB), Color(0xFF9BE6EF), Color(0xFF62C56F)),
                ),
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0x33235F75)),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back_button),
                tint = KidoInk,
            )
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
private fun PilotStoryIllustration(title: String, themeId: String?, goalId: String?, depth: Int, maxDepth: Int) {
    val goalLabel = when (goalId) {
        "sharing" -> R.string.story_goal_sharing_short
        "honesty" -> R.string.story_goal_honesty_short
        "ask_help" -> R.string.story_goal_ask_help_short
        "courage" -> R.string.story_goal_courage_short
        else -> R.string.story_goal_help_short
    }
    StorySceneBanner(
        title = title,
        themeId = themeId,
        goalId = goalId,
        progressLabel = "Cảnh $depth / $maxDepth",
        goalLabel = stringResource(goalLabel),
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

@Composable
private fun PilotAudio(
    client: StoryPlaybackClient,
    playback: StoryPlaybackSnapshot,
    url: String,
    mediaId: String,
    storyTitle: String,
    depth: Int,
    restoredPositionMs: Long,
    onSessionExpired: () -> Unit,
) {
    if (LocalInspectionMode.current) {
        PilotAudioCard(
            playing = false,
            positionMs = 32_000L,
            durationMs = 120_000L,
            speedLabel = "1.0x",
            playerAvailable = true,
            isBuffering = false,
            error = null,
            progressError = null,
            onPlayPause = {},
            onRewind = {},
            onSeek = {},
            onSpeed = {},
        )
        return
    }
    val sceneLabel = stringResource(R.string.story_playback_scene, depth)

    LaunchedEffect(client, playback.connected, url, mediaId, storyTitle, sceneLabel, restoredPositionMs) {
        if (playback.connected) {
            client.setStory(
                url = url,
                mediaId = mediaId,
                title = storyTitle,
                sceneLabel = sceneLabel,
                startPositionMs = restoredPositionMs,
            )
        }
    }
    LaunchedEffect(client, playback.isPlaying) {
        while (playback.isPlaying) {
            kotlinx.coroutines.delay(500L)
            client.refreshSnapshot()
        }
    }

    val isCurrentItem = playback.mediaId.matchesStoryMedia(mediaId)
    LaunchedEffect(playback.sessionExpired, isCurrentItem) {
        if (playback.sessionExpired && isCurrentItem) onSessionExpired()
    }
    val positionMs = if (isCurrentItem) playback.positionMs else restoredPositionMs
    val durationMs = if (isCurrentItem) playback.durationMs else 0L
    val speedLabel = String.format(Locale.ROOT, "%.1fx", playback.speed)

    PilotAudioCard(
        playing = isCurrentItem && playback.playWhenReady,
        positionMs = positionMs,
        durationMs = durationMs,
        speedLabel = speedLabel,
        playerAvailable = playback.connected && isCurrentItem,
        isBuffering = isCurrentItem && playback.isBuffering,
        error = if (isCurrentItem || !playback.connected) playback.error else null,
        progressError = if (isCurrentItem) playback.progressError else null,
        onPlayPause = client::playPause,
        onRewind = client::seekBackTenSeconds,
        onSeek = client::seekTo,
        onSpeed = client::cycleSpeed,
        mediaId = mediaId,
    )
}

@Composable
private fun PilotAudioCard(
    playing: Boolean,
    positionMs: Long,
    durationMs: Long,
    speedLabel: String,
    playerAvailable: Boolean,
    isBuffering: Boolean,
    error: String?,
    progressError: String?,
    onPlayPause: () -> Unit,
    onRewind: () -> Unit,
    onSeek: (Long) -> Unit,
    onSpeed: () -> Unit,
    mediaId: String? = null,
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
                stringResource(R.string.story_playback_title),
                color = KidoBlue,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (isBuffering) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = stringResource(R.string.playback_buffering),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            StorySeekBar(
                mediaId = mediaId,
                positionMs = positionMs,
                durationMs = durationMs,
                onSeek = onSeek,
                enabled = playerAvailable,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatPlaybackTime(positionMs), style = MaterialTheme.typography.labelSmall)
                Text(formatPlaybackTime(durationMs), style = MaterialTheme.typography.labelSmall)
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onRewind, enabled = playerAvailable) {
                    Text("↶ 10 giây", color = KidoBlue)
                }
                Button(
                    onClick = onPlayPause,
                    enabled = playerAvailable,
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                ) {
                    Text(if (playing) "Tạm dừng" else "Phát")
                }
                TextButton(onClick = onSpeed, enabled = playerAvailable) {
                    Text(speedLabel, color = KidoBlue)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            progressError?.let {
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun PilotStoryScreenPreview() {
    KidoQuestTheme {
        PilotStoryScreen(
            state = PilotStoryState(
                name = "Bông",
                title = "Chiếc đèn trong rừng",
                themeId = "forest",
                sceneId = "scene-demo",
                usesAccount = true,
                text = "Thỏ Bông tìm thấy một chiếc đèn lồng dưới gốc cây. Bên kia suối, Sóc gọi khẽ vì không nhìn thấy đường về. " +
                    "Chiếc đèn còn sáng, nhưng cây cầu hẹp và trơn sau cơn mưa. Bông dừng lại để nghĩ cách giúp bạn.",
                choices = listOf(
                    StoryChoice("ask-squirrel", "Hỏi Sóc đang đứng ở đâu"),
                    StoryChoice("find-help", "Tìm bác Nhím để cùng giúp Sóc"),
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
internal fun PilotStoryLoadingPreview() {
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
internal fun PilotStoryRetryPreview() {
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
