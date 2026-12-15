package com.example.kidoquest.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoQuestTheme
import kotlinx.coroutines.delay

/** Screen boundary: caller owns session loading, navigation and audio. */
@Composable
internal fun SavedJourneyScreen(
    storyTitle: String,
    themeId: String?,
    rootSceneId: String,
    currentSceneId: String,
    scenes: List<JourneyScene>,
    accountId: String? = null,
    sessionId: String? = null,
    progressRevision: Int = 0,
    usesAccount: Boolean = true,
    onBack: () -> Unit,
    onOpenScene: (String) -> Unit,
    onTryChoice: (sceneId: String, choiceId: String) -> Unit,
    onBackHome: () -> Unit,
) {
    val tree = remember(rootSceneId, currentSceneId, scenes) { buildJourneyTree(rootSceneId, currentSceneId, scenes) }
    val preview = LocalInspectionMode.current
    val playbackClient = rememberStoryPlaybackClient(enabled = !preview)
    val playback by playbackClient.snapshot.collectAsStateWithLifecycle()
    LaunchedEffect(playback.isPlaying) {
        while (playback.isPlaying) {
            delay(500L)
            playbackClient.refreshSnapshot()
        }
    }
    val path = remember(tree.items) { tree.items.filter { it.isCurrentPath }.sortedBy { it.scene.depth } }
    val pathHasAudio = path.isNotEmpty() && path.all { !it.scene.audioUrl.isNullOrBlank() }
    var pathQueueStarted by remember(sessionId, currentSceneId) { mutableStateOf(false) }
    val nodes = tree.items.map { item ->
        JourneyBranchNode(
            sceneId = item.scene.id,
            depth = item.scene.depth,
            title = stringResource(R.string.saved_journey_scene, item.scene.depth),
            choiceLabel = item.incomingChoice?.label,
            summary = item.scene.text,
            isCurrentPath = item.isCurrentPath,
            isEnding = item.scene.isEnding,
            unexploredChoiceLabel = item.unexploredChoice?.label,
            isCurrentScene = item.isCurrentScene,
        )
    }
    JourneyTreeScreen(
        storyTitle = storyTitle,
        totalScenes = tree.totalScenes.takeIf { nodes.isNotEmpty() } ?: 0,
        sceneCap = JOURNEY_SCENE_CAP,
        nodes = nodes,
        themeId = themeId,
        onBack = onBack,
        onOpenScene = onOpenScene,
        onTryAlternative = { sceneId -> tree.alternativeFor(sceneId)?.let { onTryChoice(sceneId, it.id) } },
        onBackHome = onBackHome,
        pathSceneCount = path.size,
        pathIsComplete = path.lastOrNull()?.scene?.isEnding == true,
        playbackConnected = playback.connected || preview,
        playback = playback,
        onPlaybackToggle = {
            if (playback.playWhenReady) {
                playbackClient.playPause()
            } else if (!pathQueueStarted && pathHasAudio && !sessionId.isNullOrBlank()) {
                playbackClient.setStoryQueue(path.map { item ->
                    StoryPlaybackQueueItem(
                        url = requireNotNull(item.scene.audioUrl),
                        mediaId = storyMediaId(accountId, sessionId, item.scene.id, progressRevision, usesAccount),
                        title = storyTitle,
                        sceneLabel = "Cảnh ${item.scene.depth}",
                    )
                })
                pathQueueStarted = true
            } else {
                playbackClient.playPause()
            }
        },
        onPlaybackRewind = playbackClient::seekBackTenSeconds,
        onPlaybackSeek = playbackClient::seekTo,
        onPlaybackSpeed = playbackClient::setSpeed,
    )
}

@Preview(showBackground = true)
@Composable
internal fun SavedJourneyScreenPreview() {
    KidoQuestTheme {
        SavedJourneyScreen(
            storyTitle = "Chiếc đèn trong rừng",
            themeId = "forest",
            rootSceneId = "scene_1",
            currentSceneId = "scene_3",
            scenes = listOf(
                JourneyScene(
                    id = "scene_1",
                    parentSceneId = null,
                    sourceChoiceId = null,
                    depth = 1,
                    text = "Thỏ Bông tìm thấy đèn lồng và nghe tiếng Sóc bên kia suối.",
                    isEnding = false,
                    choices = listOf(
                        StoryChoice("choice_1a", "Chạy đi nhờ bác Nhím"),
                        StoryChoice("choice_1b", "Hỏi Sóc đứng ở đâu"),
                    ),
                ),
                JourneyScene(
                    id = "scene_2",
                    parentSceneId = "scene_1",
                    sourceChoiceId = "choice_1a",
                    depth = 2,
                    text = "Bác Nhím buộc dây an toàn giúp cả hai qua cầu.",
                    isEnding = false,
                    choices = listOf(
                        StoryChoice("choice_2a", "Cùng Sóc giăng đèn soi lối về"),
                    ),
                ),
                JourneyScene(
                    id = "scene_3",
                    parentSceneId = "scene_2",
                    sourceChoiceId = "choice_2a",
                    depth = 3,
                    text = "Cả hai về đến nhà trước khi trời tối hẳn.",
                    isEnding = true,
                    choices = emptyList(),
                ),
            ),
            onBack = {},
            onOpenScene = {},
            onTryChoice = { _, _ -> },
            onBackHome = {},
        )
    }
}

