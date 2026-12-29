package se.brall.streamingconverter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceTest {
    @Test
    fun songsAndAlbumsAreMusicLinks() {
        assertTrue(Service.isMusicLink("https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT?si=abc"))
        assertTrue(Service.isMusicLink("https://open.spotify.com/intl-sv/album/abc"))
        assertTrue(Service.isMusicLink("https://music.apple.com/se/album/name/123?i=456"))
        assertTrue(Service.isMusicLink("https://music.youtube.com/watch?v=abc"))
        assertTrue(Service.isMusicLink("https://spotify.link/abc"))
    }

    @Test
    fun otherPagesAreNot() {
        assertFalse(Service.isMusicLink("https://open.spotify.com/playlist/abc"))
        assertFalse(Service.isMusicLink("https://soundcloud.com/artist"))
        assertFalse(Service.isMusicLink("https://example.com/track/1"))
        assertFalse(Service.isMusicLink("not a link"))
    }

    @Test
    fun hostsBelongToOneServiceEach() {
        val hosts = Service.entries.flatMap { it.hosts }
        assertEquals(hosts.size, hosts.toSet().size)
    }
}
