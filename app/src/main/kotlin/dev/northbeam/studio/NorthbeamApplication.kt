package dev.northbeam.studio

import android.app.Application

class NorthbeamApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        container.engine.release()
        super.onTerminate()
    }
}
