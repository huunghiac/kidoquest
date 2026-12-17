package com.example.kidoquest.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoQuestTheme
import com.example.kidoquest.theme.KidoError
import com.example.kidoquest.ui.StorySceneBanner

@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun PilotStoryScreen(
    state: PilotStoryState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit = {},
    onAutoPlayStarted: (String) -> Unit = {},
    onOpenParent: () -> Unit = {},
    onOpenJourney: () -> Unit = {},
    onOpenWhy: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onBackHome: () -> Unit = onBack,
    otherPanelVisible: Boolean = false,
    onSceneActionsShown: (String) -> Unit = {},
    autoShownSceneId: String? = null,
    storyPlayback: StoryPlaybackClient? = null,
) {
    val scroll = key(state.sceneId) { rememberScrollState() }
    val preview = LocalInspectionMode.current
    val playbackClient = storyPlayback ?: rememberStoryPlaybackClient(enabled = !preview)
    val playback by playbackClient.snapshot.collectAsStateWithLifecycle()
    var showActions by rememberSaveable(state.sessionId, state.sceneId) { mutableStateOf(false) }
    var locallyShown by rememberSaveable(state.sessionId, state.sceneId) { mutableStateOf(false) }
    val mediaId = storyMediaId(state.accountId, state.sessionId, state.sceneId, state.progressRevision, state.usesAccount)
    LaunchedEffect(playback.connected, mediaId, state.sceneId, state.audioUrl) {
        if (playback.connected && state.sceneId != null && state.audioUrl == null) {
            playbackClient.clearOtherStory(mediaId)
        }
    }
    val sceneAudioEnded = state.audioUrl != null &&
        playback.mediaId.matchesStoryMedia(mediaId) && playback.isEnded
    var heardScene by rememberSaveable(state.sessionId, state.sceneId) { mutableStateOf(false) }
    val noSceneAudio = state.audioUrl == null && !state.audioPending
    val choicesUnlocked = heardScene || sceneAudioEnded || noSceneAudio
    LaunchedEffect(sceneAudioEnded) { if (sceneAudioEnded) heardScene = true }
    val sceneId = state.sceneId
    val actionsEnabled = sceneId != null && state.text != null && !state.choicePending && !state.sessionExpired
    LaunchedEffect(sceneId, sceneAudioEnded, noSceneAudio, actionsEnabled, otherPanelVisible, autoShownSceneId) {
        if (sceneId != null && (sceneAudioEnded || noSceneAudio) && actionsEnabled && !otherPanelVisible &&
            !locallyShown && sceneId != autoShownSceneId
        ) {
            locallyShown = true
            onSceneActionsShown(sceneId)
            showActions = true
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (sceneId != null && state.text != null) {
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).navigationBarsPadding()) {
                    Button(
                        onClick = {
                            if (sceneAudioEnded || noSceneAudio) {
                                locallyShown = true
                                onSceneActionsShown(sceneId)
                            }
                            showActions = true
                        },
                        enabled = actionsEnabled,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    ) { Text(stringResource(R.string.story_scene_actions)) }
                }
            }
        },
        topBar = {
            PilotStoryTopBar(
                onBack = onBack,
                isFavorite = isFavorite,
                favoriteEnabled = state.sessionId != null,
                onToggleFavorite = onToggleFavorite,
            )
        },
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
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    ) {
                        Text(
                            text = story,
                            modifier = Modifier.padding(18.dp),
                            color = MaterialTheme.colorScheme.onSurface,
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
                        autoPlay = !otherPanelVisible && state.autoPlaySceneId == state.sceneId,
                        onAutoPlayStarted = { state.sceneId?.let(onAutoPlayStarted) },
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
                    Text("Hai lựa chọn đã sẵn sàng.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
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
      }
    }
    if (showActions && !otherPanelVisible) {
        ModalBottomSheet(
            onDismissRequest = { showActions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            SceneActionsContent(
                state = state,
                enabled = actionsEnabled,
                choicesUnlocked = choicesUnlocked,
                canReplay = state.audioUrl != null && playback.connected && playback.mediaId.matchesStoryMedia(mediaId),
                onChoose = { showActions = false; onChoose(it) },
                onWhy = { showActions = false; onOpenWhy() },
                onJourney = { showActions = false; onOpenJourney() },
                onReplay = { showActions = false; playbackClient.replay() },
                onParent = { showActions = false; onOpenParent() },
                onHome = { showActions = false; onBackHome() },
                onClose = { showActions = false },
            )
        }
    }
}

@Composable
private fun SceneActionsContent(
    state: PilotStoryState,
    enabled: Boolean,
    choicesUnlocked: Boolean,
    canReplay: Boolean,
    onChoose: (String) -> Unit,
    onWhy: () -> Unit,
    onJourney: () -> Unit,
    onReplay: () -> Unit,
    onParent: () -> Unit,
    onHome: () -> Unit,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(if (state.isEnding) R.string.story_scene_ending_title else R.string.story_scene_actions_title),
            style = MaterialTheme.typography.titleMedium,
        )
        if (!state.isEnding) {
            if (choicesUnlocked) state.choices.forEachIndexed { index, choice ->
                Button(
                    onClick = { onChoose(choice.id) }, enabled = enabled,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("${index + 1}. ${choice.label}") }
            } else if (state.choices.isNotEmpty()) {
                Text(stringResource(R.string.story_scene_listen_to_unlock), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (state.usesAccount) {
            SceneActionButton(R.string.story_why_title, enabled, onWhy)
            SceneActionButton(R.string.story_scene_journey, enabled, onJourney)
        }
        if (canReplay) SceneActionButton(R.string.story_scene_replay, enabled, onReplay)
        if (state.parentSceneId != null) SceneActionButton(R.string.story_scene_previous, enabled, onParent)
        if (state.isEnding) SceneActionButton(R.string.story_scene_home, enabled, onHome)
        SceneActionButton(R.string.setup_close, true, onClose)
    }
}

@Composable
private fun SceneActionButton(label: Int, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(stringResource(label))
    }
}

@Composable
private fun TextSavedAudioDeferredCard() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
private fun PilotStoryTopBar(
    onBack: () -> Unit,
    isFavorite: Boolean,
    favoriteEnabled: Boolean,
    onToggleFavorite: () -> Unit,
) {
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
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onToggleFavorite,
            enabled = favoriteEnabled,
            modifier = Modifier.size(48.dp),
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (isFavorite) "Bỏ khỏi yêu thích" else "Thêm vào yêu thích",
                tint = if (isFavorite) KidoError else MaterialTheme.colorScheme.onSurface,
            )
        }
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
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
    autoPlay: Boolean,
    onAutoPlayStarted: () -> Unit,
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
            speedLabel = "1×",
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

    LaunchedEffect(client, playback.connected, url, mediaId, storyTitle, sceneLabel, restoredPositionMs, autoPlay) {
        if (playback.connected) {
            client.setStory(
                url = url,
                mediaId = mediaId,
                title = storyTitle,
                sceneLabel = sceneLabel,
                startPositionMs = restoredPositionMs,
            )
            if (autoPlay) {
                client.play()
                onAutoPlayStarted()
            }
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
    val speedLabel = StoryPlaybackSpeed.options.firstOrNull { it.value == playback.speed }?.label ?: "1×"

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
        onSpeed = client::setSpeed,
        mediaId = mediaId,
    )
}

@Composable
internal fun PilotAudioCard(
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
    onSpeed: (Float) -> Unit,
    mediaId: String? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                val playPauseDescription = stringResource(
                    if (playing) R.string.playback_pause else R.string.playback_play,
                )
                Button(
                    onClick = onPlayPause,
                    enabled = playerAvailable,
                    modifier = Modifier.size(56.dp),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = KidoGreen),
                ) {
                    if (playing) {
                        Icon(
                            painter = painterResource(R.drawable.ic_pause),
                            contentDescription = playPauseDescription,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = playPauseDescription,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
                androidx.compose.foundation.layout.Box {
                    var speedMenuExpanded by rememberSaveable { mutableStateOf(false) }
                    TextButton(onClick = { speedMenuExpanded = true }, enabled = playerAvailable) {
                        Text("Tốc độ · $speedLabel", color = KidoBlue)
                    }
                    DropdownMenu(speedMenuExpanded, onDismissRequest = { speedMenuExpanded = false }) {
                        StoryPlaybackSpeed.options.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(if (option.label == speedLabel) "✓  ${option.label}" else option.label) },
                                onClick = { onSpeed(option.value); speedMenuExpanded = false },
                            )
                        }
                    }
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
