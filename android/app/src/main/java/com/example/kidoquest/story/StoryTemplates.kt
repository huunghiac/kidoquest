package com.example.kidoquest.story

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.kidoquest.R

internal data class StoryTemplate(
    val id: String,
    @StringRes val titleRes: Int,
    val characterName: String,
    val themeId: String,
    val goalId: String,
    @DrawableRes val coverRes: Int,
)

internal object StoryTemplates {
    val all = listOf(
        StoryTemplate(
            id = "squirrel_forest",
            titleRes = R.string.home_squirrel_story,
            characterName = "Sóc Nâu",
            themeId = "forest",
            goalId = "help",
            coverRes = R.drawable.cover_squirrel_adventure,
        ),
        StoryTemplate(
            id = "candy_kingdom",
            titleRes = R.string.home_candy_story,
            characterName = "Mây Nhỏ",
            themeId = "fantasy",
            goalId = "sharing",
            coverRes = R.drawable.cover_candy_kingdom,
        ),
        StoryTemplate(
            id = "turtle_journey",
            titleRes = R.string.journey_title,
            characterName = "Rùa Con",
            themeId = "forest",
            goalId = "ask_help",
            coverRes = R.drawable.cover_turtle_journey,
        ),
    )

    fun byId(id: String): StoryTemplate? = all.firstOrNull { it.id == id }
}
