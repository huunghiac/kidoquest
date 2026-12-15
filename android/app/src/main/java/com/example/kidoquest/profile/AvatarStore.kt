package com.example.kidoquest.profile

import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.kidoquest.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class AvatarPreset(
    val id: String,
    @param:DrawableRes val resId: Int,
)

sealed interface AvatarSelection {
    data class Preset(
        val id: String,
        @param:DrawableRes val resId: Int,
    ) : AvatarSelection

    data class CustomFile(
        val filePath: String,
    ) : AvatarSelection
}

object AvatarPresets {
    val all: List<AvatarPreset> = listOf(
        AvatarPreset("goal_admit_mistake", R.drawable.goal_admit_mistake),
        AvatarPreset("goal_help_friends", R.drawable.goal_help_friends),
        AvatarPreset("cover_turtle", R.drawable.cover_turtle_journey),
        AvatarPreset("cover_squirrel", R.drawable.cover_squirrel_adventure),
        AvatarPreset("cover_candy", R.drawable.cover_candy_kingdom),
        AvatarPreset("topic_space", R.drawable.topic_space),
    )

    val default: AvatarSelection.Preset = AvatarSelection.Preset(
        id = all.first().id,
        resId = all.first().resId,
    )

    fun byId(id: String?): AvatarSelection.Preset =
        all.firstOrNull { it.id == id }?.let { AvatarSelection.Preset(it.id, it.resId) } ?: default
}

class AvatarStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(userId: String?): AvatarSelection {
        val raw = prefs.getString(keyFor(userId), null) ?: return AvatarPresets.default
        if (raw.startsWith(FILE_PREFIX)) {
            val path = raw.removePrefix(FILE_PREFIX)
            val file = File(path)
            if (file.exists() && file.length() > 0L) {
                return AvatarSelection.CustomFile(path)
            }
            return AvatarPresets.default
        }
        return AvatarPresets.byId(raw)
    }

    fun savePreset(userId: String?, presetId: String): AvatarSelection.Preset {
        val preset = AvatarPresets.byId(presetId)
        prefs.edit().putString(keyFor(userId), preset.id).apply()
        return preset
    }

    fun decodeForCrop(uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { decodeWithImageDecoder(uri) }.getOrNull()?.let { return it }
        }
        return runCatching { decodeLegacyForCrop(uri) }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(uri: Uri): Bitmap {
        val source = ImageDecoder.createSource(appContext.contentResolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val maxDim = max(info.size.width, info.size.height)
            if (maxDim > MAX_CROP_SOURCE_PX) {
                val ratio = MAX_CROP_SOURCE_PX.toFloat() / maxDim
                decoder.setTargetSize(
                    (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                    (info.size.height * ratio).roundToInt().coerceAtLeast(1),
                )
            }
        }
    }

    fun saveCropped(userId: String?, source: Bitmap, cropRect: AvatarCropRect): AvatarSelection.CustomFile? {
        val sourceSide = minOf(source.width, source.height)
        if (sourceSide <= 0) return null
        return runCatching {
            val side = cropRect.size.roundToInt().coerceIn(1, sourceSide)
            val left = cropRect.left.roundToInt().coerceIn(0, source.width - side)
            val top = cropRect.top.roundToInt().coerceIn(0, source.height - side)
            val cropped = Bitmap.createBitmap(source, left, top, side, side)
            val outputBitmap = if (cropped.width == MAX_AVATAR_PX && cropped.height == MAX_AVATAR_PX) {
                cropped
            } else {
                Bitmap.createScaledBitmap(cropped, MAX_AVATAR_PX, MAX_AVATAR_PX, true).also {
                    if (it != cropped) cropped.recycle()
                }
            }
            try {
                persistBitmap(userId, outputBitmap)
            } finally {
                outputBitmap.recycle()
            }
        }.getOrNull()
    }

    private fun persistBitmap(userId: String?, bitmap: Bitmap): AvatarSelection.CustomFile? {
        val safeKey = sanitizeKey(userId)
        val preferenceKey = keyFor(userId)
        val previousValue = prefs.getString(preferenceKey, null)
        val targetFile = File(appContext.filesDir, "avatar_${safeKey}_${System.currentTimeMillis()}.jpg")
        return try {
            FileOutputStream(targetFile).use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out))
            }
            check(prefs.edit().putString(preferenceKey, FILE_PREFIX + targetFile.absolutePath).commit())
            previousValue
                ?.takeIf { it.startsWith(FILE_PREFIX) }
                ?.removePrefix(FILE_PREFIX)
                ?.let { File(it) }
                ?.takeIf { it.parentFile == appContext.filesDir && it != targetFile }
                ?.delete()
            AvatarSelection.CustomFile(targetFile.absolutePath)
        } catch (_: Exception) {
            targetFile.delete()
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun decodeLegacyForCrop(uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = appContext.contentResolver.openInputStream(uri) ?: return null
            boundsStream.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_CROP_SOURCE_PX) {
                sampleSize *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            } ?: return null

            val orientation = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            orientBitmap(decoded, orientation)
        } catch (_: Exception) {
            null
        }
    }

    private fun orientBitmap(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }
        val oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (oriented != bitmap) bitmap.recycle()
        return oriented
    }

    private fun keyFor(userId: String?): String = "avatar_${sanitizeKey(userId)}"

    private fun sanitizeKey(userId: String?): String =
        userId?.takeIf { it.isNotBlank() }?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "default"

    private companion object {
        const val PREFS_NAME = "kidoquest_avatars"
        const val FILE_PREFIX = "file:"
        const val MAX_AVATAR_PX = 512
        const val MAX_CROP_SOURCE_PX = 2048
    }
}

data class AvatarCropRect(val left: Float, val top: Float, val size: Float)

@Composable
fun UserAvatarImage(
    avatar: AvatarSelection,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    when (avatar) {
        is AvatarSelection.CustomFile -> {
            val bitmap = remember(avatar.filePath) {
                BitmapFactory.decodeFile(avatar.filePath)?.asImageBitmap()
            }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    modifier = modifier,
                    contentScale = ContentScale.Crop,
                )
            } else {
                Image(
                    painter = painterResource(AvatarPresets.default.resId),
                    contentDescription = contentDescription,
                    modifier = modifier,
                    contentScale = ContentScale.Crop,
                )
            }
        }
        is AvatarSelection.Preset -> {
            Image(
                painter = painterResource(avatar.resId),
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = ContentScale.Crop,
            )
        }
    }
}
