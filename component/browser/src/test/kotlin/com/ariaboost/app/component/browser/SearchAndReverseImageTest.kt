package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndReverseImageTest {

    @Test
    fun searchEngineCatalog_buildsAll12EngineUrls() {
        assertEquals(12, SearchEngineCatalog.allEngines.size)
        assertEquals(
            "https://www.google.com/search?q=kotlin+coroutines",
            SearchEngineCatalog.buildSearchUrl(SearchEngineId.GOOGLE, "kotlin coroutines"),
        )
        assertEquals(
            "https://duckduckgo.com/?q=test",
            SearchEngineCatalog.buildSearchUrl(SearchEngineId.DUCKDUCKGO, "test"),
        )
        assertEquals(
            "https://www.baidu.com/s?wd=hello",
            SearchEngineCatalog.buildSearchUrl(SearchEngineId.BAIDU, "hello"),
        )
        assertEquals(
            "https://my.search.example/find?term=abc",
            SearchEngineCatalog.buildSearchUrl(
                SearchEngineId.CUSTOM,
                "abc",
                customTemplate = "https://my.search.example/find?term=%s",
            ),
        )
        assertEquals(
            "https://my.search.example/find?term=abc",
            SearchEngineCatalog.buildSearchUrl(
                SearchEngineId.CUSTOM,
                "abc",
                customTemplate = "https://my.search.example/find?term=",
            ),
        )
    }

    @Test
    fun suggestionUrl_returnsNullForNoneOrBlank() {
        assertNull(SearchEngineCatalog.buildSuggestionUrl(SearchSuggestionProvider.NONE, "abc"))
        assertNull(SearchEngineCatalog.buildSuggestionUrl(SearchSuggestionProvider.GOOGLE, "   "))
        assertTrue(
            SearchEngineCatalog.buildSuggestionUrl(SearchSuggestionProvider.GOOGLE, "kotlin", "en")!!
                .contains("suggestqueries.google.com"),
        )
    }

    @Test
    fun suggestionParser_parsesGoogleDuckBaiduBraveYahooAol() {
        val googleXml = """<toplevel><CompleteSuggestion><suggestion data="kotlin flow"/></CompleteSuggestion><CompleteSuggestion><suggestion data="kotlin &amp; compose"/></CompleteSuggestion></toplevel>"""
        assertEquals(
            listOf("kotlin flow", "kotlin & compose"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.GOOGLE, googleXml),
        )

        val duckJson = """[{"phrase":"duckdb"},{"phrase":"duckduckgo"}]"""
        assertEquals(
            listOf("duckdb", "duckduckgo"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.DUCKDUCKGO, duckJson),
        )

        val baiduJson = """{"g":[{"q":"baidu one"},{"q":"baidu two"}]}"""
        assertEquals(
            listOf("baidu one", "baidu two"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.BAIDU, baiduJson),
        )

        val braveJson = """["kot",["kotlin","kotest"]]"""
        assertEquals(
            listOf("kotlin", "kotest"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.BRAVE, braveJson),
        )

        val yahooJson = """{"gossip":{"results":[{"key":"yahoo news"}]}}"""
        assertEquals(
            listOf("yahoo news"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.YAHOO, yahooJson),
        )

        val aolJson = """{"s":[{"k":"aol mail"}]}"""
        assertEquals(
            listOf("aol mail"),
            SearchSuggestionParser.parse(SearchSuggestionProvider.AOL, aolJson),
        )
    }

    @Test
    fun mergeWithBookmarks_respectsExcludeAndBookmarkletToggles() {
        val bookmarks = listOf(
            BookmarkEntity(id = 1, title = "Kotlin Docs", url = "https://kotlinlang.org", isFolder = false),
            BookmarkEntity(id = 2, title = "Dark Mode Toggle", url = "javascript:void(0)", isFolder = false),
            BookmarkEntity(id = 3, title = "Kotlin Folder", isFolder = true),
        )
        val included = SearchSuggestionParser.mergeWithBookmarks(
            query = "kotlin",
            remoteSuggestions = listOf("kotlin tutorial"),
            bookmarks = bookmarks,
            excludeBookmarks = false,
            allowBookmarklets = true,
        )
        assertEquals(2, included.size)
        assertTrue(included[0].isBookmark)

        val excluded = SearchSuggestionParser.mergeWithBookmarks(
            query = "kotlin",
            remoteSuggestions = listOf("kotlin tutorial"),
            bookmarks = bookmarks,
            excludeBookmarks = true,
            allowBookmarklets = true,
        )
        assertEquals(1, excluded.size)

        val noBookmarklets = SearchSuggestionParser.mergeWithBookmarks(
            query = "dark",
            remoteSuggestions = emptyList(),
            bookmarks = bookmarks,
            excludeBookmarks = false,
            allowBookmarklets = false,
        )
        assertTrue(noBookmarklets.isEmpty())
    }

    @Test
    fun reverseImageSearch_buildsAll6EngineUrls() {
        val img = "https://example.com/cat.png"
        assertEquals(6, ReverseImageEngine.entries.size)
        ReverseImageEngine.entries.forEach { engine ->
            val url = engine.buildSearchByImageUrl(img)
            assertTrue("${engine.name} URL missing encoded image: $url", url.contains("https%3A%2F%2Fexample.com%2Fcat.png"))
            assertTrue(engine.uploadPageUrl.startsWith("https://"))
        }
    }
}
