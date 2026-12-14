package me.damon.glasshome

import android.app.Application

class GlassHomeApplication : Application()
{
    val container: AppContainer by lazy { AppContainer(this) }
}
