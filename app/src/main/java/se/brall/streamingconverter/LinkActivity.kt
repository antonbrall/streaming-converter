package se.brall.streamingconverter

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import android.widget.Toast
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import se.brall.streamingconverter.ui.theme.StreamingConverterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Receives music links. With one match it opens the app and closes without asking.
 * It shows a choice for several matches, and the website and a report if it fails.
 */
class LinkActivity : ComponentActivity() {
    private sealed interface State {
        data object Loading : State
        /** [searches] are the services with no link, which can only be searched. */
        data class Choose(
            val links: Map<Service, String>,
            val searches: Map<Service, String>,
            val tidal: TidalOffer?,
        ) : State
        /** [reason] goes into the report; [message] is shown to the user. */
        data class Failed(
            val message: String,
            val reason: String,
            val searches: Map<Service, String> = emptyMap(),
            val tidal: TidalOffer? = null,
        ) : State
    }

    /** TIDAL's page, offered for the [services] that have no link. */
    private data class TidalOffer(val url: String, val services: String)

    private var state by mutableStateOf<State>(State.Loading)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent?.dataString
        if (link == null) {
            finish()
            return
        }
        if (!Service.isMusicLink(link)) {
            openInBrowser(this, link)
            finish()
            return
        }
        setContent {
            StreamingConverterTheme { Dialogs(link) }
        }
        lookUp(link)
    }

    private fun lookUp(link: String) {
        val selected = Preferences(this).selected
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { SongLink.lookUp(link) } }
            val page = result.getOrNull()
            if (page == null) {
                val error = result.exceptionOrNull()
                state = State.Failed(
                    getString(R.string.failed_lookup),
                    "${error?.javaClass?.simpleName}: ${error?.message}".take(300),
                    tidal = tidalOffer(link, selected),
                )
                return@launch
            }
            val matches = page.links.filterKeys { it in selected }
            val searches = page.query?.let { query ->
                (selected - matches.keys).associateWith { it.searchUrl(query) }
            }.orEmpty()
            val tidal = tidalOffer(page.links[Service.TIDAL] ?: link, selected - matches.keys)
            when {
                matches.isEmpty() -> {
                    val names = selected.joinToString { it.label }
                    state = State.Failed(
                        getString(R.string.failed_no_link, names),
                        "No link for $names",
                        searches,
                        tidal,
                    )
                }
                matches.size == 1 -> matches.entries.single().let { open(it.key, it.value) }
                else -> state = State.Choose(matches, searches, tidal)
            }
        }
    }

    private fun tidalOffer(tidalLink: String, missing: Set<Service>): TidalOffer? {
        val url = TidalPage.forLink(tidalLink) ?: return null
        val services = missing.filter { it in TidalPage.SERVICES }
        return if (services.isEmpty()) null else TidalOffer(url, services.joinToString { it.label })
    }

    @Composable
    private fun TidalButton(offer: TidalOffer?) {
        if (offer == null) return
        TextButton(
            onClick = {
                openInBrowser(this, offer.url)
                finish()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.find_on_tidal, offer.services))
        }
    }

    /** One button per service. */
    @Composable
    private fun ServiceButtons(links: Map<Service, String>, label: @Composable (Service) -> String) {
        for ((service, url) in links) {
            TextButton(onClick = { open(service, url) }, modifier = Modifier.fillMaxWidth()) {
                Text(label(service))
            }
        }
    }

    @Composable
    private fun Dialogs(link: String) {
        when (val current = state) {
            State.Loading -> AlertDialog(
                onDismissRequest = ::finish,
                confirmButton = {},
                text = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.finding))
                    }
                },
            )
            is State.Choose -> AlertDialog(
                onDismissRequest = ::finish,
                confirmButton = {},
                title = { Text(stringResource(R.string.choose_app)) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        ServiceButtons(current.links) { it.label }
                        TidalButton(current.tidal)
                        ServiceButtons(current.searches) { stringResource(R.string.search_in, it.label) }
                    }
                },
            )
            is State.Failed -> AlertDialog(
                onDismissRequest = ::finish,
                title = { Text(stringResource(R.string.failed_title)) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        Text(current.message)
                        TidalButton(current.tidal)
                        ServiceButtons(current.searches) { stringResource(R.string.search_in, it.label) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        openInBrowser(this, SongLink.pageUrl(link))
                        finish()
                    }) { Text(stringResource(R.string.open_website)) }
                },
                dismissButton = {
                    TextButton(onClick = { report(link, current.reason) }) {
                        Text(stringResource(R.string.report))
                    }
                },
            )
        }
    }

    /** Opens the service's app, or its website if the app is not installed. */
    private fun open(service: Service, url: String) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri())
                    .setPackage(service.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: ActivityNotFoundException) {
            openInBrowser(this, url)
        }
        finish()
    }

    /** Writes an email to the developer. The user reads it and sends it. */
    private fun report(link: String, reason: String) {
        val version = packageManager.getPackageInfo(packageName, 0).versionName
        val subject = getString(R.string.report_subject)
        val body = """
            Link: $link
            Problem: $reason
            App version: $version
            Android: ${Build.VERSION.RELEASE}
        """.trimIndent()
        // Mail apps differ in whether they read the address or the extras, so give both.
        val mail = Intent(
            Intent.ACTION_SENDTO,
            "mailto:$REPORT_ADDRESS?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}".toUri(),
        )
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(REPORT_ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
        try {
            startActivity(mail)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.no_mail_app, REPORT_ADDRESS), Toast.LENGTH_LONG).show()
        }
    }

    private companion object {
        const val REPORT_ADDRESS = "streamingconverter@brall.se"
    }
}
