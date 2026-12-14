package me.damon.glasshome.data.apps

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppVisibilityTest
{
    private lateinit var context: Context

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `hidden apps can be restored after reopening the launcher`()
    {
        val visibility = AppVisibility(context)
        visibility.set("com.example.player", true)

        assertEquals(setOf("com.example.player"), AppVisibility(context).hidden())

        AppVisibility(context).set("com.example.player", false)
        assertEquals(emptySet<String>(), AppVisibility(context).hidden())
    }
}
