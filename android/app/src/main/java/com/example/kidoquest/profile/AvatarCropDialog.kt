package com.example.kidoquest.profile

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kidoquest.R
import com.example.kidoquest.theme.KidoGreen
import com.example.kidoquest.theme.KidoInk
import com.example.kidoquest.theme.KidoQuestTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
internal fun AvatarCropDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onApply: (AvatarCropRect) -> Unit,
) {
    var zoom by remember(bitmap) { mutableFloatStateOf(1f) }
    var offset by remember(bitmap) { mutableStateOf(Offset.Zero) }
    var viewportSize by remember(bitmap) { mutableStateOf(IntSize.Zero) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val density = LocalDensity.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 600.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.profile_crop_title),
                    color = KidoInk,
                    style = MaterialTheme.typography.titleLarge,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black)
                        .onSizeChanged { viewportSize = it }
                        .pointerInput(bitmap) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                val nextZoom = (zoom * zoomChange).coerceIn(1f, 5f)
                                val fitScale = max(
                                    size.width / bitmap.width.toFloat(),
                                    size.height / bitmap.height.toFloat(),
                                )
                                val displayScale = fitScale * nextZoom
                                val maxX = max(0f, (bitmap.width * displayScale - size.width) / 2f)
                                val maxY = max(0f, (bitmap.height * displayScale - size.height) / 2f)
                                zoom = nextZoom
                                offset = Offset(
                                    x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                    y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = image,
                        contentDescription = stringResource(R.string.profile_crop_preview),
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = offset.x
                            translationY = offset.y
                        },
                        contentScale = ContentScale.Crop,
                    )
                    Canvas(
                        Modifier.fillMaxSize().graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                        },
                    ) {
                        drawRect(Color.Black.copy(alpha = 0.55f))
                        val radius = min(size.width, size.height) * CROP_DIAMETER_FRACTION / 2f
                        drawCircle(
                            color = Color.Transparent,
                            radius = radius,
                            blendMode = BlendMode.Clear,
                        )
                        drawCircle(
                            color = Color.White,
                            radius = radius,
                            style = Stroke(width = with(density) { 2.dp.toPx() }, cap = StrokeCap.Round),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.profile_crop_hint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.profile_crop_cancel))
                    }
                    Button(
                        onClick = {
                            cropRectFor(bitmap, viewportSize, zoom, offset)?.let(onApply)
                        },
                        enabled = viewportSize.width > 0 && viewportSize.height > 0,
                        modifier = Modifier.weight(1f),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = KidoGreen,
                        ),
                    ) {
                        Text(stringResource(R.string.profile_crop_apply))
                    }
                }
            }
        }
    }
}

private fun cropRectFor(
    bitmap: Bitmap,
    viewport: IntSize,
    zoom: Float,
    offset: Offset,
): AvatarCropRect? {
    if (viewport.width <= 0 || viewport.height <= 0 || zoom <= 0f) return null
    val fitScale = max(
        viewport.width / bitmap.width.toFloat(),
        viewport.height / bitmap.height.toFloat(),
    )
    val sourceSide = (min(viewport.width, viewport.height) * CROP_DIAMETER_FRACTION / (fitScale * zoom))
        .roundToInt()
        .coerceIn(1, min(bitmap.width, bitmap.height))
    val centerX = bitmap.width / 2f - offset.x / (fitScale * zoom)
    val centerY = bitmap.height / 2f - offset.y / (fitScale * zoom)
    val left = (centerX - sourceSide / 2f).roundToInt().coerceIn(0, bitmap.width - sourceSide)
    val top = (centerY - sourceSide / 2f).roundToInt().coerceIn(0, bitmap.height - sourceSide)
    return AvatarCropRect(left.toFloat(), top.toFloat(), sourceSide.toFloat())
}

private const val CROP_DIAMETER_FRACTION = 0.86f

@Preview(name = "Cắt ảnh đại diện", showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun AvatarCropDialogPreview() {
    val bitmap = remember {
        Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.rgb(113, 174, 139))
        }
    }
    KidoQuestTheme {
        AvatarCropDialog(bitmap = bitmap, onDismiss = {}, onApply = {})
    }
}
