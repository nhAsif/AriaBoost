package com.ariaboost.app

import android.app.Application
import com.ariaboost.app.component.engine.Aria2ProcessManager
import com.ariaboost.app.di.AppContainer
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AriaBoostApp : Application() {
    internal val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var container: AppContainer
        private set

    val engineManager: Aria2ProcessManager
        get() = container.engineManager

    val repository: DownloadRepository
        get() = container.repository

    @Volatile
    var isActivityVisible: Boolean = false

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this, appScope, isAppVisibleProvider = { isActivityVisible }).also { it.initialize() }
    }
}
