package io.github.man0s.kaimaki

import android.app.Application
import io.github.man0s.kaimaki.scenes.Engine

class KaimakiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Engine.init(this)
    }
}
