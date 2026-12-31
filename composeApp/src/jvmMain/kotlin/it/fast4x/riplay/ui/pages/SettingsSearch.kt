package it.fast4x.riplay.ui.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.theme.RiPlayText

/**
 * Voce dell'indice di ricerca delle impostazioni: titolo + descrizione
 * (chiavi i18n) e tab in cui si trova.
 */
data class SettingsSearchEntry(
    val tab: SettingsTab,
    val titleKey: String,
    val descKey: String? = null
)

/**
 * INDICE DELLE IMPOSTAZIONI per la ricerca in-page. Copre tutte le card
 * principali delle 5 tab; il filtro confronta la query con titolo,
 * descrizione ed etichetta della tab.
 */
object SettingsSearchIndex {
    val entries: List<SettingsSearchEntry> = listOf(
        // Generale
        SettingsSearchEntry(SettingsTab.GENERAL, "settings.miniplayer.title", "settings.miniplayer.desc"),
        SettingsSearchEntry(SettingsTab.GENERAL, "settings.closetotray.title", "settings.closetotray.desc"),
        SettingsSearchEntry(SettingsTab.GENERAL, "settings.karaoke.title", "settings.karaoke.desc"),
        SettingsSearchEntry(SettingsTab.GENERAL, "settings.cefcache.title", "settings.cefcache.desc"),

        // Rete locale (tab NETWORK): server di streaming, Music Assistant bridge, sessione di gruppo
        SettingsSearchEntry(SettingsTab.NETWORK, "settings.relay.title", "settings.relay.desc"),
        SettingsSearchEntry(SettingsTab.NETWORK, "settings.ma.title", "settings.ma.desc"),
        SettingsSearchEntry(SettingsTab.NETWORK, "settings.session.title", "settings.session.desc"),
        // Player
        SettingsSearchEntry(SettingsTab.PLAYER, "settings.player.autoradio.title", "settings.player.autoradio.desc"),
        SettingsSearchEntry(SettingsTab.PLAYER, "settings.player.shuffle.title", "settings.player.shuffle.desc"),
        SettingsSearchEntry(SettingsTab.PLAYER, "settings.player.repeat.title", "settings.player.repeat.desc"),
        SettingsSearchEntry(SettingsTab.PLAYER, "settings.player.maxqueue.title", "settings.player.maxqueue.desc"),
        SettingsSearchEntry(SettingsTab.PLAYER, "settings.player.equalizer.title", "settings.player.equalizer.desc"),
        // Aspetto
        SettingsSearchEntry(SettingsTab.ASPETTO, "settings.appearance.theme.title", "settings.appearance.theme.desc"),
        SettingsSearchEntry(SettingsTab.ASPETTO, "settings.appearance.presets.title", "settings.appearance.presets.desc"),
        SettingsSearchEntry(SettingsTab.ASPETTO, "settings.appearance.roundness.title", "settings.appearance.roundness.desc"),
        SettingsSearchEntry(SettingsTab.ASPETTO, "settings.appearance.cover_accent.title", "settings.appearance.cover_accent.desc"),
        SettingsSearchEntry(SettingsTab.ASPETTO, "settings.appearance.accent", "settings.appearance.accent_info"),
        // Dati
        SettingsSearchEntry(SettingsTab.DATA, "settings.data.export_backup", "settings.data.info"),
        SettingsSearchEntry(SettingsTab.DATA, "settings.data.import_backup", "settings.data.info"),
        SettingsSearchEntry(SettingsTab.DATA, "settings.zoundhub.title", "settings.zoundhub.desc"),
        SettingsSearchEntry(SettingsTab.DATA, "settings.zoundhub.hide_ai", "settings.zoundhub.hide_ai.desc"),
        // Account
        SettingsSearchEntry(SettingsTab.ACCOUNTS, "settings.accounts.login", "settings.accounts.info"),
        SettingsSearchEntry(SettingsTab.ACCOUNTS, "settings.webdav.enable", "settings.webdav.enable_desc"),
        SettingsSearchEntry(SettingsTab.ACCOUNTS, "settings.lastfm.enable", "settings.lastfm.enable_desc"),
        SettingsSearchEntry(SettingsTab.ACCOUNTS, "settings.listenbrainz.enable", "settings.listenbrainz.enable_desc"),
        SettingsSearchEntry(SettingsTab.ACCOUNTS, "settings.discord.enable", "settings.discord.enable_desc"),
        // Plugin
        SettingsSearchEntry(SettingsTab.PLUGINS, "settings.plugins.installed_title", "settings.plugins.info"),
        SettingsSearchEntry(SettingsTab.PLUGINS, "settings.plugins.catalog_title", "settings.plugins.safety_note"),
        SettingsSearchEntry(SettingsTab.PLUGINS, "settings.plugins.vault_title", "settings.plugins.vault_dir"),
        // Info
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.check_updates", "settings.about.check_updates_info"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.telegram", "settings.about.telegram_info"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.reddit", "settings.about.reddit_info"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.github", "settings.about.github_info"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.releases", "settings.about.releases_info"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.report_issue", "settings.about.github_redirect"),
        SettingsSearchEntry(SettingsTab.ABOUT, "settings.about.request_feature", "settings.about.github_redirect")
    )

    /** Filtra l'indice per [query] (case-insensitive su titolo/descrizione/tab). */
    fun search(query: String): List<SettingsSearchEntry> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return entries.filter { e ->
            ds(e.titleKey).contains(q, ignoreCase = true) ||
                    (e.descKey != null && ds(e.descKey).contains(q, ignoreCase = true)) ||
                    ds(e.tab.labelKey).contains(q, ignoreCase = true)
        }
    }
}

/**
 * Campo di ricerca delle impostazioni (in cima alla pagina, sotto il titolo).
 */
@Composable
fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = {
            Text(
                text = ds("settings.search.hint"),
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 13.sp
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = RiPlayText.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
        },
        textStyle = TextStyle(color = RiPlayText, fontSize = 13.sp),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RiPlayAccent,
            unfocusedBorderColor = RiPlayText.copy(alpha = 0.18f),
            cursorColor = RiPlayAccent,
            focusedContainerColor = RiPlayText.copy(alpha = 0.04f),
            unfocusedContainerColor = RiPlayText.copy(alpha = 0.04f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp)
    )
}

/**
 * Risultati della ricerca impostazioni: click su una voce = apre la sua tab.
 */
@Composable
fun SettingsSearchResults(
    query: String,
    onOpenTab: (SettingsTab) -> Unit
) {
    val results = SettingsSearchIndex.search(query)
    if (results.isEmpty()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 28.dp)
        ) {
            Text(
                text = ds("settings.search.no_results", "query" to query.trim()),
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 13.sp
            )
        }
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = ds("settings.search.results", "n" to results.size),
            color = RiPlayText.copy(alpha = 0.5f),
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 2.dp)
        )
        results.forEach { entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RiPlayText.copy(alpha = 0.06f))
                    .clickable { onOpenTab(entry.tab) }
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Icon(
                    imageVector = entry.tab.icon,
                    contentDescription = null,
                    tint = RiPlayAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ds(entry.titleKey),
                        color = RiPlayText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    entry.descKey?.let { key ->
                        Text(
                            text = ds(key),
                            color = RiPlayText.copy(alpha = 0.5f),
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(RiPlayText.copy(alpha = 0.08f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = ds(entry.tab.labelKey),
                        color = RiPlayText.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
