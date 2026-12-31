package it.fast4x.riplay.ui.screens.blacklist

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavController
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Blacklist
import it.fast4x.riplay.enums.BlacklistType
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.NavigationBarPosition
import it.fast4x.riplay.ui.components.ButtonsRow
import it.fast4x.riplay.ui.components.InfoMessageCard
import it.fast4x.riplay.ui.components.SummaryMetric
import it.fast4x.riplay.ui.components.SummaryMetricsCard
import it.fast4x.riplay.ui.components.themed.BoldSectionTitle
import it.fast4x.riplay.ui.components.themed.ConfirmationDialog
import it.fast4x.riplay.ui.components.themed.HeaderActionsBar
import it.fast4x.riplay.ui.components.themed.HeaderWithIcon
import it.fast4x.riplay.ui.components.themed.Search
import it.fast4x.riplay.ui.components.tab.toolbar.asHeaderAction
import it.fast4x.riplay.ui.items.BlacklistItem
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.utils.LazyListContainer
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.numberFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Blacklist: riepilogo, filtri per tipo con conteggio, ricerca e righe
 * ridisegnate con lo stesso linguaggio visivo di Statistiche/Cronologia.
 *
 * Lo stato abilitato/disabilitato di ogni entry viene rispettato: le entry
 * disattivate restano visibili (per poterle riattivare) ma non filtrano nulla.
 */
@ExperimentalFoundationApi
@ExperimentalAnimationApi
@UnstableApi
@Composable
fun Blacklist(
    navController: NavController
) {
    val palette = colorPalette()
    val scope = rememberCoroutineScope()

    // Tutte le entry (anche disattivate): la pagina è anche il luogo in cui si
    // riattivano. I filtri applicati alle liste usano solo quelle enabled.
    val blacklistEntries by remember { Database.blacklists() }
        .collectAsStateWithLifecycle(initialValue = emptyList<Blacklist>())

    val search = Search.init()
    val listState = rememberLazyListState()

    var blacklistType by rememberSaveable { mutableStateOf(BlacklistType.Album) }
    var pendingRemoval by remember { mutableStateOf<Blacklist?>(null) }

    val countsByType = remember(blacklistEntries) {
        blacklistEntries.groupingBy { it.type }.eachCount()
    }
    val total = blacklistEntries.size
    val active = remember(blacklistEntries) { blacklistEntries.count { it.isEnabled } }
    val disabled = total - active
    val usedTypes = countsByType.keys.size

    val buttonsList = BlacklistType.entries
        // La categoria cartelle esiste solo per le cartelle on-device: se non
        // ce ne sono, il chip non viene mostrato (la funzione resta invariata).
        .filter { type ->
            type != BlacklistType.Folder || (countsByType[type.name] ?: 0) > 0
        }
        .map { type ->
            val label = blacklistTypeLabel(type)
            val count = countsByType[type.name] ?: 0
            type to if (count > 0) "$label · $count" else label
        }

    // All'apertura della pagina evita di mostrare una categoria vuota quando
    // le uniche entry appartengono ad altri tipi (es. solo brani bloccati).
    var didInitialTypeSelection by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(blacklistEntries) {
        if (blacklistEntries.isEmpty()) return@LaunchedEffect
        if (!didInitialTypeSelection) {
            didInitialTypeSelection = true
            val firstUsed = BlacklistType.entries.firstOrNull { (countsByType[it.name] ?: 0) > 0 }
            if (firstUsed != null) blacklistType = firstUsed
        } else if (blacklistType == BlacklistType.Folder &&
            (countsByType[BlacklistType.Folder.name] ?: 0) == 0
        ) {
            // Rimossa l'ultima cartella on-device: la categoria sparisce dai
            // chip, quindi spostiamo la selezione su un tipo ancora presente.
            blacklistType = BlacklistType.entries
                .firstOrNull { (countsByType[it.name] ?: 0) > 0 }
                ?: BlacklistType.Album
        }
    }

    val query = search.input.trim()
    val visibleEntries = remember(blacklistEntries, blacklistType, query) {
        blacklistEntries.asSequence()
            .filter { it.type == blacklistType.name }
            .filter { entry ->
                query.isBlank() ||
                        entry.name?.contains(query, true) == true ||
                        entry.path.contains(query, true)
            }
            // Attive in cima, poi ordine alfabetico: la lista resta leggibile
            // anche con molte entry disattivate.
            .sortedWith(
                compareByDescending<Blacklist> { it.isEnabled }
                    .thenBy { (it.name ?: it.path).lowercase() }
            )
            .toList()
    }

    val selectedTypeTitle = blacklistTypeLabel(blacklistType)

    pendingRemoval?.let { entry ->
        ConfirmationDialog(
            text = stringResource(R.string.blacklist_remove_description),
            onDismiss = { pendingRemoval = null },
            confirmText = stringResource(R.string.delete),
            onConfirm = {
                pendingRemoval = null
                scope.launch(Dispatchers.IO) { Database.delete(entry) }
            }
        )
    }

    Box(
        modifier = Modifier
            .background(palette.background0)
            .fillMaxHeight()
            .fillMaxWidth(
                if (NavigationBarPosition.Right.isCurrent())
                    Dimensions.contentWidthRightBar
                else
                    1f
            )
    ) {
        LazyListContainer(listState) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .background(palette.background0)
                    .fillMaxSize()
            ) {
                item(key = "header") {
                    HeaderWithIcon(
                        title = stringResource(R.string.blacklist),
                        iconId = R.drawable.alert_circle,
                        enabled = false,
                        showIcon = false,
                        onClick = {},
                        modifier = Modifier,
                        navController = navController
                    )
                }

                item(key = "filters") {
                    ButtonsRow(
                        buttons = buttonsList,
                        currentValue = blacklistType,
                        onValueUpdate = { blacklistType = it },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }

                item(key = "search") {
                    Column {
                        HeaderActionsBar(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            secondary = listOf(search.asHeaderAction())
                        )
                        search.SearchBar(this)
                    }
                }

                if (total > 0) {
                    item(key = "summary") {
                        SummaryMetricsCard(
                            title = stringResource(R.string.blacklist_summary_title),
                            subtitle = stringResource(R.string.blacklist_summary_subtitle),
                            headline = numberFormatter(total),
                            metrics = listOf(
                                SummaryMetric(
                                    numberFormatter(active),
                                    stringResource(R.string.blacklist_active)
                                ),
                                SummaryMetric(
                                    numberFormatter(disabled),
                                    stringResource(R.string.blacklist_disabled)
                                ),
                                SummaryMetric(
                                    numberFormatter(usedTypes),
                                    stringResource(R.string.blacklist_types)
                                ),
                            ),
                        )
                    }
                }
                when {
                    total == 0 -> item(key = "empty") {
                        InfoMessageCard(
                            iconId = R.drawable.alert_circle,
                            title = stringResource(R.string.blacklist_empty_title),
                            description = stringResource(R.string.blacklist_empty_description),
                        )
                    }

                    visibleEntries.isEmpty() -> item(key = "empty_filter") {
                        InfoMessageCard(
                            iconId = if (query.isBlank()) R.drawable.alert_circle else R.drawable.search,
                            title = if (query.isBlank())
                                stringResource(R.string.blacklist_empty_type_title)
                            else
                                stringResource(R.string.no_results_found),
                            description = if (query.isBlank())
                                stringResource(R.string.blacklist_empty_type_description)
                            else
                                null,
                        )
                    }

                    else -> {
                        item(key = "section") {
                            BoldSectionTitle(
                                title = selectedTypeTitle,
                                trailingContent = {
                                    Text(
                                        text = stringResource(
                                            R.string.blacklist_items,
                                            visibleEntries.size
                                        ),
                                        style = AtelierType.body.copy(color = colorPalette().text),
                                        color = palette.textSecondary
                                    )
                                }
                            )
                        }

                        items(items = visibleEntries, key = { "entry_${it.id}" }) { entry ->
                            BlacklistItem(
                                blacklistedItem = entry,
                                modifier = Modifier.animateItem(),
                                enabled = entry.isEnabled,
                                onEnable = {
                                    scope.launch(Dispatchers.IO) {
                                        Database.update(entry.toggleEnabled())
                                    }
                                },
                                onRemove = { pendingRemoval = entry },
                                onClick = {
                                    val destination = when (entry.type) {
                                        BlacklistType.Song.name, BlacklistType.Video.name ->
                                            "${NavRoutes.videoOrSongInfo.name}/${entry.path}"

                                        BlacklistType.Album.name ->
                                            "${NavRoutes.album.name}/${entry.path}"

                                        BlacklistType.Artist.name ->
                                            "${NavRoutes.artist.name}/${entry.path}"

                                        BlacklistType.Playlist.name -> {
                                            // Le playlist online sono salvate con il
                                            // browseId, quelle locali con l'id numerico.
                                            val isLocal = entry.path.isNotEmpty() &&
                                                    entry.path.all { it.isDigit() }
                                            if (isLocal)
                                                "${NavRoutes.localPlaylist.name}/${entry.path}"
                                            else
                                                "${NavRoutes.playlist.name}/VL${entry.path.removePrefix("VL")}"
                                        }

                                        BlacklistType.Folder.name ->
                                            "${NavRoutes.onDevicePlaylist.name}/${entry.path.replace("/", "$")}"

                                        else -> null
                                    }
                                    destination?.let { navController.navigate(it) }
                                }
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(Dimensions.bottomSpacer))
                }
            }
        }
    }
}

/**
 * Etichetta della categoria nella pagina Blacklist.
 * Il tipo Folder è usato esclusivamente per le cartelle on-device (le playlist
 * locali usano il tipo Playlist), quindi qui viene chiamato per esteso.
 */
@Composable
private fun blacklistTypeLabel(type: BlacklistType): String =
    when (type) {
        BlacklistType.Folder -> stringResource(R.string.blacklist_folders_on_device)
        else -> stringResource(type.title)
    }

