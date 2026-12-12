package com.example.kidoquest.story

internal const val JOURNEY_SCENE_CAP = 15

data class JourneyScene(
    val id: String,
    val parentSceneId: String?,
    val sourceChoiceId: String?,
    val depth: Int,
    val text: String,
    val isEnding: Boolean,
    val choices: List<StoryChoice>,
    val audioUrl: String? = null,
)

internal data class JourneyTreeItem(
    val scene: JourneyScene,
    val incomingChoice: StoryChoice?,
    val isCurrentScene: Boolean,
    val isCurrentPath: Boolean,
    val unexploredChoice: StoryChoice?,
)

internal data class SavedJourneyTree(val items: List<JourneyTreeItem>, val totalScenes: Int) {
    // Existing scenes are still readable at cap. Only a new edge requires capacity.
    fun alternativeFor(sceneId: String): StoryChoice? =
        if (totalScenes < JOURNEY_SCENE_CAP) items.firstOrNull { it.scene.id == sceneId }?.unexploredChoice else null
}

/** Projects saved scenes without using response order as the tree or issuing writes. */
internal fun buildJourneyTree(
    rootSceneId: String,
    currentSceneId: String,
    scenes: List<JourneyScene>,
): SavedJourneyTree {
    val byId = scenes.associateBy { it.id }
    val currentPath = mutableSetOf<String>()
    var current = byId[currentSceneId]
    while (current != null && currentPath.add(current.id)) {
        current = byId[current.parentSceneId]
    }

    val children = scenes.groupBy { it.parentSceneId }
    val visited = mutableSetOf<String>()
    val items = buildList {
        fun visit(scene: JourneyScene, incomingChoice: StoryChoice?) {
            if (!visited.add(scene.id)) return
            val choices = scene.choices.associateBy { it.id }
            val savedChildren = children[scene.id].orEmpty()
                .filter { it.sourceChoiceId in choices }
                .associateBy { it.sourceChoiceId }
            add(JourneyTreeItem(
                scene = scene,
                incomingChoice = incomingChoice,
                isCurrentScene = scene.id == currentSceneId,
                isCurrentPath = scene.id in currentPath,
                unexploredChoice = if (scene.isEnding) null else scene.choices.firstOrNull { it.id !in savedChildren },
            ))
            scene.choices.forEach { choice -> savedChildren[choice.id]?.let { visit(it, choice) } }
        }
        byId[rootSceneId]?.takeIf { it.parentSceneId == null }?.let { visit(it, null) }
    }
    return SavedJourneyTree(items, byId.size)
}
