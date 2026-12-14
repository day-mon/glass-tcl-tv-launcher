package me.damon.glasshome.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Trace
import kotlin.math.max
import kotlin.math.min

/**
 * Turns a coloured app icon into a white glass glyph.
 *
 * TV icons put a logo on a coloured tile in one of two arrangements: a white logo on a coloured
 * tile (Prime Video, Disney+), or a coloured logo on a white tile (Netflix, YouTube). Dropping the
 * colour turns the first into a grey box and the second into a white box, so the shape is recovered
 * from whichever of the two covers *less* of the icon, and painted white.
 */
object GlyphIcons
{
    /** Kept just under opaque so the wallpaper tints the glyph. */
    private const val MAX_ALPHA = 235

    private const val LIGHT_FLOOR = 0.72f
    private const val LIGHT_RANGE = 0.25f
    private const val DARK_FLOOR = 0.25f
    private const val DARK_RANGE = 0.45f

    /** A channel at or below this reads as background rather than ink. */
    private const val INKED_ALPHA = 40

    /** Above this share of light pixels the icon is treated as a coloured logo on a white tile. */
    private const val INVERT_ABOVE = 0.45f

    /** Returns null when the icon has no usable glyph: blank, or a solid block of colour. */
    fun of(icon: Drawable, size: Int): Drawable?
    {
        Trace.beginSection("glasshome:glyph")
        try
        {
            return bitmapOf(icon, size)
        } finally
        {
            Trace.endSection()
        }
    }

    private fun bitmapOf(icon: Drawable, size: Int): Drawable?
    {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val copy = icon.constantState?.newDrawable()?.mutate() ?: icon
        copy.setBounds(0, 0, size, size)
        copy.draw(Canvas(bitmap))
        if (!mask(bitmap)) return null
        return BitmapDrawable(null, bitmap)
    }

    private fun mask(bitmap: Bitmap): Boolean
    {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val (light, dark) = luminanceOf(pixels)
        val invert = light.sum() / pixels.size > INVERT_ABOVE
        paint(pixels, light, dark, invert)
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return isLogo(pixels, width, height)
    }

    /**
     * Per pixel: how white it is ([light]) and how far from white ([dark]). Transparent pixels stay
     * zero, which is what makes the sums below a coverage measure.
     */
    private fun luminanceOf(pixels: IntArray): Pair<FloatArray, FloatArray>
    {
        val light = FloatArray(pixels.size)
        val dark = FloatArray(pixels.size)
        for (index in pixels.indices)
        {
            val pixel = pixels[index]
            val alpha = (pixel ushr 24) and 0xFF
            val red = (pixel shr 16) and 0xFF
            val green = (pixel shr 8) and 0xFF
            val blue = pixel and 0xFF
            val high = max(red, max(green, blue))
            if (alpha == 0 || high == 0) continue

            val value = high / 255f * (alpha / 255f)
            val saturation = (high - min(red, min(green, blue))) / high.toFloat()
            light[index] = value * (1f - saturation)
            // Anything that is not white: how far the pixel sits from a white background.
            val luminance = (0.2126f * red + 0.7152f * green + 0.0722f * blue) / 255f
            dark[index] = (1f - luminance) * (alpha / 255f)
        }
        return light to dark
    }

    /** White only: the glyph takes the pill's light rather than the brand colour. */
    private fun paint(pixels: IntArray, light: FloatArray, dark: FloatArray, invert: Boolean)
    {
        for (index in pixels.indices)
        {
            val alpha = if (invert)
                (normalise(dark[index], DARK_FLOOR, DARK_RANGE) * MAX_ALPHA).toInt()
            else
                (normalise(light[index], LIGHT_FLOOR, LIGHT_RANGE) * MAX_ALPHA).toInt()
            pixels[index] = (alpha shl 24) or 0x00FFFFFF
        }
    }

    /**
     * A logo covers part of the icon; a photograph or a flat tile covers all of it. Sampling the
     * corners catches the latter cheaply, and the inked fraction catches the former.
     */
    private fun isLogo(pixels: IntArray, width: Int, height: Int): Boolean
    {
        val corner = { x: Int, y: Int -> ((pixels[y * width + x] ushr 24) and 0xFF) > INKED_ALPHA }
        val cornersInked = listOf(
            corner(1, 1), corner(width - 2, 1), corner(1, height - 2), corner(width - 2, height - 2)
        ).count { it }
        val inked = pixels.count { ((it ushr 24) and 0xFF) > INKED_ALPHA }.toFloat() / pixels.size
        return cornersInked < 4 && inked in 0.02f..0.75f
    }

    private fun normalise(value: Float, floor: Float, range: Float): Float =
        ((value - floor) / range).coerceIn(0f, 1f)
}
