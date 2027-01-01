package com.ariaboost.app.feature.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleTextExtractorTest {

    @Test
    fun extract_stripsNavFooterScriptAndKeepsMainArticle() {
        val html = """
            <html>
              <head>
                <title>Breaking Kotlin News - Example Site</title>
                <style>.nav { color: red; }</style>
              </head>
              <body>
                <nav><a href="/">Home Menu Item That Is Long Enough</a></nav>
                <header><div>Site header branding and cookie banner text here.</div></header>
                <article>
                  <h1>Breaking Kotlin News</h1>
                  <p>Kotlin 2.2 introduces faster compilation and improved type inference across large multi-module Android projects.</p>
                  <p>Developers can upgrade seamlessly with existing Gradle scripts. Automated tooling handles most migrations cleanly.</p>
                  <script>alert('ignore me');</script>
                </article>
                <aside><p>Related links sidebar content that should not appear in reader mode.</p></aside>
                <footer><p>Copyright 2027 Example Site. All rights reserved.</p></footer>
              </body>
            </html>
        """.trimIndent()

        val article = ArticleTextExtractor.extract(html, "https://example.com/news")
        assertEquals("Breaking Kotlin News", article.title)
        assertEquals(2, article.paragraphs.size)
        assertTrue(article.fullText.contains("faster compilation"))
        assertFalse(article.fullText.contains("Home Menu Item"))
        assertFalse(article.fullText.contains("ignore me"))
        assertFalse(article.fullText.contains("All rights reserved"))
        assertEquals(3, article.sentences.size)
    }

    @Test
    fun extract_handlesBlankHtml() {
        val article = ArticleTextExtractor.extract("")
        assertTrue(article.isEmpty)
        assertEquals("", article.title)
    }
}
