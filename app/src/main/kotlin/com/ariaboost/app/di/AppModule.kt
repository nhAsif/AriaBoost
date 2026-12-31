package com.ariaboost.app.di

import android.content.Context
import android.content.Intent
import com.ariaboost.app.MainActivity
import com.ariaboost.app.component.downloads.DownloadDatabase
import com.ariaboost.app.component.engine.Aria2ProcessManager
import com.ariaboost.app.component.settings.SettingsDataStore
import com.ariaboost.app.component.system.DownloadNotificationHelper
import com.ariaboost.app.component.system.EngineHostCoordinator
import com.ariaboost.app.component.system.NetworkMonitor
import com.ariaboost.app.component.system.StorageHelper
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import com.ariaboost.app.service.DownloadActionReceiver
import com.ariaboost.app.service.DownloadForegroundService
import com.ariaboost.app.service.DownloadTransferJobService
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
        domainPartLimitDao = DownloadDatabase.getDomainPartLimitDao(context),
        websiteDownloadLimitDao = DownloadDatabase.getWebsiteDownloadLimitDao(context),
        savedHttpCredentialDao = DownloadDatabase.getSavedHttpCredentialDao(context),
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
