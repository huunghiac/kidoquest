package com.example.kidoquest

import com.example.kidoquest.story.StoryPlaybackDestination
import com.example.kidoquest.story.toStoryPlaybackDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoryPlaybackDestinationTest {
    @Test
    fun opensTheSceneCurrentlyPlaying() {
        assertEquals(
            StoryPlaybackDestination("session-1", "scene-2"),
            "kidoquest:user-1:session-1:scene-2:4".toStoryPlaybackDestination(),
        )
    }

    @Test
    fun ignoresMediaWithoutASavedStoryDestination() {
        assertNull("pilot:scene-1".toStoryPlaybackDestination())
        assertNull("kidoquest:user-1::scene-2:4".toStoryPlaybackDestination())
        assertNull("kidoquest:user-1:session-1:scene-2:invalid".toStoryPlaybackDestination())
    }
}
