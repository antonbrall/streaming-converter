package se.brall.streamingconverter

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.net.toUri

/**
 * Opens [url] in the user's browser. The browser is named explicitly, so a link
 * that this app handles does not come straight back to it.
 */
fun openInBrowser(context: Context, url: String) {
    val pm = context.packageManager
    // A link with no host matches browsers only.
    val probe = Intent(Intent.ACTION_VIEW, "https://".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
    val preferred = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    val browsers = pm.queryIntentActivities(probe, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }
    // resolveActivity names the system chooser when there is no default browser.
    val browser = preferred?.takeIf { it in browsers } ?: browsers.firstOrNull()

    if (browser != null) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri())
                    .setPackage(browser)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to the message below.
        }
    }
    Toast.makeText(context, R.string.no_browser, Toast.LENGTH_LONG).show()
}
