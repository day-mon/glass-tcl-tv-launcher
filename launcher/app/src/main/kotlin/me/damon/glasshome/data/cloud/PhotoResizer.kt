package me.damon.glasshome.data.cloud

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import me.damon.glasshome.ext.decodePhoto
import java.io.File

/** Converts one upload to an orientation-correct, metadata-free 4K JPEG. */
object PhotoResizer
{
    fun prepare(source: File, destination: File)
    {
        val decoded = decodePhoto(source, MAX_DECODE, MAX_DECODE)
            ?: throw PhotoManagerError("That file is not a readable photo", 415)
        val fitted = fit(decoded)
        val oriented = orient(fitted, ExifInterface(source.absolutePath).orientation())
        destination.parentFile?.mkdirs()
        destination.outputStream().use { output ->
            if (!oriented.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output))
            {
                throw PhotoManagerError("Could not encode that photo", 415)
            }
        }
        if (oriented !== decoded) oriented.recycle()
        if (fitted !== decoded && fitted !== oriented) fitted.recycle()
        if (decoded !== fitted && decoded !== oriented) decoded.recycle()
    }

    private fun fit(source: Bitmap): Bitmap
    {
        val scale = minOf(
            MAX_WIDTH.toFloat() / source.width,
            MAX_HEIGHT.toFloat() / source.height,
            1f
        )
        if (scale == 1f) return source
        return Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun orient(source: Bitmap, orientation: Int): Bitmap
    {
        val matrix = Matrix()
        when (orientation)
        {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)

            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)

            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)

            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)

            else -> return source
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun ExifInterface.orientation(): Int = getAttributeInt(
        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
    )

    private const val MAX_WIDTH = 3840
    private const val MAX_HEIGHT = 2160
    private const val MAX_DECODE = 3840
    private const val JPEG_QUALITY = 92
}
