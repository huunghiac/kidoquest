package com.example.kidoquest

import com.example.kidoquest.story.JOURNEY_SCENE_CAP
import com.example.kidoquest.story.JourneyScene
import com.example.kidoquest.story.StoryChoice
import com.example.kidoquest.story.buildJourneyTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JourneyTreeTest {
    @Test
    fun savedBranchesFollowChoiceOrderAndTrackOnlyViewedPath() {
        val root = scene("root")
        val left = scene("left", root, "a")
        val right = scene("right", root, "b")
        val leaf = scene("leaf", left, "b", isEnding = true)
        val scenes = listOf(leaf, right, root, left)

        val tree = buildJourneyTree(root.id, leaf.id, scenes)

        assertEquals(listOf(root, left, leaf, right), tree.items.map { it.scene })
        assertEquals(listOf(root, left, leaf), tree.items.filter { it.isCurrentPath }.map { it.scene })
        assertEquals(listOf(leaf), tree.items.filter { it.isCurrentScene }.map { it.scene })
        assertEquals(left.choices[1], tree.items.first { it.scene == leaf }.incomingChoice)
        assertNull(tree.alternativeFor(root.id))
        assertNull(tree.alternativeFor(leaf.id))
        assertEquals(left.choices[0], tree.alternativeFor(left.id))

        val reOpened = buildJourneyTree(root.id, right.id, scenes)
        assertEquals(tree.items.map { it.scene }, reOpened.items.map { it.scene })
        assertTrue(reOpened.items.last().isCurrentScene)
        assertFalse(reOpened.items.first { it.scene == left }.isCurrentPath)
    }

    @Test
    fun fullTreeStillShowsSavedScenesButCannotGenerateAlternative() {
        val root = scene("root")
        val scenes = mutableListOf(root)
        var level = listOf(root)
        repeat(3) {
            level = level.flatMap { parent -> parent.choices.map { scene("${parent.id}-${it.id}", parent, it.id) } }
            scenes += level
        }
        val tree = buildJourneyTree(root.id, scenes.last().id, scenes.reversed())

        assertEquals(JOURNEY_SCENE_CAP, tree.totalScenes)
        assertEquals(JOURNEY_SCENE_CAP, tree.items.size)
        assertTrue(tree.items.last().isCurrentScene)
        assertEquals(scenes.last().choices[0], tree.items.last().unexploredChoice)
        assertNull(tree.alternativeFor(scenes.last().id))
    }

    private fun scene(id: String, parent: JourneyScene? = null, choice: String? = null, isEnding: Boolean = false) =
        JourneyScene(id, parent?.id, choice, (parent?.depth ?: 0) + 1, "Cảnh $id", isEnding,
            if (isEnding) emptyList() else listOf(StoryChoice("a", "Rẽ trái"), StoryChoice("b", "Rẽ phải")))
}
