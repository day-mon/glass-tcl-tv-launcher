package me.damon.glasshome.ext

import android.graphics.Bitmap
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WallpaperShadeTest
{
    @Test
    fun `a bright photograph earns extra scrim behind the labels`()
    {
        val dark = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        val bright = Bitmap.createBitmap(16, 9, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

        assertEquals(0f, wallpaperShade(dark))
        assertTrue(wallpaperShade(bright) > 0.6f)

        dark.recycle()
        bright.recycle()
    }
}
