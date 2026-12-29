package se.brall.streamingconverter

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit

/** The services the user listens with. Links from all other services are taken over. */
class Preferences(private val context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var selected: Set<Service>
        get() {
            val names = prefs.getStringSet(KEY, emptySet()).orEmpty()
            return Service.entries.filter { it.name in names }.toSet()
        }
        set(value) {
            prefs.edit { putStringSet(KEY, value.map { it.name }.toSet()) }
            updateLinkAliases(value)
        }

    /**
     * Switches link handling to match the choice. Also run at start, because an
     * app update can add links that an earlier choice did not cover.
     */
    fun updateLinkAliases(selected: Set<Service> = this.selected) {
        for (service in Service.entries) {
            setEnabled(service.alias, selected.isNotEmpty() && service !in selected)
        }
        // song.link pages are converted whichever services are chosen.
        setEnabled("SongLinkLinks", selected.isNotEmpty())
    }

    private fun setEnabled(alias: String, enabled: Boolean) {
        val component = ComponentName(context.packageName, "${context.packageName}.$alias")
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }

    private companion object {
        const val KEY = "selected_services"
    }
}
