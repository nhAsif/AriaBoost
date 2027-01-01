package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewsFeedParserTest {

    @Test
    fun parseRss_parsesGoogleAndBingItems() {
        val xml = """
            <rss version="2.0" xmlns:News="http://www.bing.com/schema/news">
              <channel>
                <item>
                  <title><![CDATA[Kotlin 2.2 Released - JetBrains Blog]]></title>
                  <link>https://example.com/kotlin-2-2</link>
                  <description><![CDATA[<p>Big compiler &amp; runtime improvements.</p>]]></description>
                  <pubDate>Fri, 01 Jan 2027 08:00:00 GMT</pubDate>
                  <source url="https://blog.jetbrains.com">JetBrains Blog</source>
                  <category>Technology</category>
                </item>
                <item>
                  <title>Android Studio Update</title>
                  <link>https://example.com/as-update</link>
                  <News:Source>Android Developers</News:Source>
                  <News:Image>https://example.com/thumb.jpg</News:Image>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = NewsFeedParser.parseRss(xml)
        assertEquals(2, items.size)
        assertEquals("Kotlin 2.2 Released", items[0].title)
        assertEquals("JetBrains Blog", items[0].source)
        assertEquals("Big compiler & runtime improvements.", items[0].summary)
        assertEquals("Technology", items[0].topic)

        assertEquals("Android Studio Update", items[1].title)
        assertEquals("Android Developers", items[1].source)
        assertEquals("https://example.com/thumb.jpg", items[1].imageUrl)
    }

    @Test
    fun filterHidden_filtersArticleSourceAndTopic() {
        val articles = listOf(
            NewsArticle(id = "a1", title = "One", url = "https://a1", source = "SrcA", topic = "Tech"),
            NewsArticle(id = "a2", title = "Two", url = "https://a2", source = "SrcB", topic = "Sports"),
            NewsArticle(id = "a3", title = "Three", url = "https://a3", source = "SrcC", topic = "Politics"),
            NewsArticle(id = "a4", title = "Four", url = "https://a4", source = "SrcD", topic = "Science"),
        )
        val hidden = listOf(
            NewsHiddenEntity(kind = NewsHiddenEntity.KIND_ARTICLE, value = "a1"),
            NewsHiddenEntity(kind = NewsHiddenEntity.KIND_SOURCE, value = "srcb"),
            NewsHiddenEntity(kind = NewsHiddenEntity.KIND_TOPIC, value = "politics"),
        )
        val filtered = NewsFeedParser.filterHidden(articles, hidden)
        assertEquals(listOf("a4"), filtered.map { it.id })
    }

    @Test
    fun cacheFreshness_respectsTtlBounds() {
        val entry = NewsCacheEntry("google|en|US", emptyList(), fetchedAtMs = 100_000L)
        assertTrue(NewsFeedParser.isCacheFresh(entry, ttlMinutes = 5, nowMs = 200_000L))
        assertFalse(NewsFeedParser.isCacheFresh(entry, ttlMinutes = 5, nowMs = 450_000L))
        assertFalse(NewsFeedParser.isCacheFresh(null, ttlMinutes = 5, nowMs = 200_000L))
    }
}
