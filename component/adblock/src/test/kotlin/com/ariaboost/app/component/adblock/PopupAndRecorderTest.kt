package com.ariaboost.app.component.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupAndRecorderTest {

    @Test
    fun `popup policy matrix enforces all 6 modes`() {
        val matcher = FilterMatcher(CompiledFilterIndex.empty())
        val target = "https://popup.example.com/offer?token=" + "a".repeat(200)

        assertEquals(
            PopupDecision.ALLOW,
            PopupPolicyEngine.evaluate(PopupBlockMode.DEFAULT, PopupTriggerKind.POPUP_WINDOW, target, "https://site.com", matcher).decision,
        )
        assertEquals(
            PopupDecision.ASK,
            PopupPolicyEngine.evaluate(PopupBlockMode.ALWAYS_ASK_POPUPS, PopupTriggerKind.POPUP_WINDOW, target, "https://site.com", matcher).decision,
        )
        assertEquals(
            PopupDecision.ALLOW,
            PopupPolicyEngine.evaluate(PopupBlockMode.ALWAYS_ASK_POPUPS, PopupTriggerKind.OVERLAY_LINK, target, "https://site.com", matcher).decision,
        )
        assertEquals(
            PopupDecision.ASK,
            PopupPolicyEngine.evaluate(PopupBlockMode.ALWAYS_ASK_ALL, PopupTriggerKind.OVERLAY_LINK, target, "https://site.com", matcher).decision,
        )
        assertEquals(
            PopupDecision.BLOCK,
            PopupPolicyEngine.evaluate(PopupBlockMode.BLOCK_POPUPS, PopupTriggerKind.POPUP_WINDOW, target, "https://site.com", matcher).decision,
        )
        assertEquals(
            PopupDecision.ASK,
            PopupPolicyEngine.evaluate(PopupBlockMode.BLOCK_POPUPS_ASK_OVERLAYS, PopupTriggerKind.JS_LINK, target, "https://site.com", matcher).decision,
        )
        val blockedEval = PopupPolicyEngine.evaluate(PopupBlockMode.BLOCK_ALL, PopupTriggerKind.POPUP_WINDOW, target, "https://site.com", matcher)
        assertEquals(PopupDecision.BLOCK, blockedEval.decision)
        assertTrue(blockedEval.previewUrl.length <= PopupPolicyEngine.DEFAULT_PREVIEW_MAX_CHARS)

        // Site add-on pause overrides blocking
        assertEquals(
            PopupDecision.ALLOW,
            PopupPolicyEngine.evaluate(PopupBlockMode.BLOCK_ALL, PopupTriggerKind.POPUP_WINDOW, target, "https://site.com", matcher, siteAddonsPaused = true).decision,
        )
    }

    @Test
    fun `cosmetic rule generator and cloudflare skip`() {
        assertEquals("example.com##.ad-box", CosmeticFilterProvider.buildCosmeticRuleString("https://www.example.com/news", ".ad-box"))
        val idx = FilterCompiler.compile(
            listOf(
                FilterInputSource(
                    "EasyList",
                    FilterListType.ADBLOCK,
                    sequenceOf("example.com##+js(window.open-defuser)"),
                ),
            ),
        )
        assertTrue(CosmeticFilterProvider.buildScriptletsForUrl("https://example.com/page", idx, skipInCloudflareFrames = true).isNotEmpty())
        assertTrue(CosmeticFilterProvider.buildScriptletsForUrl("https://challenges.cloudflare.com/cdn-cgi/challenge-platform/x", idx, skipInCloudflareFrames = true).isEmpty())
        assertFalse(AdblockDomainUtils.isCloudflareChallengeUrl("https://example.com/home"))
        assertTrue(AdblockDomainUtils.isCloudflareChallengeUrl("https://example.com/?__cf_chl_tk=abc"))
    }

    @Test
    fun `page resource recorder ignores entries when disabled and filters accurately`() {
        val recorder = PageResourceRecorder()
        recorder.record("https://ads.net/a.js", "https://site.com", FilterResourceType.SCRIPT, MatchResult(MatchAction.BLOCK, sourceName = "EasyList"))
        assertTrue(recorder.resources.value.isEmpty())

        recorder.enabled = true
        recorder.record("https://ads.net/a.js", "https://site.com", FilterResourceType.SCRIPT, MatchResult(MatchAction.BLOCK, sourceName = "EasyList", rawRule = "||ads.net^"))
        recorder.record("https://site.com/app.css", "https://site.com", FilterResourceType.STYLESHEET, MatchResult.NONE)
        recorder.record("https://cdn.site.com/ima.js", "https://site.com", FilterResourceType.SCRIPT, MatchResult(MatchAction.REDIRECT, redirectResource = "noop.js"))

        assertEquals(3, recorder.resources.value.size)
        assertEquals(1, PageResourceRecorder.filter(recorder.resources.value, ResourceStatusFilter.BLOCKED, null).size)
        assertEquals(1, PageResourceRecorder.filter(recorder.resources.value, ResourceStatusFilter.REDIRECTED, null).size)
        assertEquals(1, PageResourceRecorder.filter(recorder.resources.value, ResourceStatusFilter.THIRD_PARTY, null).size)
        assertEquals(2, PageResourceRecorder.filter(recorder.resources.value, ResourceStatusFilter.FIRST_PARTY, null).size)
        assertEquals(2, PageResourceRecorder.filter(recorder.resources.value, ResourceStatusFilter.ALL, FilterResourceType.SCRIPT).size)

        recorder.clear()
        assertTrue(recorder.resources.value.isEmpty())
    }

    @Test
    fun `site addon pause manager toggles domain matching`() {
        SiteAddonPauseManager.clearAll()
        assertFalse(SiteAddonPauseManager.isPaused("https://news.example.org/article"))
        assertTrue(SiteAddonPauseManager.toggle("https://www.example.org"))
        assertTrue(SiteAddonPauseManager.isPaused("https://sub.example.org/page"))
        assertFalse(SiteAddonPauseManager.toggle("example.org"))
        assertFalse(SiteAddonPauseManager.isPaused("https://example.org"))
    }
}
