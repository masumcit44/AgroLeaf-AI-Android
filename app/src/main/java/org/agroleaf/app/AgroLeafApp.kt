package org.agroleaf.app

import android.app.Application

class AgroLeafApp : Application() {

    /** Manual dependency injection: other modules read their dependencies from here. */
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(appContext = this)
    }
}
