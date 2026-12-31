package com.ariaboost.app.component.scheduler

import com.ariaboost.app.component.settings.AllDoneBehavior
import com.ariaboost.app.component.settings.AppSettings

data class AutomationDecision(
    val shouldTurnOffWifi: Boolean,
    val shouldStopDownloadService: Boolean,
    val shouldExitUiIfBackground: Boolean,
    val shouldExitUiForced: Boolean,
)

object AutomationRunner {
    /**
     * Pure decision matrix for post-queue automation rules.
     * Ensures active smart-download service is never killed when rule forbids it.
     */
    fun decideAllDone(
        settings: AppSettings,
        allSucceeded: Boolean,
        smartDownloadEnabled: Boolean,
    ): AutomationDecision {
        val turnOffWifi = when {
            !settings.autoWifiOffOnAllFinish -> false
            settings.autoWifiOffOnlyWhenAllFinished -> allSucceeded
            else -> true
        }

        val (stopService, exitUiBg, exitUiForced) = when (settings.allDoneBehavior) {
            AllDoneBehavior.DEFAULT -> Triple(false, false, false)
            AllDoneBehavior.EXIT_SERVICE -> Triple(!smartDownloadEnabled, false, false)
            AllDoneBehavior.EXIT_UI_BACKGROUND -> Triple(false, true, false)
            AllDoneBehavior.EXIT_UI_FORCED -> Triple(false, false, true)
            AllDoneBehavior.EXIT_UI_BG_AND_SERVICE -> Triple(!smartDownloadEnabled, true, false)
            AllDoneBehavior.EXIT_UI_FORCED_AND_SERVICE -> Triple(!smartDownloadEnabled, false, true)
        }

        return AutomationDecision(
            shouldTurnOffWifi = turnOffWifi,
            shouldStopDownloadService = stopService,
            shouldExitUiIfBackground = exitUiBg,
            shouldExitUiForced = exitUiForced,
        )
    }
}
