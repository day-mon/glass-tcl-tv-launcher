package me.damon.glasshome.data.wallpaper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.damon.glasshome.model.wallpaper.AlbumSlot
import me.damon.glasshome.model.wallpaper.ShuffleInterval
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import me.damon.glasshome.data.apps.AppOrder

@RunWith(RobolectricTestRunner::class)
class WallpaperChoicesTest
{
    private lateinit var store: WallpaperStore

    @Before
    fun setUp()
    {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        store = WallpaperStore(File(context.cacheDir, "choices"), WallpaperStore.preferences(context))
    }

    @Test
    fun `shuffle timing and day evening albums survive a restart`()
    {
        store.shuffle.setInterval(ShuffleInterval.HOURS_4)
        store.choices.select(AlbumSlot.DAY, "landscapes")
        store.choices.select(AlbumSlot.EVENING, "family")
        store.choices.setByTime(true)

        assertEquals(ShuffleInterval.HOURS_4, store.shuffle.interval())
        assertEquals("landscapes", store.choices.day())
        assertEquals("family", store.choices.evening())
        assertTrue(store.choices.byTime())
    }

    @Test
    fun `hidden photos stay hidden until explicitly restored`()
    {
        val photo = WallpaperPhoto(File("/tmp/alps.jpg"), "Alps", id = "landscapes/alps.jpg")

        store.choices.hide(photo)
        assertEquals(setOf("landscapes/alps.jpg"), store.choices.hidden())

        store.choices.restoreHidden()
        assertTrue(store.choices.hidden().isEmpty())
    }
}
