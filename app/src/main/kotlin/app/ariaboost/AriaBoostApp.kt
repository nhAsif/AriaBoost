package app.ariaboost

import android.app.Application
import android.content.Intent
import app.ariaboost.core.data.DownloadDatabase
import app.ariaboost.core.data.DownloadRepository
import app.ariaboost.core.data.SettingsDataStore
import app.ariaboost.core.engine.Aria2ProcessManager
import app.ariaboost.core.system.DownloadActionReceiver
import app.ariaboost.core.system.DownloadForegroundService
import app.ariaboost.core.system.DownloadNotificationHelper
import app.ariaboost.core.system.DownloadTransferJobService
import app.ariaboost.core.system.EngineHostCoordinator
import app.ariaboost.core.system.NetworkMonitor
import app.ariaboost.core.system.StorageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AriaBoostApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var engineManager: Aria2ProcessManager
        private set
    lateinit var repository: DownloadRepository
        private set
    private lateinit var networkMonitor: NetworkMonitor

    @Volatile
    var isActivityVisible: Boolean = false

    override fun onCreate() {
        super.onCreate()
        val database = DownloadDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        engineManager = Aria2ProcessManager(this)
        repository = DownloadRepository(this, database, settingsStore, engineManager)

        DownloadNotificationHelper.createChannels(this)
        DownloadNotificationHelper.launchIntentFactory = { ctx ->
            Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        DownloadActionReceiver.repositoryProvider = { repository }
        DownloadForegroundService.repositoryProvider = { repository }
        DownloadTransferJobService.repositoryProvider = { repository }

        repository.safCopyHandler = { task, file ->
            StorageHelper.copyToSafAndVerify(this, task, file)
        }
        repository.mediaScanHandler = { file ->
            StorageHelper.scanIntoMediaStore(this, file)
        }
        repository.onDownloadCompleted = { task ->
            DownloadNotificationHelper.showCompletedNotification(this, task)
        }
        repository.onQueueActivityChanged = { active ->
            if (!active) {
                EngineHostCoordinator.stopHost(this)
            }
        }

        networkMonitor = NetworkMonitor(this) { state ->
            appScope.launch {
                val s = repository.settings.value
                if ((s.wifiOnly && !state.isWifi) || (s.pauseOnMetered && state.isMetered) || !state.connected) {
                    repository.pauseAllActive()
                } else {
                    repository.handleNetworkChanged()
                }
            }
        }
        networkMonitor.register()
    }
}
