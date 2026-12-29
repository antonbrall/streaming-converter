package se.brall.streamingconverter

import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import se.brall.streamingconverter.ui.theme.StreamingConverterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferences = Preferences(this)
        preferences.updateLinkAliases()
        setContent {
            StreamingConverterTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        var selected by remember { mutableStateOf(preferences.selected) }
                        var choosing by rememberSaveable { mutableStateOf(selected.isEmpty()) }

                        if (choosing) {
                            BackHandler(enabled = selected.isNotEmpty()) { choosing = false }
                            ChooseServices(initial = selected) {
                                preferences.selected = it
                                selected = it
                                choosing = false
                            }
                        } else {
                            LinkSetup(selected = selected, onChange = { choosing = true })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChooseServices(initial: Set<Service>, onDone: (Set<Service>) -> Unit) {
    var names by rememberSaveable { mutableStateOf(initial.map { it.name }) }

    Text(stringResource(R.string.choose_title), style = MaterialTheme.typography.headlineSmall)
    Column {
        for (service in Service.entries) {
            val checked = service.name in names
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = checked, role = Role.Checkbox) {
                        names = if (it) names + service.name else names - service.name
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = checked, onCheckedChange = null)
                Text(service.label, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }
    Button(
        onClick = { onDone(Service.entries.filter { it.name in names }.toSet()) },
        enabled = names.isNotEmpty(),
    ) {
        Text(stringResource(R.string.continue_button))
    }
}

@Composable
private fun LinkSetup(selected: Set<Service>, onChange: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var allowed by remember { mutableStateOf(emptySet<String>()) }

    // The user changes this in system settings, so read it again on every return.
    LifecycleResumeEffect(Unit) {
        val manager = context.getSystemService(DomainVerificationManager::class.java)
        val state = manager.getDomainVerificationUserState(context.packageName)
        allowed = if (state == null || !state.isLinkHandlingAllowed) {
            emptySet()
        } else {
            state.hostToStateMap
                .filterValues { it != DomainVerificationUserState.DOMAIN_STATE_NONE }
                .keys
        }
        onPauseOrDispose {}
    }

    val others = Service.entries - selected
    val missing = (SongLink.HOSTS + others.flatMap { it.hosts }).filterNot { it in allowed }

    Text(
        stringResource(if (missing.isEmpty()) R.string.ready_title else R.string.allow_title),
        style = MaterialTheme.typography.headlineSmall,
    )
    Text(stringResource(R.string.your_services, selected.joinToString { it.label }))

    if (missing.isNotEmpty()) {
        Text(stringResource(R.string.allow_steps))
        Text(missing.joinToString("\n"), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.allow_other_apps, others.joinToString { it.label }))
        Button(onClick = {
            context.startActivity(
                Intent(
                    Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS,
                    "package:${context.packageName}".toUri(),
                )
            )
        }) {
            Text(stringResource(R.string.open_settings))
        }
    }
    TextButton(onClick = onChange) {
        Text(stringResource(R.string.change_services))
    }
}
