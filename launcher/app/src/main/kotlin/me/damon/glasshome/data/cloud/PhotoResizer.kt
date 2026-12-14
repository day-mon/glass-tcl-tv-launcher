package me.damon.glasshome.data.cloud

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import me.damon.glasshome.ext.decodePhoto
import java.io.File

/** Converts one upload to an orientation-correct, metadata-free 4K JPEG. */
object PhotoResizer
{
    private const val MAX_WIDTH = 3840
    private const val MAX_HEIGHT = 2160
    private const val MAX_DECODE = 3840
    private const val JPEG_QUALITY = 92
    private const val NO_ROTATION = 0f
    private const val NO_SCALE = 1f
    private const val MIRRORED = -1f
    private const val HALF_TURN = 180f
    private const val QUARTER_TURN = 90f
    private const val MIN_SIZE = 1
    private const val UNSUPPORTED = 415

    /** The EXIF orientations, as the rotation and mirror each one needs. */
    private val STEPS: Map<Int, Step> = mapOf(
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL to Step(NO_ROTATION, true),
        ExifInterface.ORIENTATION_ROTATE_180 to Step(HALF_TURN, false),
        ExifInterface.ORIENTATION_FLIP_VERTICAL to Step(HALF_TURN, true),
        ExifInterface.ORIENTATION_TRANSPOSE to Step(QUARTER_TURN, true),
        ExifInterface.ORIENTATION_ROTATE_90 to Step(QUARTER_TURN, false),
        ExifInterface.ORIENTATION_TRANSVERSE to Step(-QUARTER_TURN, true),
        ExifInterface.ORIENTATION_ROTATE_270 to Step(-QUARTER_TURN, false)
    )

    private class Step(val rotate: Float, val mirror: Boolean)

    fun prepare(source: File, destination: File)
    {
        val decoded = decodePhoto(source, MAX_DECODE, MAX_DECODE)
            ?: throw PhotoManagerError("That file is not a readable photo", UNSUPPORTED)
        val fitted = fit(decoded)
        val oriented = orient(fitted, ExifInterface(source.absolutePath).orientation())
        write(oriented, destination)
        recycle(decoded, fitted, oriented)
    }

    private fun fit(source: Bitmap): Bitmap
    {
        val scale = minOf(
            MAX_WIDTH.toFloat() / source.width,
            MAX_HEIGHT.toFloat() / source.height,
            NO_SCALE
        )
        if (scale == NO_SCALE) return source
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(MIN_SIZE),
            (source.height * scale).toInt().coerceAtLeast(MIN_SIZE),
            true
        )
    }

    private fun orient(source: Bitmap, orientation: Int): Bitmap
    {
        val matrix = matrixFor(orientation) ?: return source
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun matrixFor(orientation: Int): Matrix?
    {
        val step = STEPS[orientation] ?: return null
        return Matrix().apply {
            if (step.rotate != NO_ROTATION) setRotate(step.rotate)
            if (step.mirror) postScale(MIRRORED, NO_SCALE)
        }
    }

    private fun write(source: Bitmap, destination: File)
    {
        destination.parentFile?.mkdirs()
        destination.outputStream().use { output ->
            if (!source.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output))
            {
                throw PhotoManagerError("Could not encode that photo", UNSUPPORTED)
            }
        }
    }

    /** Everything but the last bitmap is a scratch copy and can go back to the heap. */
    private fun recycle(vararg bitmaps: Bitmap)
    {
        val keep = bitmaps.last()
        bitmaps.forEach { if (it !== keep) it.recycle() }
    }

    private fun ExifInterface.orientation(): Int = getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
    )
}
