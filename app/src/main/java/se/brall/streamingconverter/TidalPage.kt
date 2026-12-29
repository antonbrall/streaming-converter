package se.brall.streamingconverter

/**
 * TIDAL's own share page for a song or album, which links to the same music on
 * some other services. Those links are not available to other apps, so the page
 * can only be shown to the user.
 */
object TidalPage {
    /** The services the page links to. It does not always have all of them. */
    val SERVICES = setOf(
        Service.SPOTIFY,
        Service.APPLE_MUSIC,
        Service.YOUTUBE_MUSIC,
        Service.AMAZON_MUSIC,
    )

    private val LINK = Regex(
        """https://(?:listen\.|www\.)?tidal\.com/(?:browse/)?(track|album)/(\d+)(?:[/?].*)?""",
    )

    /** The share page for a TIDAL link, or null if [url] is not one. */
    fun forLink(url: String): String? = LINK.matchEntire(url)?.destructured?.let { (type, id) ->
        "https://tidal.com/$type/$id/u"
    }
}
