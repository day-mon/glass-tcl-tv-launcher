package me.damon.glasshome.data.settings

import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import me.damon.glasshome.model.settings.ButtonAction
import me.damon.glasshome.model.settings.persisted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import me.damon.glasshome.data.apps.AppOrder

@RunWith(RobolectricTestRunner::class)
class RemoteButtonsTest
{
    private lateinit var context: Context

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `nothing is mapped by default`()
    {
        val buttons = RemoteButtons(context)

        assertTrue(buttons.read().isEmpty())
        assertEquals(ButtonAction.None, buttons.actionFor(4062))
    }

    @Test
    fun `a written action comes back`()
    {
        val netflix = ButtonAction.LaunchApp(
            ComponentName("com.netflix.ninja", "com.netflix.ninja.MainActivity")
        )
        val buttons = RemoteButtons(context)

        buttons.set(4062, netflix)
        buttons.set(183, ButtonAction.CycleLayout)

        assertEquals(netflix, buttons.actionFor(4062))
        assertEquals(ButtonAction.CycleLayout, buttons.actionFor(183))
        assertEquals(
            mapOf(183 to ButtonAction.CycleLayout, 4062 to netflix),
            buttons.read()
        )
    }

    @Test
    fun `a removed button is gone`()
    {
        val buttons = RemoteButtons(context)
        buttons.set(4062, ButtonAction.Settings)

        buttons.remove(4062)

        assertTrue(buttons.read().isEmpty())
        assertEquals(ButtonAction.None, buttons.actionFor(4062))
        assertEquals(false, buttons.has(4062))
    }

    @Test
    fun `an unknown saved value does nothing`()
    {
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString("button_999", "SIDEWAYS").commit()

        assertEquals(ButtonAction.None, RemoteButtons(context).actionFor(999))
    }

    @Test
    fun `actions survive a round trip through their persisted form`()
    {
        val app = ButtonAction.LaunchApp(ComponentName("com.example", "com.example.Main"))

        listOf(
            ButtonAction.None,
            ButtonAction.Settings,
            ButtonAction.Wallpapers,
            ButtonAction.Diagnostics,
            ButtonAction.CycleLayout,
            app
        ).forEach { action ->
            assertEquals(action, ButtonAction.parse(action.persisted()))
        }
    }
}
