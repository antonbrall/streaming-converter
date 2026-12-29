package se.brall.streamingconverter

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/**
 * Reads the links from a song.link page.
 *
 * The data format is not documented and can change without notice. Odesli's API
 * would replace this file if access is granted.
 */
object SongLink {
    /** What a page says about a song or album. */
    data class Page(
        /** The page's short address, the one to share. */
        val url: String?,
        /** Title and artist, to search for. Null if the page has no title. */
        val query: String?,
        val links: Map<Service, String>,
    )

    /** Video titles carry notes such as "(Official Video)" that spoil a search. */
    private val TITLE_NOTE = Regex(
        """\s*[(\[][^)\]]*(official|video|audio|lyric|remaster|visuali[sz]er)[^)\]]*[)\]]""",
        RegexOption.IGNORE_CASE,
    )

    fun searchQuery(title: String, artist: String): String {
        val name = title.replace(TITLE_NOTE, "").trim()
        // Some titles already start with the artist.
        return if (name.contains(artist, ignoreCase = true)) name else "$name $artist".trim()
    }

    private val PAGE_DATA = Regex(
        """<script id="__NEXT_DATA__"[^>]*>(.*?)</script>""",
        RegexOption.DOT_MATCHES_ALL,
    )

    /** Hosts of the pages themselves. The app opens these links too. */
    val HOSTS = listOf("song.link", "album.link")

    /** The page for [link], which may already be one. */
    fun pageUrl(link: String): String =
        if (runCatching { URI(link).host?.lowercase() }.getOrNull() in HOSTS) {
            link
        } else {
            "https://song.link/" + URLEncoder.encode(link, "UTF-8")
        }

    /** Downloads the page for [link]. Blocks, so call it off the main thread. */
    fun lookUp(link: String): Page {
        val connection = URL(pageUrl(link)).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 8_000
            connection.readTimeout = 8_000
            connection.setRequestProperty("User-Agent", "StreamingConverter/1.0")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("song.link answered HTTP ${connection.responseCode}")
            }
            return parse(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Reads a page. A service listed without a link is left out. Throws if the
     * page does not have the expected shape.
     */
    fun parse(html: String): Page {
        val json = requireNotNull(PAGE_DATA.find(html)) { "No page data" }.groupValues[1]
        val data = JSONObject(json)
            .getJSONObject("props")
            .getJSONObject("pageProps")
            .getJSONObject("pageData")
        val sections = data.getJSONArray("sections")

        val found = mutableMapOf<Service, String>()
        var query: String? = null
        var sawLinks = false
        for (i in 0 until sections.length()) {
            val section = sections.getJSONObject(i)
            val title = section.optString("title")
            if (query == null && title.isNotBlank()) {
                query = searchQuery(title, section.optString("artistName"))
            }
            val links = section.optJSONArray("links") ?: continue
            sawLinks = true
            for (j in 0 until links.length()) {
                val link = links.getJSONObject(j)
                val service = Service.entries.firstOrNull { it.songLinkName == link.optString("platform") }
                val url = link.optString("url")
                if (service != null && url.startsWith("https://")) found[service] = url
            }
        }
        check(sawLinks) { "No links in page data" }
        val pageUrl = data.optString("pageUrl").takeIf { it.startsWith("https://") }
        return Page(pageUrl, query, found)
    }
}
