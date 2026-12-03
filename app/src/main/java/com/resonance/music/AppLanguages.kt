package com.resonance.music

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

internal object AppLanguages {
    private val languages = linkedMapOf(
        "en" to "English", "pt-BR" to "Português (Brasil)", "es" to "Español",
        "fr" to "Français", "de" to "Deutsch", "it" to "Italiano", "pt-PT" to "Português (Portugal)"
    )

    fun selected(context: Context): String = if (Build.VERSION.SDK_INT >= 33)
        context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
    else context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getString("language", "").orEmpty()

    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return context
        val language = selected(context)
        if (language.isEmpty()) return context
        return context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocales(LocaleList.forLanguageTags(language))
        })
    }

    fun select(activity: Activity, tag: String) {
        require(tag.isEmpty() || tag in languages)
        if (tag == selected(activity)) return
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences("appearance", Context.MODE_PRIVATE).edit().putString("language", tag).apply()
            activity.recreate()
        }
    }

    @Composable
    fun Settings(activity: Activity, back: () -> Unit, signedIn: Boolean? = null, signIn: () -> Unit = {}, signOut: () -> Unit = {}) {
        val active = selected(activity)
        val edge = LocalSurfaceContinuity.current
        val options = listOf("" to stringResource(R.string.system_language)) + languages.toList()
        Column {
            ContentTopBar(stringResource(R.string.settings), Neutral, back)
            androidx.compose.foundation.lazy.LazyColumn(Modifier.selectableGroup(), contentPadding = edge.padding(top = 0.dp)) {
                item { ListItem(headlineContent = { Text(stringResource(R.string.language)) }) }
                options.forEach { (tag, name) ->
                    item(key = tag) {
                        ListItem(
                            headlineContent = { Text(name) },
                            trailingContent = { RadioButton(selected = tag == active, onClick = null) },
                            modifier = Modifier.fillMaxWidth().selectable(tag == active, role = Role.RadioButton) { select(activity, tag) }
                        )
                    }
                }
                // Debug-only YouTube Music account (DEC-RAES-017); null hides it.
                if (signedIn != null) {
                    item { ListItem(headlineContent = { Text(stringResource(R.string.ytm_account)) }) }
                    item(key = "ytm-session") {
                        ListItem(
                            headlineContent = { Text(stringResource(if (signedIn) R.string.ytm_sign_out else R.string.ytm_sign_in)) },
                            supportingContent = { Text(stringResource(if (signedIn) R.string.ytm_signed_in else R.string.ytm_signed_out)) },
                            modifier = Modifier.fillMaxWidth().clickable(onClick = if (signedIn) signOut else signIn)
                        )
                    }
                }
            }
        }
    }
}
