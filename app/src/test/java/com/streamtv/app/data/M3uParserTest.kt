package com.streamtv.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
    @Test
    fun parsesChannelMetadataAndSource() {
        val input = """
            #EXTM3U
            #EXTINF:-1 tvg-id="news.br" tvg-logo="https://example.com/logo.png" group-title="News",Example News
            https://example.com/live.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(input, "Brasil")

        assertEquals(1, channels.size)
        assertEquals("Example News", channels.single().name)
        assertEquals("https://example.com/live.m3u8", channels.single().url)
        assertEquals("https://example.com/logo.png", channels.single().logo)
        assertEquals("News", channels.single().group)
        assertEquals("news.br", channels.single().tvgId)
        assertEquals(setOf("Brasil"), channels.single().sourceNames)
        assertEquals(1, channels.single().sourceCount)
    }

    @Test
    fun ignoresCommentsAndIncompleteEntries() {
        val input = """
            #EXTM3U
            #EXTVLCOPT:http-user-agent=Test
            #EXTINF:-1,Valid channel
            https://example.com/valid.m3u8
            #EXTINF:-1,Missing stream
        """.trimIndent()

        val channels = M3uParser.parse(input)

        assertEquals(1, channels.size)
        assertEquals("Valid channel", channels.single().name)
    }

    @Test
    fun usesStableIdentityForSameTvgId() {
        val first = M3uParser.parse(
            "#EXTINF:-1 tvg-id=\"same.id\",Channel One\nhttps://one.example/live",
            "Source A"
        ).single()
        val second = M3uParser.parse(
            "#EXTINF:-1 tvg-id=\"same.id\",Channel Two\nhttps://two.example/live",
            "Source B"
        ).single()

        assertEquals(first.id, second.id)
        assertNotNull(first.id)
        assertTrue(first.id.isNotBlank())
    }
}
