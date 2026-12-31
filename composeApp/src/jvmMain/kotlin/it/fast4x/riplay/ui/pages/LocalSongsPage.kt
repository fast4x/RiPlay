package it.fast4x.riplay.ui.pages

import it.fast4x.riplay.ui.components.DesktopTextButton
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.ui.components.rememberSongContextActions

import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.enums.SongSortBy
import it.fast4x.riplay.enums.SortOrder

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.items.SongItem
import it.fast4x.riplay.items.filterHiddenZoundHubAiDesktop
import it.fast4x.riplay.musicvault.DesktopMusicVaultRepository
import it.fast4x.riplay.musicvault.DesktopMusicVaultService
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer
import it.fast4x.riplay.ui.components.DesktopControlBar
import it.fast4x.riplay.ui.components.DesktopSortControl
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.utils.DesktopSortSettings
import it.fast4x.riplay.utils.desktopLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import upload.LOCAL_AUDIO_EXTENSIONS
import upload.pickLocalAudioFiles
import upload.pickLocalFolder
import java.io.File


@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LocalSongsPage(
    onPlayCollection: (List<Song>, Song) -> Unit,
    onAddToQueue: (Song) -> Unit
) {

    val songs = remember { SnapshotStateList<Song>() }
    // Scheda della pagina: 0 = file locali importati, 1 = brani scaricati
    // in Music Vault (cartella gestita dal plugin desktop).
    var activeTab by remember { mutableStateOf(0) }
    val vaultSongs = remember { SnapshotStateList<Song>() }

    // Filtro "nascondi contenuti AI" (ZoundHub): attivo solo con catalogo pronto.
    // Da usare nei punti NON composable (LazyListScope) come lista filtrata.
    val visibleSongs = songs.filterHiddenZoundHubAiDesktop { it.artistsText }

    // Ordinamento condiviso con la pagina Brani (criterio + direzione persistiti).
    val sortBy = DesktopSortSettings.songSortByState.value
    val sortOrder = DesktopSortSettings.songSortOrderState.value
    val sortedVisibleSongs = sortLocalSongs(visibleSongs, sortBy, sortOrder)
    val sortedVaultSongs = sortLocalSongs(vaultSongs, sortBy, sortOrder)


    var deleteCandidate by remember { mutableStateOf<Song?>(null) }
    val deleteScope = rememberCoroutineScope()

    var scanRequest by remember { mutableStateOf<Int?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }

    // ---- SELEZIONE MULTIPLA -------------------------------------------------
    // selectMode: attivato dal pill "Seleziona" o da un long-press su una
    // riga; mostra la toolbar di selezione e le spunte per riga.
    // selected: mappa id -> Song dei brani scelti (il flusso del database la
    // ripulisce quando un brano sparisce dalla libreria).
    // multiDeleteOpen: dialog di conferma per la cancellazione dei selezionati.
    var selectMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateMapOf<String, Song>() }
    var multiDeleteOpen by remember { mutableStateOf(false) }

    fun toggleSelected(song: Song) {
        if (song.id in selected) selected.remove(song.id) else selected[song.id] = song
    }

    fun performDelete(song: Song, alsoFile: Boolean) {
        deleteCandidate = null
        deleteScope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val dbOk = runCatching { Database.delete(song) }.isSuccess
                // rimozione file: solo se richiesta E il percorso e' risolvibile
                val fileDeleted = if (alsoFile && dbOk) {
                    val path = (song.mediaId ?: song.id).removePrefix(LOCAL_KEY_PREFIX).trim()
                    val f = File(path)
                    if (path.isNotEmpty() && f.isFile) runCatching { f.delete() }.getOrDefault(false) else null
                } else null
                dbOk to fileDeleted
            }
            println("[RiPlay-Locali] eliminazione '${song.title}' (anche file=$alsoFile): db=${res.first} file=${res.second}")
        }
    }


    /** Cancella TUTTI i brani selezionati (opzionale: anche i file audio). */
    fun performBatchDelete(alsoFile: Boolean) {
        val targets = selected.values.toList()
        multiDeleteOpen = false
        selectMode = false
        selected.clear()
        deleteScope.launch {
            val (dbOk, fileOk) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                var dbOk = 0
                var fileOk = 0
                targets.forEach { song ->
                    val ok = runCatching { Database.delete(song) }.isSuccess
                    if (ok) {
                        dbOk++
                        // rimozione file: solo se richiesta E il percorso e' risolvibile
                        if (alsoFile) {
                            val path = (song.mediaId ?: song.id).removePrefix(LOCAL_KEY_PREFIX).trim()
                            val f = File(path)
                            if (path.isNotEmpty() && f.isFile &&
                                runCatching { f.delete() }.getOrDefault(false)
                            ) fileOk++
                        }
                    }
                }
                dbOk to fileOk
            }
            feedback = ds("local.delete_multi_done", "n" to dbOk)
            println("[RiPlay-Locali] eliminazione multipla: richiesti=${targets.size} db=$dbOk file=$fileOk")
        }
    }


    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val all = runCatching { Database.getLocalSongs().first() }
                .getOrDefault(emptyList())
            val orphans = all.filter { isOrphanLocalSong(it) }
            var removed = 0
            orphans.forEach { song ->
                if (runCatching { Database.delete(song) }.isSuccess) removed++
            }
            if (removed > 0) {
                feedback = ds("local.removed_missing", "n" to removed)
                println("[RiPlay-Locali] rimossi $removed brani senza file fisico esistente")
            }
        }
        Database.getLocalSongs().collect {
            songs.clear()
            songs += it
            // la selezione segue la libreria: via gli id che non esistono piu'
            selected.keys.retainAll(it.map { s -> s.id }.toSet())
        }
    }

    // Brani salvati in Music Vault: osserva le righe COMPLETED del database e
    // tiene solo quelli il cui file locale esiste ancora.
    LaunchedEffect(Unit) {
        Database.musicVaultSongs().collect { list ->
            vaultSongs.clear()
            vaultSongs += list.filter { DesktopMusicVaultRepository.isPlayable(it) }
        }
    }

    fun importSong(file: File): Song = Song(
        id = LOCAL_KEY_PREFIX + file.absolutePath,
        mediaId = file.absolutePath,
        title = file.nameWithoutExtension,
        // nome della cartella come contesto "autore" (il file non ha tag letti)
        artistsText = file.parentFile?.name?.takeIf { it.isNotBlank() } ?: ds("local.fallback_artist"),
        durationText = null,
        thumbnailUrl = null,
        // audio (no video): la COVER copre il player, come i brani YT
        isAudioOnly = 1,
        folder = file.parent
    )

    LaunchedEffect(scanRequest) {
        val request = scanRequest ?: return@LaunchedEffect
        feedback = null
        if (request == 1) {
            // CARTELLA: scansione ricorsiva
            val dirPath = pickLocalFolder() ?: return@LaunchedEffect
            scanning = true
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val dir = File(dirPath)
                val files = runCatching {
                    dir.walkTopDown()
                        .filter { it.isFile && it.extension.lowercase() in LOCAL_AUDIO_EXTENSIONS }
                        .toList()
                }.getOrDefault(emptyList())
                files.forEach { file ->
                    runCatching { Database.upsert(importSong(file)) }
                }
                files.size
            }.also { count ->
                scanning = false
                feedback = if (count == 0)
                    ds("local.none_found_in", "value" to dirPath)
                else
                    ds("local.imported_from", "n" to count, "value" to dirPath)
                println("[RiPlay-Locali] importati $count file da $dirPath")
            }
        } else {
            // FILE MULTIPLI
            val paths = pickLocalAudioFiles()
            if (paths.isEmpty()) return@LaunchedEffect
            scanning = true
            val added = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                paths.map { File(it) }
                    .filter { it.isFile }
                    .onEach { file ->
                        runCatching { Database.upsert(importSong(file)) }
                    }
                    .size
            }
            scanning = false
            feedback = ds("local.imported", "n" to added)
            println("[RiPlay-Locali] importati $added singoli file")
        }
    }

    val lazyListState = rememberLazyListState()
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
        ) {
            Text(
                text = if (activeTab == 0) ds("page.local", "n" to visibleSongs.size)
                       else ds("local.vault_title", "n" to vaultSongs.size),
                style = TextStyle(
                    fontSize = typography.titleSmall.fontSize,
                    color = RiPlayText,
                    textAlign = TextAlign.Start
                )
            )
        }

        // ControlBar: ordinamento come nella pagina Brani
        DesktopControlBar(modifier = Modifier.padding(bottom = 4.dp)) {
            DesktopSortControl(
                selected = sortBy,
                options = SongSortBy.entries.map { it to it.desktopLabel() },
                sortOrder = sortOrder,
                onSelect = {
                    DesktopSortSettings.setSongSortBy(it)
                    selectMode = false
                    selected.clear()
                },
                onToggleOrder = {
                    DesktopSortSettings.toggleSongSortOrder()
                    selectMode = false
                    selected.clear()
                }
            )
        }

        // Schede: File locali | Music Vault (brani salvati dal plugin)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(RiPlayText.copy(alpha = 0.06f))
                .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf(ds("local.tab_local"), ds("local.tab_vault")).forEachIndexed { index, label ->
                val active = activeTab == index
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) RiPlayAccent else Color.Transparent)
                        .clickable {
                            activeTab = index
                            if (index == 0) {
                                // uscendo dalla scheda Vault la selezione locale non serve
                            } else {
                                selectMode = false
                                selected.clear()
                            }
                        }
                        .padding(vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.Black else RiPlayText.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        style = TextStyle(fontWeight = if (active) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal)
                    )
                }
            }
        }

        if (activeTab == 0) {
        if (selectMode) {
            // Toolbar di selezione: conteggio, selezione/deselezione totale,
            // cancellazione dei brani selezionati, uscita dalla modalita'
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    ds("local.selected_count", "n" to selected.size),
                    color = RiPlayAccent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(end = 4.dp)
                )

                ImportPill(
                    icon = { Icon(Icons.Filled.SelectAll, contentDescription = null, tint = RiPlayAccent, modifier = Modifier.size(17.dp)) },
                    label = ds("local.select_all"),
                    enabled = songs.isNotEmpty() && selected.size < songs.size
                ) { selected.putAll(songs.associateBy { it.id }) }

                ImportPill(
                    icon = { Icon(Icons.Filled.Clear, contentDescription = null, tint = RiPlayAccent, modifier = Modifier.size(17.dp)) },
                    label = ds("local.deselect_all"),
                    enabled = selected.isNotEmpty()
                ) { selected.clear() }

                ImportPill(
                    icon = {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    label = ds("local.delete_selected"),
                    enabled = selected.isNotEmpty(),
                    accent = androidx.compose.material3.MaterialTheme.colorScheme.error
                ) { multiDeleteOpen = true }

                ImportPill(
                    icon = { Icon(Icons.Filled.Close, contentDescription = null, tint = RiPlayText.copy(alpha = 0.6f), modifier = Modifier.size(17.dp)) },
                    label = ds("local.delete_cancel"),
                    accent = RiPlayText.copy(alpha = 0.6f)
                ) {
                    selectMode = false
                    selected.clear()
                }
            }
        } else {
            // Pulsanti di importazione + "Seleziona" + feedback
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(vertical = 6.dp)
                    .fillMaxWidth()
            ) {
                ImportPill(
                    icon = { Icon(Icons.Filled.Folder, contentDescription = null, tint = RiPlayAccent, modifier = Modifier.size(17.dp)) },
                    label = ds("local.add_folder"),
                    enabled = !scanning
                ) { scanRequest = 1 }

                ImportPill(
                    icon = { Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = RiPlayAccent, modifier = Modifier.size(17.dp)) },
                    label = ds("local.add_files"),
                    enabled = !scanning
                ) { scanRequest = 2 }

                // entra in modalita' selezione (i brani si scelgono poi con i
                // click o con "Seleziona tutto")
                ImportPill(
                    icon = { Icon(Icons.Filled.Check, contentDescription = null, tint = RiPlayAccent, modifier = Modifier.size(17.dp)) },
                    label = ds("local.select"),
                    enabled = songs.isNotEmpty()
                ) { selectMode = true }

                if (scanning) {
                    CircularProgressIndicator(
                        color = RiPlayAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        ds("local.scanning"),
                        color = RiPlayText.copy(alpha = 0.6f),
                        fontSize = 12.sp
                    )
                }
            }
        }

        feedback?.let {
            Text(
                it,
                color = RiPlayAccent.copy(alpha = 0.9f),
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        if (songs.isEmpty() && !scanning) {
            Text(
                ds("local.empty_hint"),
                color = RiPlayText.copy(alpha = 0.4f),
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(top = 12.dp, end = 8.dp)
            )
        }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(
                items = sortedVisibleSongs,
                key = { _, song -> song.id }
            ) { index, song ->

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                ) {
                    // in selezione la spunta per riga al posto del cestino
                    if (selectMode) {
                        IconButton(
                            onClick = { toggleSelected(song) },
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                if (song.id in selected) Icons.Filled.CheckCircle
                                else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (song.id in selected) RiPlayAccent
                                       else RiPlayText.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    SongItem(
                        songEntity = SongEntity(song = song),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp)
                            .padding(vertical = 4.dp)
                            .combinedClickable(
                                onLongClick = {
                                    // il long-press entra in selezione (e seleziona la riga)
                                    if (!selectMode) {
                                        selectMode = true
                                        selected.clear()
                                    }
                                    selected[song.id] = song
                                },
                                onClick = {
                                    if (selectMode) toggleSelected(song)
                                    else onPlayCollection(sortedVisibleSongs, song)
                                }
                            ),
                        // in selezione il "+" coda sposta solo l'attenzione: nascosto
                        onAddToQueue = if (selectMode) null else ({ onAddToQueue(song) }),
                        contextActions = if (selectMode) emptyList() else rememberSongContextActions(
                            title = song.title,
                        songForPlaylist = song,
                            videoId = song.id,
                            onPlay = { onPlayCollection(sortedVisibleSongs, song) },
                            onAddToQueue = { onAddToQueue(song) }
                        )
                    )
                    if (!selectMode) {
                        IconButton(
                            onClick = { deleteCandidate = song },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = ds("local.delete"),
                                tint = RiPlayText.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
        } else {
            // ---- SCHEDA MUSIC VAULT ----------------------------------------
            // Tutti i brani scaricati in Music Vault: click = riproduzione
            // offline della copia locale, "+" = coda, cestino/context menu =
            // rimozione dalla Vault.
            if (vaultSongs.isEmpty()) {
                Text(
                    ds("local.vault_empty_hint"),
                    color = RiPlayText.copy(alpha = 0.4f),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 12.dp, end = 8.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f)
            ) {
                itemsIndexed(
                    items = sortedVaultSongs,
                    key = { _, song -> "vault:${song.id}" }
                ) { _, song ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        SongItem(
                            songEntity = SongEntity(song = song),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                                .padding(vertical = 4.dp)
                                .clickable { onPlayCollection(sortedVaultSongs, song) },
                            onAddToQueue = { onAddToQueue(song) },
                            contextActions = rememberSongContextActions(
                                title = song.title,
                                songForPlaylist = song,
                                videoId = song.id,
                                onPlay = { onPlayCollection(sortedVaultSongs, song) },
                                onAddToQueue = { onAddToQueue(song) }
                            )
                        )
                        IconButton(
                            onClick = { DesktopMusicVaultService.deleteSong(song) },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = ds("local.vault_delete"),
                                tint = RiPlayText.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                item(key = "vault_bottom") {
                    Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
                }
            }
        }
    }


    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = {
                Text(ds("local.delete_title"), color = RiPlayText)
            },
            text = {
                Text(
                    ds("local.delete_text", "title" to candidate.title),
                    color = RiPlayText.copy(alpha = 0.85f)
                )
            },
            confirmButton = {
                DesktopTextButton(onClick = { performDelete(candidate, false) }) {
                    Text(ds("local.delete_keep_library"), color = RiPlayText)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DesktopTextButton(onClick = { performDelete(candidate, true) }) {
                        Text(
                            ds("local.delete_also_file"),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error
                        )
                    }
                    DesktopTextButton(onClick = { deleteCandidate = null }) {
                        Text(ds("local.delete_cancel"), color = RiPlayText.copy(alpha = 0.6f))
                    }
                }
            }
        )
    }


    // Dialog di conferma per la cancellazione dei brani SELEZIONATI:
    // stesse due opzioni della cancellazione singola, applicate in blocco
    if (multiDeleteOpen) {
        AlertDialog(
            onDismissRequest = { multiDeleteOpen = false },
            title = {
                Text(ds("local.delete_multi_title"), color = RiPlayText)
            },
            text = {
                Text(
                    ds("local.delete_multi_text", "n" to selected.size),
                    color = RiPlayText.copy(alpha = 0.85f)
                )
            },
            confirmButton = {
                DesktopTextButton(onClick = { performBatchDelete(false) }) {
                    Text(ds("local.delete_keep_library"), color = RiPlayText)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DesktopTextButton(onClick = { performBatchDelete(true) }) {
                        Text(
                            ds("local.delete_also_file"),
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error
                        )
                    }
                    DesktopTextButton(onClick = { multiDeleteOpen = false }) {
                        Text(ds("local.delete_cancel"), color = RiPlayText.copy(alpha = 0.6f))
                    }
                }
            }
        )
    }
}

/**
 * Ordinamento in memoria dei brani locali/Vault con gli stessi criteri
 * della pagina Brani (i brani locali non passano dalla query SQL di Songs).
 */
private fun sortLocalSongs(
    songs: List<Song>,
    sortBy: SongSortBy,
    order: SortOrder
): List<Song> {
    if (songs.size <= 1) return songs
    val comparator: Comparator<Song> = when (sortBy) {
        SongSortBy.Title -> compareBy<Song> { it.title.lowercase() }
        SongSortBy.Artist -> compareBy<Song> { it.artistsText.orEmpty().lowercase() }
        SongSortBy.Duration -> compareBy<Song> { durationTextToMillis(it.durationText.orEmpty()) }
        SongSortBy.PlayTime -> compareBy<Song> { it.totalPlayTimeMs }
        SongSortBy.RelativePlayTime -> compareBy<Song> { it.relativePlayTime() }
        SongSortBy.DateAdded -> compareBy<Song> { localSongAddedTime(it) }
        SongSortBy.DatePlayed -> compareBy<Song> { it.totalPlayTimeMs }
        SongSortBy.DateLiked -> compareBy<Song> { it.likedAt ?: 0L }
        SongSortBy.AlbumName -> compareBy<Song> { it.albumId.orEmpty().lowercase() }
    }.thenBy { it.title.lowercase() }
    return if (order == SortOrder.Ascending) songs.sortedWith(comparator)
    else songs.sortedWith(comparator.reversed())
}

/** Data indicativa di aggiunta: ultima modifica del file locale o del file Vault. */
private fun localSongAddedTime(song: Song): Long {
    val raw = (song.mediaId ?: song.id).trim().removePrefix(LOCAL_KEY_PREFIX).trim()
    if (raw.isNotEmpty() && !raw.startsWith("http", true) &&
        !raw.startsWith("rtsp", true) && !raw.startsWith("content://")
    ) {
        runCatching { File(raw).takeIf { it.isFile }?.lastModified() }.getOrNull()?.let { return it }
    }
    return runCatching {
        DesktopMusicVaultRepository.resolveFile(song.musicVaultFileName)?.lastModified()
    }.getOrNull() ?: 0L
}

/**
 * STEP 4d: TRUE se il brano locale punta a un file che NON esiste su questo
 * computer (o che non PUO' esistere sul desktop). Stessa risoluzione del
 * percorso usata in riproduzione (localMediaPath in DesktopVideoSource):
 *  - URI "content://" e id numerici MediaStore = esistono solo sul dispositivo
 *    Android -> orfani sul desktop (caso backup ripristinato);
 *  - stream http/rtsp/file: = non sono file, non si giudicano orfani;
 *  - percorso reale = orfano se il file non esiste piu' (o non e' un file).
 * Percorsi non giudicabili (vuoti) restano: non si cancella alla cieca.
 */
private fun isOrphanLocalSong(song: Song): Boolean {
    val raw = (song.mediaId ?: song.id).trim()
    val path = raw.removePrefix(LOCAL_KEY_PREFIX).trim()
    if (path.isEmpty()) return false
    if (path.startsWith("content://")) return true
    if (path.toLongOrNull() != null) return true
    if (path.startsWith("http", true) ||
        path.startsWith("rtsp", true) ||
        path.startsWith("file:", true)
    ) return false
    return !File(path).isFile
}

/** Pill compatta dei comandi della pagina (stile pill "Coda"/"Radio").
 *  [accent] personalizza il colore (es. rosso per la cancellazione batch). */
@Composable
private fun ImportPill(
    icon: @Composable () -> Unit,
    label: String,
    enabled: Boolean = true,
    accent: Color = RiPlayAccent,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        icon()
        Spacer(Modifier.width(7.dp))
        Text(
            label,
            color = if (enabled) accent else accent.copy(alpha = 0.4f),
            fontSize = 13.sp
        )
    }
}