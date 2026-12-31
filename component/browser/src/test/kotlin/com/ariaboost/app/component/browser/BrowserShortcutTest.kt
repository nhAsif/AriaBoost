package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserShortcutTest {

    @Test
    fun csvRoundTrip_preservesOrderAndIgnoresInvalidEntries() {
        val input = listOf(
            BrowserShortcut.BACK,
            BrowserShortcut.RELOAD,
            BrowserShortcut.DARK_MODE,
            BrowserShortcut.QR_SCAN,
        )
        val csv = BrowserShortcut.toCsv(input)
        val parsed = BrowserShortcut.parseCsv(csv)
        assertEquals(input, parsed)

        val withInvalid = BrowserShortcut.parseCsv("HOME,UNKNOWN_ITEM,TABS,HOME")
        assertEquals(listOf(BrowserShortcut.HOME, BrowserShortcut.TABS), withInvalid)
    }

    @Test
    fun parseCsv_emptyFallsBackToDefault() {
        assertEquals(BrowserShortcut.DEFAULT_STRIP, BrowserShortcut.parseCsv(""))
        assertEquals(BrowserShortcut.DEFAULT_ADDRESS_BAR, BrowserShortcut.parseCsv("invalid", BrowserShortcut.DEFAULT_ADDRESS_BAR))
    }
}
