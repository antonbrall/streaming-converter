package se.brall.streamingconverter

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import se.brall.streamingconverter.ui.theme.StreamingConverterTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val LINK = Regex("""https?://\S+""")

/** The first link in shared text, which often has words around it. */
fun sharedLink(text: String): String? = LINK.find(text)?.value?.trimEnd('.', ',', '!', ')')

/** Takes a shared music link and shares its song.link address onwards. */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent?.getStringExtra(Intent.EXTRA_TEXT)?.let(::sharedLink)
        if (link == null || !Service.isMusicLink(link)) {
            Toast.makeText(this, R.string.not_music_link, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContent {
            StreamingConverterTheme {
                AlertDialog(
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
            }
        }
        lifecycleScope.launch {
            val page = withContext(Dispatchers.IO) { runCatching { SongLink.lookUp(link) }.getOrNull() }
            // Without the short address, the long one opens the same page.
            share(page?.url ?: SongLink.pageUrl(link))
        }
    }

    private fun share(url: String) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, url)
        startActivity(
            Intent.createChooser(send, getString(R.string.share_again))
                // Leave this app out of its own share menu.
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, ShareActivity::class.java)))
        )
        finish()
    }
}
