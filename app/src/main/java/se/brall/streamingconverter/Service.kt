package se.brall.streamingconverter

import java.net.URI
import java.net.URLEncoder

/**
 * A streaming service whose links the app can take over.
 * [alias] and [hosts] must match the activity-alias entries in AndroidManifest.xml.
 */
enum class Service(
    val label: String,
    val alias: String,
    val hosts: List<String>,
    /** The service's Android app. */
    val packageName: String,
    /** The service's name in song.link page data. */
    val songLinkName: String,
    /** The service's web search. The query goes where %s is. */
    private val searchUrl: String,
) {
    SPOTIFY("Spotify", "SpotifyLinks", listOf("open.spotify.com", "spotify.link"), "com.spotify.music", "spotify", "https://open.spotify.com/search/%s"),
    APPLE_MUSIC("Apple Music", "AppleMusicLinks", listOf("music.apple.com"), "com.apple.android.music", "appleMusic", "https://music.apple.com/search?term=%s"),
    YOUTUBE_MUSIC("YouTube Music", "YouTubeMusicLinks", listOf("music.youtube.com"), "com.google.android.apps.youtube.music", "youtubeMusic", "https://music.youtube.com/search?q=%s"),
    TIDAL("TIDAL", "TidalLinks", listOf("tidal.com", "listen.tidal.com"), "com.aspiro.tidal", "tidal", "https://listen.tidal.com/search?q=%s"),
    DEEZER("Deezer", "DeezerLinks", listOf("deezer.com", "www.deezer.com", "link.deezer.com"), "deezer.android.app", "deezer", "https://www.deezer.com/search/%s"),
    AMAZON_MUSIC("Amazon Music", "AmazonMusicLinks", listOf("music.amazon.com"), "com.amazon.mp3", "amazonMusic", "https://music.amazon.com/search/%s"),
    SOUNDCLOUD("SoundCloud", "SoundCloudLinks", listOf("soundcloud.com", "on.soundcloud.com"), "com.soundcloud.android", "soundcloud", "https://soundcloud.com/search?q=%s");

    fun searchUrl(query: String): String =
        searchUrl.replace("%s", URLEncoder.encode(query, "UTF-8").replace("+", "%20"))

    companion object {
        private val SHORT_HOSTS = setOf("spotify.link", "link.deezer.com", "on.soundcloud.com")

        fun fromHost(host: String?): Service? =
            entries.firstOrNull { host?.lowercase() in it.hosts }

        /** True if the link points to a song or album, so it is worth converting. */
        fun isMusicLink(url: String): Boolean {
            val uri = runCatching { URI(url) }.getOrNull() ?: return false
            val host = uri.host?.lowercase()
            if (host in SongLink.HOSTS) return uri.path.orEmpty().trim('/').isNotEmpty()
            val service = fromHost(host) ?: return false
            if (host in SHORT_HOSTS) return true
            val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            return when (service) {
                SPOTIFY, TIDAL, DEEZER -> "track" in segments || "album" in segments
                APPLE_MUSIC -> "album" in segments || "song" in segments
                YOUTUBE_MUSIC -> segments.firstOrNull() == "watch" ||
                    uri.query.orEmpty().contains("list=OLAK")
                AMAZON_MUSIC -> "albums" in segments || "tracks" in segments
                SOUNDCLOUD -> segments.size == 2
            }
        }
    }
}
