package se.brall.streamingconverter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongLinkTest {
    private fun page(sections: String) =
        """<html><script id="__NEXT_DATA__" type="application/json">""" +
            """{"props":{"pageProps":{"pageData":{"sections":$sections}}}}</script></html>"""

    @Test
    fun readsLinksAndSkipsServicesWithoutOne() {
        val html = page(
            """[{"sectionId":"art"},{"links":[
                {"platform":"deezer","url":"https://www.deezer.com/track/1"},
                {"platform":"spotify","show":true},
                {"platform":"pandora","url":"https://www.pandora.com/x"}
            ]}]""",
        )
        assertEquals(mapOf(Service.DEEZER to "https://www.deezer.com/track/1"), SongLink.parse(html).links)
    }

    @Test(expected = IllegalArgumentException::class)
    fun failsWithoutPageData() {
        SongLink.parse("<html></html>")
    }

    @Test(expected = IllegalStateException::class)
    fun failsWhenThereAreNoLinkSections() {
        SongLink.parse(page("""[{"sectionId":"art"}]"""))
    }

    @Test
    fun encodesTheWholeLink() {
        assertEquals(
            "https://song.link/https%3A%2F%2Fmusic.youtube.com%2Fwatch%3Fsi%3Da%26v%3Db",
            SongLink.pageUrl("https://music.youtube.com/watch?si=a&v=b"),
        )
    }

    @Test
    fun readsTheShareAddressAndSearchWords() {
        val html = """<script id="__NEXT_DATA__">{"props":{"pageProps":{"pageData":{
            "pageUrl":"https://song.link/s/1",
            "sections":[{"title":"Song","artistName":"Band"},{"links":[]}]}}}}</script>"""
        val page = SongLink.parse(html)
        assertEquals("https://song.link/s/1", page.url)
        assertEquals("Song Band", page.query)
    }

    @Test
    fun cleansVideoTitlesForSearching() {
        assertEquals(
            "Band - Song",
            SongLink.searchQuery("Band - Song (Official Video) [4K Remaster]", "Band"),
        )
        assertEquals("Song (Live) Band", SongLink.searchQuery("Song (Live)", "Band"))
    }

    @Test
    fun everyServiceHasASearch() {
        for (service in Service.entries) {
            val url = service.searchUrl("a & b")
            assertTrue(url, url.startsWith("https://") && url.endsWith("a%20%26%20b"))
        }
    }

    @Test
    fun findsTheLinkInSharedText() {
        assertEquals(
            "https://open.spotify.com/track/1?si=2",
            sharedLink("Listen to this: https://open.spotify.com/track/1?si=2."),
        )
        assertNull(sharedLink("no link here"))
    }

    @Test
    fun opensItsOwnPagesAsTheyAre() {
        assertTrue(Service.isMusicLink("https://album.link/s/1"))
        assertEquals("https://song.link/s/1", SongLink.pageUrl("https://song.link/s/1"))
    }

    @Test
    fun findsTheTidalSharePage() {
        assertEquals("https://tidal.com/track/5/u", TidalPage.forLink("https://listen.tidal.com/track/5"))
        assertEquals("https://tidal.com/track/5/u", TidalPage.forLink("https://tidal.com/track/5/u"))
        assertEquals("https://tidal.com/album/7/u", TidalPage.forLink("https://tidal.com/browse/album/7?x=1"))
        assertNull(TidalPage.forLink("https://open.spotify.com/track/5"))
    }
}
