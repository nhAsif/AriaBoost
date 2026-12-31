package com.ariaboost.app.component.scheduler

import com.ariaboost.app.component.settings.AllDoneBehavior
import com.ariaboost.app.component.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRunnerTest {
    @Test
    fun allSixBehaviors_respectSmartDownloadGuard() {
        val cases = listOf(
            AllDoneBehavior.DEFAULT to Triple(false, false, false),
            AllDoneBehavior.EXIT_SERVICE to Triple(true, false, false),
            AllDoneBehavior.EXIT_UI_BACKGROUND to Triple(false, true, false),
            AllDoneBehavior.EXIT_UI_FORCED to Triple(false, false, true),
            AllDoneBehavior.EXIT_UI_BG_AND_SERVICE to Triple(true, true, false),
            AllDoneBehavior.EXIT_UI_FORCED_AND_SERVICE to Triple(true, false, true),
        )
        for ((behavior, expected) in cases) {
            val s = AppSettings(allDoneBehavior = behavior)
            val withoutSmart = AutomationRunner.decideAllDone(s, allSucceeded = true, smartDownloadEnabled = false)
            assertEquals("stopService for $behavior", expected.first, withoutSmart.shouldStopDownloadService)
            assertEquals("exitUiBg for $behavior", expected.second, withoutSmart.shouldExitUiIfBackground)
            assertEquals("exitUiForced for $behavior", expected.third, withoutSmart.shouldExitUiForced)

            val withSmart = AutomationRunner.decideAllDone(s, allSucceeded = true, smartDownloadEnabled = true)
            assertFalse("smart download must prevent stopping service for $behavior", withSmart.shouldStopDownloadService)
        }
    }

    @Test
    fun wifiOff_respectsOnlyWhenAllFinishedFlag() {
        val alwaysOff = AppSettings(autoWifiOffOnAllFinish = true, autoWifiOffOnlyWhenAllFinished = false)
        assertTrue(AutomationRunner.decideAllDone(alwaysOff, allSucceeded = false, smartDownloadEnabled = false).shouldTurnOffWifi)

        val onlySuccess = AppSettings(autoWifiOffOnAllFinish = true, autoWifiOffOnlyWhenAllFinished = true)
        assertFalse(AutomationRunner.decideAllDone(onlySuccess, allSucceeded = false, smartDownloadEnabled = false).shouldTurnOffWifi)
        assertTrue(AutomationRunner.decideAllDone(onlySuccess, allSucceeded = true, smartDownloadEnabled = false).shouldTurnOffWifi)
    }
}
