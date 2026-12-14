package me.damon.glasshome

import android.content.Context
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import me.damon.glasshome.data.apps.AppOrder
import me.damon.glasshome.data.wallpaper.WallpaperStore
import me.damon.glasshome.model.wallpaper.ShuffleInterval
import me.damon.glasshome.ui.wallpapers.WallpapersActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import java.io.File

@RunWith(RobolectricTestRunner::class)
class WallpaperControlsTest
{
    private lateinit var context: Context
    private lateinit var controller: ActivityController<WallpapersActivity>

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        val folder = WallpaperStore.folderFor(context)
        folder.deleteRecursively()
        folder.mkdirs()
        File(folder, "photo.jpg").writeText("photo")
        controller = Robolectric.buildActivity(WallpapersActivity::class.java).setup()
    }

    @After
    fun tearDown()
    {
        controller.close()
        WallpaperStore.folderFor(context).deleteRecursively()
    }

    @Test
    fun `the interval control chooses a timed shuffle`()
    {
        controller.get().findViewById<TextView>(R.id.shuffleInterval).performClick()

        assertEquals(ShuffleInterval.MINUTES_15, WallpaperStore(
            WallpaperStore.folderFor(context), WallpaperStore.preferences(context)
        ).shuffle.interval())
    }

    @Test
    fun `never show excludes the current photo through the screen`()
    {
        controller.get().findViewById<TextView>(R.id.hidePhoto).performClick()

        val store = WallpaperStore(WallpaperStore.folderFor(context), WallpaperStore.preferences(context))
        assertTrue("photo.jpg" in store.choices.hidden())
        assertEquals(null, store.albums.chosen(store.albums.photos().filterNot { it.id in store.choices.hidden() }))
    }
}
