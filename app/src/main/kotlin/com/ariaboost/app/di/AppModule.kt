package com.ariaboost.app.di

import android.content.Context
import android.content.Intent
import com.ariaboost.app.MainActivity
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadDatabase
import com.ariaboost.app.component.downloads.ScheduleConfigEntity
import com.ariaboost.app.component.extractors.BatchPatternConfig
import com.ariaboost.app.component.extractors.BatchUrlGenerator
import com.ariaboost.app.component.extractors.CloudAuthStore
import com.ariaboost.app.component.engine.Aria2ProcessManager
import com.ariaboost.app.component.scheduler.AutomationRunner
import com.ariaboost.app.component.scheduler.OldLinksCleanupWorker
import com.ariaboost.app.component.scheduler.SchedulerAlarmManager
import com.ariaboost.app.component.scheduler.SchedulerReceiver
import com.ariaboost.app.component.scheduler.WifiToggleHelper
import com.ariaboost.app.component.sdk.DownloaderSdkDelegate
import com.ariaboost.app.component.sdk.DownloaderSdkService
import com.ariaboost.app.component.sdk.SdkAccessStore
import com.ariaboost.app.component.sdk.SdkDownloadSummary
import com.ariaboost.app.component.settings.SettingsDataStore
import com.ariaboost.app.component.system.AlertFeedbackHelper
import com.ariaboost.app.component.system.DiagnosticsLogger
import com.ariaboost.app.component.system.DownloadFeedbackEvent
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
    private val isAppVisibleProvider: () -> Boolean = { false },
) {
    val engineManager: Aria2ProcessManager = Aria2ProcessManager(context)
    val settingsStore: SettingsDataStore = SettingsDataStore(context)
    val cloudAuthStore: CloudAuthStore = CloudAuthStore(context)
    val sdkAccessStore: SdkAccessStore = SdkAccessStore(context)
    val databaseDao = DownloadDatabase.getDao(context)
    val scheduleConfigDao = DownloadDatabase.getScheduleConfigDao(context)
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
            val s = repository.settings.value
            DownloadNotificationHelper.showCompletedNotification(
                context = context,
                taskId = task.id,
                fileName = task.fileName,
                sizeBytes = task.totalBytes.coerceAtLeast(task.completedBytes),
                settings = s,
                categoryName = task.category.name,
            )
            AlertFeedbackHelper.trigger(
                context = context,
                event = DownloadFeedbackEvent.COMPLETE,
                settings = s,
                toastMessage = "Finished: ${task.fileName}",
            )
            if (s.autoRemoveLinkAfterFinish) {
                appScope.launch { repository.removeTask(task.id, deleteFiles = false) }
            }
        }
        repository.onQueueActivityChanged = { active ->
            if (active) {
                EngineHostCoordinator.startHost(
                    context = context,
                    isAppVisible = isAppVisibleProvider(),
                )
            } else {
                val s = repository.settings.value
                val decision = AutomationRunner.decideAllDone(
                    settings = s,
                    allSucceeded = repository.tasks.value.none { it.status == com.ariaboost.app.component.downloads.DownloadStatus.ERROR },
                    smartDownloadEnabled = false,
                )
                if (decision.shouldTurnOffWifi) {
                    WifiToggleHelper.setWifiEnabledBestEffort(context, enable = false)
                }
                EngineHostCoordinator.stopHost(context)
            }
        }
        SchedulerReceiver.onStartSchedule = { scheduleId, _, speedLimitKbps, customRetryCount, _ ->
            repository.startScheduledDownloads(
                scheduleId = scheduleId,
                speedLimitKbps = speedLimitKbps,
                customRetryCount = customRetryCount,
            )
        }
        SchedulerReceiver.onStopSchedule = { scheduleId ->
            repository.pauseScheduledDownloads(scheduleId = scheduleId)
        }
        appScope.launch {
            val s = repository.settings.value
            DiagnosticsLogger.enabled = s.phase12.diagnosticsEnabled
            OldLinksCleanupWorker.schedule(context, s.autoDeleteOldLinksDays, s.autoDeleteOldLinksOnlyFinished)
        }
        sdkAccessStore.onAppRevoked = { pkg ->
            DownloaderSdkService.activeInstance?.revokeForPackage(pkg)
        }
        DownloaderSdkService.accessStoreProvider = { sdkAccessStore }
        DownloaderSdkService.delegateProvider = {
            object : DownloaderSdkDelegate {
                override fun isMasterEnabled(): Boolean = repository.settings.value.phase12.sdkAllowOtherApps

                override fun addDownload(
                    callerPackage: String,
                    url: String,
                    fileName: String,
                    overwrite: Boolean,
                    useCredentials: Boolean,
                ): Result<String> = kotlinx.coroutines.runBlocking {
                    repository.addDownload(AddDownloadRequest(url = url, fileName = fileName))
                }

                override fun pauseDownload(callerPackage: String, id: String, allowAll: Boolean): Boolean =
                    kotlinx.coroutines.runBlocking {
                        if (repository.tasks.value.none { it.id == id }) return@runBlocking false
                        repository.pauseTask(id)
                        true
                    }

                override fun resumeDownload(callerPackage: String, id: String, allowAll: Boolean): Boolean =
                    kotlinx.coroutines.runBlocking {
                        if (repository.tasks.value.none { it.id == id }) return@runBlocking false
                        repository.resumeTask(id)
                        true
                    }

                override fun removeDownload(callerPackage: String, id: String, deleteFiles: Boolean, allowAll: Boolean): Boolean =
                    kotlinx.coroutines.runBlocking {
                        if (repository.tasks.value.none { it.id == id }) return@runBlocking false
                        repository.removeTask(id, deleteFiles = deleteFiles)
                        true
                    }

                override fun listDownloads(callerPackage: String, allowAll: Boolean): List<SdkDownloadSummary> =
                    repository.tasks.value.map { t ->
                        SdkDownloadSummary(
                            id = t.id,
                            url = t.url,
                            fileName = t.fileName,
                            status = t.status.name,
                            completedBytes = t.completedBytes,
                            totalBytes = t.totalBytes,
                            speedBytesPerSec = t.downloadSpeed,
                        )
                    }

                override fun resolveOpenUri(callerPackage: String, id: String, allowAll: Boolean): android.net.Uri? {
                    val task = repository.tasks.value.firstOrNull { it.id == id } ?: return null
                    return task.safTreeUri?.let(android.net.Uri::parse)
                }
            }
        }
        networkMonitor.register()
    }

    suspend fun saveScheduleConfig(config: ScheduleConfigEntity) {
        scheduleConfigDao.upsert(config)
        SchedulerAlarmManager.scheduleNext(context, config)
    }

    suspend fun enqueueBatch(config: BatchPatternConfig, template: AddDownloadRequest): Int {
        var queued = 0
        for (chunk in BatchUrlGenerator.generateChunked(config, maxItems = 10_000L)) {
            for (url in chunk) {
                repository.addDownload(template.copy(url = url, fileName = "")).onSuccess { queued++ }
            }
        }
        return queued
    }
}
