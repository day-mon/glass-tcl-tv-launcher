package me.damon.glasshome.data.wallpaper

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import me.damon.glasshome.data.apps.AppOrder
import me.damon.glasshome.data.cloud.B2Config
import me.damon.glasshome.data.cloud.B2ConfigStore
import me.damon.glasshome.data.cloud.B2Key
import me.damon.glasshome.data.cloud.FakeB2Transport
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
        B2ConfigStore(context).write(
            B2Config(
                endpoint = "https://s3.us-west-004.backblazeb2.com",
                bucket = "damon-glasshome",
                prefix = "glasshome",
                read = B2Key("read-id", "read-secret"),
                manager = null
            )
        )
        repository = WallpaperRepository(context, transport)
    }

    @Test
    fun `the manifest is read with the read key and exposed as an album`()
    {
        val synced = runBlocking { repository.sync(force = true) }

        assertTrue(synced)
        assertTrue(repository.state.value.albums.any { it.id == "landscapes" })
        assertEquals(B2Key("read-id", "read-secret"), transport.readKeys.first())
        assertTrue(WallpaperManifest.fileFor(WallpaperStore.folderFor(context)).readText().contains("alps.jpg"))
    }

    @Test
    fun `an invalid update leaves the previous manifest intact`()
    {
        runBlocking { repository.sync(force = true) }
        transport.manifest = null

        val synced = runBlocking { repository.sync(force = true) }

        assertFalse(synced)
        assertTrue(WallpaperManifest.fileFor(WallpaperStore.folderFor(context)).readText().contains("alps.jpg"))
    }

    @Test
    fun `an unconfigured bucket never reaches the network`()
    {
        B2ConfigStore(context).clear()

        assertFalse(runBlocking { repository.sync(force = true) })
        assertTrue(transport.readKeys.isEmpty())
    }

    private fun manifest(): JSONObject = JSONObject()
        .put("version", 1)
        .put(
            "albums",
            JSONArray().put(
                JSONObject()
                    .put("id", "landscapes")
                    .put("label", "Landscapes")
                    .put(
                        "photos",
                        JSONArray().put(
                            JSONObject()
                                .put("id", "alps.jpg")
                                .put("label", "Alps")
                                .put("key", "glasshome/landscapes/alps.jpg")
                                .put("bytes", 100)
                        )
                    )
            )
        )
}
