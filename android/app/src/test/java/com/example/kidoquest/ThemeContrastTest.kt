package com.example.kidoquest

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.kidoquest.theme.KidoBlue
import com.example.kidoquest.theme.KidoBlueDark
import com.example.kidoquest.theme.KidoBlueLight
import com.example.kidoquest.theme.KidoCream
import com.example.kidoquest.theme.KidoCreamDark
import com.example.kidoquest.theme.KidoError
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoGreenLight
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoInkSoft
import com.example.kidoquest.theme.KidoOrange
import com.example.kidoquest.theme.KidoOrangeLight
import com.example.kidoquest.ui.storyThemeVisual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min

class ThemeContrastTest {
    private fun contrastRatio(foreground: Color, background: Color): Float {
        val l1 = foreground.luminance()
        val l2 = background.luminance()
        return (max(l1, l2) + 0.05f) / (min(l1, l2) + 0.05f)
    }

    @Test
    fun primaryAndActionPairsMeetWcagAA() {
        val pairs = listOf(
            "KidoInk on KidoCream" to (KidoInk to KidoCream),
            "KidoInk on KidoCreamDark" to (KidoInk to KidoCreamDark),
            "KidoInkSoft on KidoCream" to (KidoInkSoft to KidoCream),
            "White on KidoBlue" to (Color.White to KidoBlue),
            "KidoBlueDark on KidoBlueLight" to (KidoBlueDark to KidoBlueLight),
            "KidoInk on KidoOrange" to (KidoInk to KidoOrange),
            "KidoInk on KidoOrangeLight" to (KidoInk to KidoOrangeLight),
            "White on KidoGreen" to (Color.White to KidoGreen),
            "KidoGreen on KidoGreenLight" to (KidoGreen to KidoGreenLight),
            "White on KidoError" to (Color.White to KidoError),
            "KidoError on KidoCream" to (KidoError to KidoCream),
        )
        pairs.forEach { (name, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue("$name contrast $ratio < 4.5", ratio >= 4.5f)
        }
    }

    @Test
    fun allOfficialThemesMapToDistinctCovers() {
        val covers = listOf("forest", "fantasy", "galaxy").map { storyThemeVisual(it).coverRes }.toSet()
        assertEquals(3, covers.size)
    }
}
