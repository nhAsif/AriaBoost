package app.ariaboost

import android.app.Application
import app.ariaboost.component.engine.Aria2ProcessManager
import app.ariaboost.di.AppContainer
import app.ariaboost.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AriaBoostApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
        container = AppContainer(this, appScope).also { it.initialize() }
    }
}
