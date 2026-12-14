package me.damon.glasshome.data.home

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import me.damon.glasshome.data.apps.AppOrder
import me.damon.glasshome.model.home.IconStyle
import me.damon.glasshome.model.home.LayoutMode
import me.damon.glasshome.model.home.PillMaterial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HomeRepositoryTest
{
    private lateinit var context: Context

    @Before
    fun setUp()
    {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppOrder.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `choosing a layout publishes it to the state`()
    {
        val repository = HomeRepository(context)

        repository.setLayout(LayoutMode.DOCK)

        assertEquals(LayoutMode.DOCK, repository.state.value.appearance.layout)
    }

    @Test
    fun `choices survive a new repository instance`()
    {
        HomeRepository(context).apply {
            setMaterial(PillMaterial.SOLID)
            setIcons(IconStyle.NAMES)
        }

        val reopened = HomeRepository(context).state.value.appearance

        assertEquals(PillMaterial.SOLID, reopened.material)
        assertEquals(IconStyle.NAMES, reopened.icons)
    }

    @Test
    fun `a saved order is kept across refreshes`()
    {
        val repository = HomeRepository(context)
        val packages = listOf("com.example.second", "com.example.first")

        repository.saveOrder(packages)
        runBlocking { repository.refresh() }

        assertEquals(packages, AppOrder(context).load())
    }

    @Test
    fun `hiding an app removes it from home but keeps it manageable`()
    {
        installApp("com.example.player", "Player")
        val repository = HomeRepository(context)
        runBlocking { repository.refresh() }

        repository.setAppHidden("com.example.player", true)

        assertTrue(repository.state.value.entries.isEmpty())
        assertEquals(listOf("com.example.player"), repository.state.value.allEntries.map { it.packageName })
        assertEquals(setOf("com.example.player"), repository.state.value.hiddenPackages)

        repository.setAppHidden("com.example.player", false)
        assertEquals(listOf("com.example.player"), repository.state.value.entries.map { it.packageName })
    }

    @Test
    fun `refreshing keeps the appearance the owner chose`()
    {
        val repository = HomeRepository(context)
        repository.setLayout(LayoutMode.DOCK)

        runBlocking { repository.refresh() }

        assertEquals(LayoutMode.DOCK, repository.state.value.appearance.layout)
        assertTrue(repository.state.value.entries.size >= 0)
    }

    private fun installApp(packageName: String, label: String)
    {
        val info = ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                this.packageName = packageName
                name = "$packageName.MainActivity"
                nonLocalizedLabel = label
                applicationInfo = ApplicationInfo().apply { this.packageName = packageName }
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        shadowOf(context.packageManager).addResolveInfoForIntent(intent, info)
    }
}
