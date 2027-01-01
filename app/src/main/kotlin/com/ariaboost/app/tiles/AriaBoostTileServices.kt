package com.ariaboost.app.tiles

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.ariaboost.app.AriaBoostApp
import com.ariaboost.app.MainActivity
import com.ariaboost.app.R
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.QuickSettingsTileAction
import com.ariaboost.app.component.system.EngineHostCoordinator
import com.ariaboost.app.feature.browser.IncognitoActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

abstract class AriaBoostBaseTileService : TileService() {
    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    protected abstract fun selectAction(settings: AppSettings): QuickSettingsTileAction

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? AriaBoostApp ?: return
        val action = selectAction(app.repository.settings.value)
        when (action) {
            QuickSettingsTileAction.START_PAUSE_ALL -> {
                tileScope.launch {
                    val hasActive = app.repository.tasks.value.any { it.status == DownloadStatus.ACTIVE }
                    if (hasActive) app.repository.pauseAllActive() else app.repository.resumeAllPaused()
                    refreshTile()
                }
            }
            QuickSettingsTileAction.START_PAUSE_SCHEDULED -> {
                tileScope.launch {
                    val hasActiveScheduled = app.repository.tasks.value.any {
                        it.isScheduled && it.status == DownloadStatus.ACTIVE
                    }
                    if (hasActiveScheduled) {
                        app.repository.pauseScheduledDownloads()
                    } else {
                        app.repository.startScheduledDownloads()
                    }
                    refreshTile()
                }
            }
            QuickSettingsTileAction.TOGGLE_SMART_DOWNLOAD -> {
                tileScope.launch {
                    app.container.settingsStore.update { s ->
                        s.copy(phase12 = s.phase12.copy(smartDownloadEnabled = !s.phase12.smartDownloadEnabled))
                    }
                    refreshTile()
                }
            }
            QuickSettingsTileAction.TOGGLE_CUSTOM_DNS -> {
                tileScope.launch {
                    app.container.settingsStore.update { s ->
                        s.copy(phase12 = s.phase12.copy(customDnsEnabled = !s.phase12.customDnsEnabled))
                    }
                    refreshTile()
                }
            }
            QuickSettingsTileAction.OPEN_BROWSER -> {
                launchActivityAndCollapse(
                    Intent(this, MainActivity::class.java).apply {
                        this.action = MainActivity.ACTION_OPEN_BROWSER
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                )
            }
            QuickSettingsTileAction.NEW_TAB -> {
                launchActivityAndCollapse(
                    Intent(this, MainActivity::class.java).apply {
                        this.action = MainActivity.ACTION_NEW_TAB
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                )
            }
            QuickSettingsTileAction.NEW_INCOGNITO_TAB -> {
                launchActivityAndCollapse(
                    Intent(this, IncognitoActivity::class.java).apply {
                        this.action = MainActivity.ACTION_NEW_INCOGNITO_TAB
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                )
            }
            QuickSettingsTileAction.EXIT_SERVICE -> {
                tileScope.launch {
                    app.repository.pauseAllActive()
                    EngineHostCoordinator.stopHost(this@AriaBoostBaseTileService)
                    refreshTile()
                }
            }
            QuickSettingsTileAction.EXIT_APP_AND_SERVICE -> {
                tileScope.launch {
                    app.repository.pauseAllActive()
                    EngineHostCoordinator.stopHost(this@AriaBoostBaseTileService)
                    sendBroadcast(
                        Intent(MainActivity.ACTION_EXIT_APP).setPackage(packageName),
                    )
                    refreshTile()
                }
            }
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = application as? AriaBoostApp ?: return
        val settings = app.repository.settings.value
        val action = selectAction(settings)
        val tasks = app.repository.tasks.value

        tile.label = action.label
        tile.icon = Icon.createWithResource(this, R.drawable.ic_qs_tile)
        tile.state = when (action) {
            QuickSettingsTileAction.START_PAUSE_ALL -> {
                if (tasks.any { it.status == DownloadStatus.ACTIVE }) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            }
            QuickSettingsTileAction.START_PAUSE_SCHEDULED -> {
                if (tasks.any { it.isScheduled && it.status == DownloadStatus.ACTIVE }) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            }
            QuickSettingsTileAction.TOGGLE_SMART_DOWNLOAD -> {
                if (settings.phase12.smartDownloadEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            }
            QuickSettingsTileAction.TOGGLE_CUSTOM_DNS -> {
                if (settings.phase12.customDnsEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            }
            QuickSettingsTileAction.OPEN_BROWSER,
            QuickSettingsTileAction.NEW_TAB,
            QuickSettingsTileAction.NEW_INCOGNITO_TAB,
            QuickSettingsTileAction.EXIT_SERVICE,
            QuickSettingsTileAction.EXIT_APP_AND_SERVICE,
            -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (action) {
                QuickSettingsTileAction.START_PAUSE_ALL -> {
                    val active = tasks.count { it.status == DownloadStatus.ACTIVE }
                    if (active > 0) "$active active" else "Paused"
                }
                QuickSettingsTileAction.TOGGLE_SMART_DOWNLOAD -> if (settings.phase12.smartDownloadEnabled) "On" else "Off"
                QuickSettingsTileAction.TOGGLE_CUSTOM_DNS -> if (settings.phase12.customDnsEnabled) "On" else "Off"
                else -> null
            }
        }
        tile.updateTile()
    }

    private fun launchActivityAndCollapse(intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                intent.action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class PrimaryTileService : AriaBoostBaseTileService() {
    override fun selectAction(settings: AppSettings): QuickSettingsTileAction =
        settings.phase12.qsTilePrimaryAction
}

class SecondaryTileService : AriaBoostBaseTileService() {
    override fun selectAction(settings: AppSettings): QuickSettingsTileAction =
        settings.phase12.qsTileSecondaryAction
}

class TertiaryTileService : AriaBoostBaseTileService() {
    override fun selectAction(settings: AppSettings): QuickSettingsTileAction =
        settings.phase12.qsTileTertiaryAction
}

class QuaternaryTileService : AriaBoostBaseTileService() {
    override fun selectAction(settings: AppSettings): QuickSettingsTileAction =
        settings.phase12.qsTileQuaternaryAction
}
