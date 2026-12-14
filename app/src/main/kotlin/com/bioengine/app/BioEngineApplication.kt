package com.bioengine.app

import android.app.Application
import com.bioengine.app.adapters.BioEngineBackgroundJobService
import com.bioengine.app.di.AppContainer

class BioEngineApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer.createDefault(this)
        BioEngineBackgroundJobService.schedulePeriodic(this)
    }
}
