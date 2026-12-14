package me.damon.glasshome.data.wallpaper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import me.damon.glasshome.data.cloud.FakeB2Transport
import me.damon.glasshome.data.apps.AppOrder

@RunWith(RobolectricTestRunner::class)
class WallpaperSyncTest
{
    private lateinit var context: Context
    private lateinit var transport: FakeB2Transport
    private lateinit var repository: WallpaperRepository

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        WallpaperStore.folderFor(context).deleteRecursively()
        transport = FakeB2Transport()
        transport.manifest = manifest()
        repository = WallpaperRepository(context, transport)
        repository.albums.setManifestUrl("https://cdn.example.com/manifest.json")
    }

    @Test
    fun `a valid published manifest is written and exposed as an album`()
    {
        val synced = runBlocking { repository.sync(force = true) }

        assertTrue(synced)
        assertTrue(repository.state.value.albums.any { it.id == "landscapes" })
        assertTrue(WallpaperManifest.fileFor(WallpaperStore.folderFor(context)).readText().contains("alps"))
    }

    @Test
    fun `an invalid update leaves the previous manifest intact`()
    {
        runBlocking { repository.sync(force = true) }
        transport.rawResponse = "not json"

        val synced = runBlocking { repository.sync(force = true) }

        assertFalse(synced)
        assertTrue(WallpaperManifest.fileFor(WallpaperStore.folderFor(context)).readText().contains("alps"))
    }

    private fun manifest(): JSONObject = JSONObject()
        .put("version", 1)
        .put("albums", JSONArray().put(
            JSONObject()
                .put("id", "landscapes")
                .put("label", "Landscapes")
                .put("photos", JSONArray().put(
                    JSONObject()
                        .put("id", "alps.jpg")
                        .put("label", "Alps")
                        .put("url", "https://cdn.example.com/alps.jpg")
                        .put("bytes", 100)
                ))
        ))
}
