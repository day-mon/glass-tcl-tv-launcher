package me.damon.glasshome.data.wallpaper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.damon.glasshome.model.wallpaper.WallpaperPhoto
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import me.damon.glasshome.data.apps.AppOrder

@RunWith(RobolectricTestRunner::class)
class WallpaperStoreTest
{
    private lateinit var context: Context
    private lateinit var folder: File
    private lateinit var store: WallpaperStore

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        folder = File(context.cacheDir, "wallpapers").apply {
            deleteRecursively()
        mkdirs()
        }
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        store = WallpaperStore(folder, WallpaperStore.preferences(context))
    }

    @After
    fun tearDown()
    {
        folder.deleteRecursively()
    }

    private fun photo(name: String): File = File(folder, name).apply { writeText(name) }

    @Test
    fun `only images are offered, in a stable order`()
    {
        photo("b.JPG")
        photo("a.jpg")
        photo("c.png")
        photo("notes.txt")
        File(folder, "nested").mkdirs()

        assertEquals(listOf("a", "b", "c"), store.albums.photos().map { it.label })
    }

    @Test
    fun `nothing chosen yet falls back to the first photo`()
    {
        photo("a.jpg")
        photo("b.jpg")

        assertEquals("a.jpg", store.albums.chosen(store.albums.photos())?.file?.name)
    }

    @Test
    fun `an empty album has nothing to show`()
    {
        assertTrue(store.albums.photos().isEmpty())
        assertNull(store.albums.chosen(store.albums.photos()))
        assertNull(store.albums.next(emptyList(), null))
    }

    @Test
    fun `a chosen photo comes back and survives the choice disappearing`()
    {
        photo("a.jpg")
        photo("b.jpg")
        val photos = store.albums.photos()

        store.albums.choose(photos[1])
        assertEquals("b.jpg", store.albums.chosen(photos)?.file?.name)

        // The owner deleted the photo they had chosen: show the album rather than nothing.
        File(folder, "b.jpg").delete()
        assertEquals("a.jpg", store.albums.chosen(store.albums.photos())?.file?.name)
    }

    @Test
    fun `next wraps around the album`()
    {
        photo("a.jpg")
        photo("b.jpg")
        photo("c.jpg")
        val photos = store.albums.photos()

        assertEquals("b.jpg", store.albums.next(photos, photos[0])?.file?.name)
        assertEquals("c.jpg", store.albums.next(photos, photos[1])?.file?.name)
        assertEquals("a.jpg", store.albums.next(photos, photos[2])?.file?.name)
        assertEquals("a.jpg", store.albums.next(photos, null)?.file?.name)
    }

    @Test
    fun `the bundled photograph can be chosen while the album has photos`()
    {
        photo("a.jpg")
        photo("b.jpg")
        val photos = store.albums.photos()

        store.albums.choose(null)
        assertNull(store.albums.chosen(photos))

        // ...and choosing a photo afterwards still works.
        store.albums.choose(photos[1])
        assertEquals("b.jpg", store.albums.chosen(photos)?.file?.name)
    }

    @Test
    fun `shuffle is off until it is asked for, and is remembered`()
    {
        assertFalse(store.shuffle.on())

        store.shuffle.setOn(true)
        assertTrue(WallpaperStore(folder, WallpaperStore.preferences(context)).shuffle.on())
    }

    @Test
    fun `a missing album folder is created`()
    {
        val missing = File(context.cacheDir, "not-there-yet")
        missing.deleteRecursively()

        WallpaperStore(missing, WallpaperStore.preferences(context))

        assertTrue(missing.isDirectory)
    }

    @Test
    fun `photos without an extension are ignored`()
    {
        photo("no-extension")
        photo("real.jpg")

        assertEquals(listOf<WallpaperPhoto>(WallpaperPhoto(File(folder, "real.jpg"), "real")), store.albums.photos())
    }
}
