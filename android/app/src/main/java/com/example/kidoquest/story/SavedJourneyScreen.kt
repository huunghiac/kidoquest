package com.example.kidoquest.story

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.example.kidoquest.R

/** Screen boundary: caller owns session loading, navigation and audio. */
@Composable
internal fun SavedJourneyScreen(
    storyTitle: String,
    themeId: String?,
    rootSceneId: String,
    currentSceneId: String,
    scenes: List<JourneyScene>,
    onBack: () -> Unit,
    onOpenScene: (String) -> Unit,
    onTryChoice: (sceneId: String, choiceId: String) -> Unit,
    onBackHome: () -> Unit,
) {
    val tree = remember(rootSceneId, currentSceneId, scenes) { buildJourneyTree(rootSceneId, currentSceneId, scenes) }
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
        totalScenes = tree.totalScenes,
        sceneCap = JOURNEY_SCENE_CAP,
        nodes = nodes,
        themeId = themeId,
        onBack = onBack,
        onOpenScene = onOpenScene,
        onTryAlternative = { sceneId -> tree.alternativeFor(sceneId)?.let { onTryChoice(sceneId, it.id) } },
        onBackHome = onBackHome,
    )
}
