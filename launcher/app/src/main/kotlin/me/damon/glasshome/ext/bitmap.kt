package me.damon.glasshome.ext

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.util.Log
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The largest power-of-two subsample whose result still covers [target] pixels. A 24 MP photo
 * decoded whole costs about 96 MB, which a television has no reason to spare.
 */
fun sampleSizeFor(width: Int, height: Int, target: Int): Int
{
    var sample = 1
    while (width / (sample * 2) >= target && height / (sample * 2) >= target) sample *= 2
    return sample
}

/**
 * Decodes [file] so it covers [targetWidth] x [targetHeight] and no more. Returns null when the
 * file is not an image this device can read, or when there is no heap left to hold it.
 */
fun decodePhoto(file: File, targetWidth: Int, targetHeight: Int): Bitmap?
{
    if (targetWidth <= 0 || targetHeight <= 0) return null
    val bounds = imageBounds(file) ?: return null
    val decoded = decode(file, bounds, max(targetWidth, targetHeight)) ?: return null
    return shrinkToCover(decoded, targetWidth, targetHeight)
}

/** Header-only read: nothing beyond the options object is allocated. */
private fun imageBounds(file: File): BitmapFactory.Options?
{
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    return bounds.takeIf { it.outWidth > 0 && it.outHeight > 0 }
}

/** Null when the file is unreadable or the heap cannot hold it. */
private fun decode(file: File, bounds: BitmapFactory.Options, target: Int): Bitmap?
{
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, target)
    }
    return try
    {
        BitmapFactory.decodeFile(file.absolutePath, options)
    }
    catch (error: OutOfMemoryError)
    {
        // A photo big enough to exhaust the heap must cost one row, not the launcher.
        Log.w(TAG, "no heap for ${file.name}", error)
        null
    }
}

/** A power-of-two subsample can still land well above the screen, so shrink it to cover exactly. */
private fun shrinkToCover(decoded: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap
{
    val scale = max(targetWidth.toFloat() / decoded.width, targetHeight.toFloat() / decoded.height)
    if (scale >= 1f) return decoded

    val scaled = Bitmap.createScaledBitmap(
        decoded,
        (decoded.width * scale).roundToInt().coerceAtLeast(1),
        (decoded.height * scale).roundToInt().coerceAtLeast(1),
        true
    )
    if (scaled !== decoded) decoded.recycle()
    return scaled
}

/** Extra scrim for bright photographs, sampled where the app names and corner links sit. */
fun wallpaperShade(bitmap: Bitmap): Float
{
    val sample = Bitmap.createScaledBitmap(bitmap, SAMPLE_WIDTH, SAMPLE_HEIGHT, false)
    val pixels = IntArray(SAMPLE_WIDTH * SAMPLE_HEIGHT)
    sample.getPixels(pixels, 0, SAMPLE_WIDTH, 0, 0, SAMPLE_WIDTH, SAMPLE_HEIGHT)
    var luminance = 0.0
    var count = 0
    for (y in 0 until SAMPLE_HEIGHT)
    {
        for (x in 0 until SAMPLE_WIDTH)
        {
            if (x >= SAMPLE_WIDTH / 2 && y < SKYLINE_HEIGHT) continue
            val colour = pixels[y * SAMPLE_WIDTH + x]
            luminance += (Color.red(colour) * RED_WEIGHT + Color.green(colour) * GREEN_WEIGHT +
                    Color.blue(colour) * BLUE_WEIGHT) / CHANNEL_MAX
            count += 1
        }
    }
    if (sample !== bitmap) sample.recycle()
    val average = (luminance / count).toFloat()
    return ((average - SHADE_START) / (1f - SHADE_START)).coerceIn(0f, 1f) * MAX_EXTRA_SHADE
}

private const val SAMPLE_WIDTH = 16
private const val SAMPLE_HEIGHT = 9

/** The top two thirds of the sample: where the app names and corner links are drawn. */
private const val SKYLINE_HEIGHT = SAMPLE_HEIGHT * 2 / 3

private const val SHADE_START = 0.35f
private const val MAX_EXTRA_SHADE = 0.65f

// Rec. 709 luminance weights, and the channel value they expect.
private const val RED_WEIGHT = 0.2126
private const val GREEN_WEIGHT = 0.7152
private const val BLUE_WEIGHT = 0.0722
private const val CHANNEL_MAX = 255.0

private const val TAG = "PhotoDecode"
