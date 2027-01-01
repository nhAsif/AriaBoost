package com.ariaboost.app.component.browser

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class SearchEngineId(
    val id: String,
    val displayName: String,
    val queryUrlTemplate: String,
    val iconAssetName: String?,
) {
    GOOGLE(
        id = "google",
        displayName = "Google",
        queryUrlTemplate = "https://www.google.com/search?q=%s",
        iconAssetName = "search_engines/google.png",
    ),
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        queryUrlTemplate = "https://duckduckgo.com/?q=%s",
        iconAssetName = "search_engines/duckduckgo.png",
    ),
    BING(
        id = "bing",
        displayName = "Bing",
        queryUrlTemplate = "https://www.bing.com/search?q=%s",
        iconAssetName = "search_engines/bing.png",
    ),
    BRAVE(
        id = "brave",
        displayName = "Brave",
        queryUrlTemplate = "https://search.brave.com/search?q=%s",
        iconAssetName = "search_engines/brave.png",
    ),
    STARTPAGE(
        id = "startpage",
        displayName = "Startpage",
        queryUrlTemplate = "https://www.startpage.com/sp/search?query=%s",
        iconAssetName = "search_engines/startpage.png",
    ),
    YAHOO(
        id = "yahoo",
        displayName = "Yahoo",
        queryUrlTemplate = "https://search.yahoo.com/search?p=%s",
        iconAssetName = "search_engines/yahoo.png",
    ),
    YAHOO_JAPAN(
        id = "yahoo_jp",
        displayName = "Yahoo Japan",
        queryUrlTemplate = "https://search.yahoo.co.jp/search?p=%s",
        iconAssetName = "search_engines/yahoo_jp.png",
    ),
    YANDEX(
        id = "yandex",
        displayName = "Yandex",
        queryUrlTemplate = "https://yandex.com/search/?text=%s",
        iconAssetName = "search_engines/yandex.png",
    ),
    YANDEX_RU(
        id = "yandex_ru",
        displayName = "Yandex RU",
        queryUrlTemplate = "https://yandex.ru/search/?text=%s",
        iconAssetName = "search_engines/yandex_ru.png",
    ),
    BAIDU(
        id = "baidu",
        displayName = "Baidu",
        queryUrlTemplate = "https://www.baidu.com/s?wd=%s",
        iconAssetName = "search_engines/baidu.png",
    ),
    AOL(
        id = "aol",
        displayName = "AOL",
        queryUrlTemplate = "https://search.aol.com/aol/search?q=%s",
        iconAssetName = "search_engines/aol.png",
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom",
        queryUrlTemplate = "",
        iconAssetName = null,
    ),
    ;

    companion object {
        fun fromId(id: String?): SearchEngineId {
            if (id.isNullOrBlank()) return GOOGLE
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE
        }
    }
}

enum class SearchSuggestionProvider(
    val id: String,
    val displayName: String,
) {
    GOOGLE("google", "Google"),
    DUCKDUCKGO("duckduckgo", "DuckDuckGo"),
    BAIDU("baidu", "Baidu"),
    BRAVE("brave", "Brave"),
    YAHOO("yahoo", "Yahoo"),
    AOL("aol", "AOL"),
    NONE("none", "None"),
    ;

    companion object {
        fun fromId(id: String?): SearchSuggestionProvider {
            if (id.isNullOrBlank()) return GOOGLE
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE
        }
    }
}

object SearchEngineCatalog {
    val allEngines: List<SearchEngineId> = SearchEngineId.entries

    fun buildSearchUrl(
        engine: SearchEngineId,
        query: String,
        customTemplate: String = "",
    ): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        val template = if (engine == SearchEngineId.CUSTOM) {
            customTemplate.trim().ifBlank { SearchEngineId.GOOGLE.queryUrlTemplate }
        } else {
            engine.queryUrlTemplate
        }
        return if (template.contains("%s")) {
            template.replace("%s", encoded)
        } else {
            template + encoded
        }
    }

    fun buildSearchUrl(
        engineId: String,
        query: String,
        customTemplate: String = "",
    ): String = buildSearchUrl(SearchEngineId.fromId(engineId), query, customTemplate)

    fun buildSuggestionUrl(
        provider: SearchSuggestionProvider,
        query: String,
        languageCode: String = "en",
    ): String? {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || provider == SearchSuggestionProvider.NONE) return null
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        val lang = languageCode.trim().ifBlank { "en" }
        // Endpoints reused from dmsource/smali/acr/browser/lightning/search/*SuggestionsTask.smali
        return when (provider) {
            SearchSuggestionProvider.GOOGLE ->
                "https://suggestqueries.google.com/complete/search?ie=UTF-8&oe=UTF-8&output=toolbar&hl=$lang&q=$encoded"
            SearchSuggestionProvider.DUCKDUCKGO ->
                "https://duckduckgo.com/ac/?q=$encoded"
            SearchSuggestionProvider.BAIDU ->
                "https://www.baidu.com/sugrec?pre=1&p=3&ie=utf-8&json=1&prod=pc&from=pc_web&wd=$encoded"
            SearchSuggestionProvider.BRAVE ->
                "https://search.brave.com/api/suggest?rich=true&q=$encoded"
            SearchSuggestionProvider.YAHOO ->
                "https://sugg.search.yahoo.com/sg/?output=json&nresults=6&command=$encoded"
            SearchSuggestionProvider.AOL ->
                "https://search.aol.com/sugg/gossip/gossip-us-ura/?command=$encoded"
            SearchSuggestionProvider.NONE -> null
        }
    }
}
