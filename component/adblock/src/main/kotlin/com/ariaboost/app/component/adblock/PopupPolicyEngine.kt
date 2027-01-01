package com.ariaboost.app.component.adblock

/**
 * 6-mode popup handling policy resolver covering Task 10.3:
 *  0 = Default
 *  1 = Always ask popups
 *  2 = Always ask popups + overlays + JS links
 *  3 = Block popups
 *  4 = Block popups + ask overlays/JS
 *  5 = Block all
 */
enum class PopupBlockMode(val code: Int, val label: String) {
    DEFAULT(0, "Default"),
    ALWAYS_ASK_POPUPS(1, "Always ask popups"),
    ALWAYS_ASK_ALL(2, "Always ask popups, overlays & JS links"),
    BLOCK_POPUPS(3, "Block popups"),
    BLOCK_POPUPS_ASK_OVERLAYS(4, "Block popups, ask overlays & JS links"),
    BLOCK_ALL(5, "Block all");

    companion object {
        fun fromCode(code: Int): PopupBlockMode =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

enum class PopupTriggerKind {
    POPUP_WINDOW,
    OVERLAY_LINK,
    JS_LINK,
    NEW_TAB,
}

enum class PopupDecision {
    ALLOW,
    ASK,
    BLOCK,
}

data class PopupEvaluation(
    val decision: PopupDecision,
    val previewUrl: String,
    val matchedRule: String = "",
    val sourceName: String = "",
)

object PopupPolicyEngine {
    const val DEFAULT_PREVIEW_MAX_CHARS = 128

    fun evaluate(
        mode: PopupBlockMode,
        trigger: PopupTriggerKind,
        targetUrl: String,
        pageUrl: String,
        matcher: FilterMatcher,
        applyPopupFiltersToNewTabs: Boolean = true,
        siteAddonsPaused: Boolean = false,
        previewMaxChars: Int = DEFAULT_PREVIEW_MAX_CHARS,
    ): PopupEvaluation {
        val preview = formatPreviewUrl(targetUrl, previewMaxChars)
        if (siteAddonsPaused) {
            return PopupEvaluation(PopupDecision.ALLOW, preview)
        }

        // Check adblock popup rule first
        val shouldCheckFilter = trigger == PopupTriggerKind.POPUP_WINDOW ||
            (trigger == PopupTriggerKind.NEW_TAB && applyPopupFiltersToNewTabs)
        if (shouldCheckFilter && targetUrl.isNotBlank()) {
            val match = matcher.match(
                url = targetUrl,
                pageUrl = pageUrl,
                resourceType = FilterResourceType.POPUP,
            )
            if (match.action == MatchAction.WHITELISTED || match.action == MatchAction.ALLOW) {
                return PopupEvaluation(PopupDecision.ALLOW, preview, match.rawRule, match.sourceName)
            }
            if (match.isBlocked) {
                val decision = when (mode) {
                    PopupBlockMode.ALWAYS_ASK_POPUPS,
                    PopupBlockMode.ALWAYS_ASK_ALL,
                    -> PopupDecision.ASK
                    else -> PopupDecision.BLOCK
                }
                return PopupEvaluation(decision, preview, match.rawRule, match.sourceName)
            }
        }

        val modeDecision = when (mode) {
            PopupBlockMode.DEFAULT -> PopupDecision.ALLOW
            PopupBlockMode.ALWAYS_ASK_POPUPS -> when (trigger) {
                PopupTriggerKind.POPUP_WINDOW -> PopupDecision.ASK
                PopupTriggerKind.OVERLAY_LINK, PopupTriggerKind.JS_LINK, PopupTriggerKind.NEW_TAB -> PopupDecision.ALLOW
            }
            PopupBlockMode.ALWAYS_ASK_ALL -> when (trigger) {
                PopupTriggerKind.POPUP_WINDOW,
                PopupTriggerKind.OVERLAY_LINK,
                PopupTriggerKind.JS_LINK,
                -> PopupDecision.ASK
                PopupTriggerKind.NEW_TAB -> PopupDecision.ALLOW
            }
            PopupBlockMode.BLOCK_POPUPS -> when (trigger) {
                PopupTriggerKind.POPUP_WINDOW -> PopupDecision.BLOCK
                PopupTriggerKind.OVERLAY_LINK, PopupTriggerKind.JS_LINK, PopupTriggerKind.NEW_TAB -> PopupDecision.ALLOW
            }
            PopupBlockMode.BLOCK_POPUPS_ASK_OVERLAYS -> when (trigger) {
                PopupTriggerKind.POPUP_WINDOW -> PopupDecision.BLOCK
                PopupTriggerKind.OVERLAY_LINK, PopupTriggerKind.JS_LINK -> PopupDecision.ASK
                PopupTriggerKind.NEW_TAB -> PopupDecision.ALLOW
            }
            PopupBlockMode.BLOCK_ALL -> when (trigger) {
                PopupTriggerKind.NEW_TAB -> if (applyPopupFiltersToNewTabs) PopupDecision.BLOCK else PopupDecision.ALLOW
                else -> PopupDecision.BLOCK
            }
        }

        return PopupEvaluation(modeDecision, preview)
    }

    fun formatPreviewUrl(url: String, maxChars: Int = DEFAULT_PREVIEW_MAX_CHARS): String {
        val safeMax = maxChars.coerceAtLeast(16)
        val clean = url.trim()
        return if (clean.length <= safeMax) clean else clean.take(safeMax - 1) + "…"
    }
}
