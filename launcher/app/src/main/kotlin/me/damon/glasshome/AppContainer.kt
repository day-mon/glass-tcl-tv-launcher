package me.damon.glasshome

import android.content.Context
import me.damon.glasshome.data.cloud.B2PhotoService
import me.damon.glasshome.data.diagnostics.SystemStatsReader
import me.damon.glasshome.data.home.HomeRepository
import me.damon.glasshome.data.settings.RemoteButtons
import me.damon.glasshome.data.wallpaper.WallpaperRepository

/** Holds the objects that outlive a single screen. */
class AppContainer(context: Context)
{
    private val appContext = context.applicationContext
    val homeRepository: HomeRepository by lazy { HomeRepository(appContext) }
    val remoteButtons: RemoteButtons by lazy { RemoteButtons(appContext) }
    val wallpaperRepository: WallpaperRepository by lazy { WallpaperRepository(appContext) }
    val b2PhotoService: B2PhotoService by lazy {
        B2PhotoService(appContext, onManifestUrl = { url -> wallpaperRepository.manifestSource.set(url) })
    }
    val systemStatsReader: SystemStatsReader by lazy { SystemStatsReader(appContext) }
}
