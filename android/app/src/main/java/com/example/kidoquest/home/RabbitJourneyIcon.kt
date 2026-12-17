package com.example.kidoquest.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import com.example.kidoquest.theme.KidoJourneyPeachIcon

/** A small, resolution-independent illustration for the create journey card. */
@Composable
internal fun RabbitJourneyIcon(dark: Boolean, modifier: Modifier = Modifier) {
    val outline = Color(0xFF563420)
    val fur = Color(0xFFFFF4E4)
    val pink = Color(0xFFF5A88F)
    val disk = if (dark) Color(0xFFC77A48) else KidoJourneyPeachIcon
    Canvas(modifier = modifier) {
        scale(size.width / 100f, size.height / 110f, pivot = Offset.Zero) {
            fun oval(x: Float, y: Float, w: Float, h: Float, color: Color, border: Boolean = false) {
                val topLeft = Offset(x, y)
                val dimensions = Size(w, h)
                drawOval(color, topLeft, dimensions)
                if (border) drawOval(outline, topLeft, dimensions, style = Stroke(2.3f))
            }

            // Ears sit behind the head.
            rotate(-22f, pivot = Offset(39f, 29f)) {
                oval(31f, 2f, 15f, 32f, fur, true)
                oval(35f, 7f, 7f, 20f, pink)
            }
            rotate(22f, pivot = Offset(61f, 29f)) {
                oval(54f, 2f, 15f, 32f, fur, true)
                oval(58f, 7f, 7f, 20f, pink)
            }
            oval(29f, 23f, 42f, 36f, fur, true)
            oval(39f, 36f, 3.5f, 5f, outline)
            oval(57.5f, 36f, 3.5f, 5f, outline)
            oval(33f, 42f, 7f, 5f, pink)
            oval(60f, 42f, 7f, 5f, pink)
            drawLine(outline, Offset(46f, 44f), Offset(50f, 46f), 1.8f, StrokeCap.Round)
            drawLine(outline, Offset(50f, 46f), Offset(54f, 44f), 1.8f, StrokeCap.Round)

            drawCircle(disk, radius = 30f, center = Offset(50f, 78f))
            drawCircle(outline, radius = 30f, center = Offset(50f, 78f), style = Stroke(2.3f))
            drawLine(outline, Offset(50f, 66f), Offset(50f, 90f), 5f, StrokeCap.Round)
            drawLine(outline, Offset(38f, 78f), Offset(62f, 78f), 5f, StrokeCap.Round)
            // Paws overlap the top edge of the disk.
            oval(31f, 49f, 13f, 10f, fur, true)
            oval(56f, 49f, 13f, 10f, fur, true)
        }
    }
}
