package app.ariaboost.di

import android.content.Context
import android.content.Intent
import app.ariaboost.MainActivity
import app.ariaboost.component.downloads.DownloadDatabase
import app.ariaboost.component.engine.Aria2ProcessManager
import app.ariaboost.component.settings.SettingsDataStore
import app.ariaboost.component.system.DownloadNotificationHelper
import app.ariaboost.component.system.EngineHostCoordinator
import app.ariaboost.component.system.NetworkMonitor
import app.ariaboost.component.system.StorageHelper
import app.ariaboost.integration.downloadengine.DownloadRepository
import app.ariaboost.service.DownloadActionReceiver
import app.ariaboost.service.DownloadForegroundService
import app.ariaboost.service.DownloadTransferJobService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class AppContainer(
    private val context: Context,
    private val appScope: CoroutineScope,
) {
    val engineManager: Aria2ProcessManager = Aria2ProcessManager(context)
    val settingsStore: SettingsDataStore = SettingsDataStore(context)
    val databaseDao = DownloadDatabase.getDao(context)
    val repository: DownloadRepository = DownloadRepository(
        context = context,
        dao = databaseDao,
        settingsStore = settingsStore,
        engineManager = engineManager,
    )
    private val networkMonitor: NetworkMonitor = NetworkMonitor(context) { state ->
        appScope.launch {
            val s = repository.settings.value
            if ((s.wifiOnly && !state.isWifi) || (s.pauseOnMetered && state.isMetered) || !state.connected) {
                repository.pauseAllActive()
            } else {
                repository.handleNetworkChanged()
            }
        }
    }

    fun initialize() {
        DownloadNotificationHelper.createChannels(context)
        DownloadNotificationHelper.actionReceiverClass = DownloadActionReceiver::class.java
        DownloadNotificationHelper.launchIntentFactory = { ctx ->
            Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        }
        EngineHostCoordinator.foregroundServiceClass = DownloadForegroundService::class.java
        EngineHostCoordinator.transferJobServiceClass = DownloadTransferJobService::class.java
        DownloadActionReceiver.repositoryProvider = { repository }
        DownloadForegroundService.repositoryProvider = { repository }
        DownloadTransferJobService.repositoryProvider = { repository }

        repository.safCopyHandler = { task, file ->
            StorageHelper.copyToSafAndVerify(context, task.safTreeUri, task.fileName, file)
        }
        repository.mediaScanHandler = { file ->
            StorageHelper.scanIntoMediaStore(context, file)
        }
        repository.onDownloadCompleted = { task ->
            DownloadNotificationHelper.showCompletedNotification(
                context,
                task.id,
                task.fileName,
                task.totalBytes.coerceAtLeast(task.completedBytes),
            )
        }
        repository.onQueueActivityChanged = { active ->
            if (!active) {
                EngineHostCoordinator.stopHost(context)
            }
        }
        networkMonitor.register()
    }
}
