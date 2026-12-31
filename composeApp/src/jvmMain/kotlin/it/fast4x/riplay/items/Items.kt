package it.fast4x.riplay.items

import it.fast4x.riplay.i18n.ds

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.environment.Environment
import it.fast4x.riplay.commonutils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.commonutils.MONTHLY_PREFIX
import it.fast4x.riplay.commonutils.PINNED_PREFIX
import it.fast4x.riplay.commonutils.PIPED_PREFIX
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.musicvault.DesktopMusicVaultRepository
import it.fast4x.riplay.styling.DesktopAppearance
import it.fast4x.riplay.ui.components.ContextMenuAction
import it.fast4x.riplay.ui.components.RiPlayAccent
import it.fast4x.riplay.ui.components.RiPlayContextMenu
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.utils.DesktopLocalArtwork
import it.fast4x.riplay.utils.WEBDAV_KEY_PREFIX
import it.fast4x.riplay.utils.LoadImage
import it.fast4x.riplay.utils.LocalArtworkPlaceholder
import it.fast4x.riplay.utils.LocalFileImage
import it.fast4x.riplay.utils.getTitleMonthlyPlaylist
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.cloud
import riplay.composeapp.generated.resources.folder
import riplay.composeapp.generated.resources.ic_musicvault_completed
import riplay.composeapp.generated.resources.ic_musicvault_downloading
import riplay.composeapp.generated.resources.ic_musicvault_failed
import riplay.composeapp.generated.resources.ic_musicvault_missing
import riplay.composeapp.generated.resources.ic_musicvault_queued
import riplay.composeapp.generated.resources.pin
import riplay.composeapp.generated.resources.piped_logo
import riplay.composeapp.generated.resources.stat_month

/**
 * STEP 3n (richiesta utente n.6 "quando l'utente clicca sul pulsante + di
 * una canzone per aggiungerla in coda, non si accorge se e' stato fatto:
 * cambiare icona con una spunta quando la canzone e' gia' inserita in
 * coda"): gli ID dei brani attualmente in CODA DI RIPRODUZIONE.
 *
 * E' una CompositionLocal fornita da ThreeColumnsApp (che possiede la
 * playQueue): cosi' il pulsante dentro SongItem la legge SENZA passare
 * l'elenco attraverso tutte le pagine/schermate. L'insieme si aggiorna
 * automaticamente a ogni aggiunta/rimozione/svuotamento della coda.
 */
val LocalQueuedSongIds = staticCompositionLocalOf<Set<String>> { emptySet() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongItem(
    thumbnailContent: @Composable BoxScope.() -> Unit?,
    title: String?,
    authors: String?,
    duration: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null,
    // STEP 3i: azione "aggiungi alla coda di riproduzione" (null = niente
    // pulsante): e' il piccolo "+" a destra del titolo di ogni riga brano.
    onAddToQueue: (() -> Unit)? = null,
    // STEP 3n: id del brano rappresentato dalla riga (serve a riconoscere
    // se e' GIA' in coda e mostrare la SPUNTA al posto del "+")
    songId: String? = null,
    // Azioni del menu contestuale (tasto destro): lista vuota = nessun menu
    contextActions: List<ContextMenuAction> = emptyList(),
    // Badge di stato MusicVault (icona nella riga autore/durata)
    metadataBadge: @Composable (() -> Unit)? = null,
) {
    // il "+" coda viene renderizzato nel trailingContent se la lista non
    // ne fornisce uno proprio
    // STEP 3n: se il brano e' gia' in coda l'icona diventa una SPUNTA
    // accentata (RiPlayAccent) e il click e' inerte (il brano e' gia' li':
    // aggiungerlo di nuovo creerebbe solo un duplicato)
    val trailing: @Composable (() -> Unit)? = trailingContent ?: onAddToQueue?.let { action ->
        {
            val queued = songId != null && songId in LocalQueuedSongIds.current
            androidx.compose.material.IconButton(
                onClick = if (queued) { {} } else action,
                modifier = Modifier.size(30.dp)
            ) {
                androidx.compose.material.Icon(
                    imageVector = if (queued) Icons.Filled.Check else Icons.Filled.Add,
                    contentDescription = if (queued) ds("action.already_queued") else ds("action.add_to_queue"),
                    tint = if (queued) RiPlayAccent else RiPlayText.copy(alpha = 0.55f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    RiPlayContextMenu(actions = contextActions) {
    ItemContainer(
        alternative = false,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(thumbnailSizeDp) //.border(1.dp, Color.Red)
        ) {
            thumbnailContent()
        }

        ItemInfoContainer {
            trailing?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        text = title ?: "",
                        style = TextStyle(
                            color = RiPlayText,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleMedium.fontWeight
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(iterations = Int.MAX_VALUE)
                    )

                    it()
                }
            } ?: BasicText(
                text = title ?: "",
                style = TextStyle(
                    color = RiPlayText,
                    fontSize = typography.titleSmall.fontSize,
                    //fontWeight = typography.titleSmall.fontWeight
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .basicMarquee(iterations = Int.MAX_VALUE)
            )


            Row(verticalAlignment = Alignment.CenterVertically) {

                Spacer(modifier = Modifier.padding(horizontal = 2.dp))

                // ZoundHub: badge AI propagato dall'artista del brano
                AiArtistBadgeDesktop(artistText = authors.takeIf { it?.isNotBlank() == true })

                BasicText(
                    text = authors ?: "",
                    style = TextStyle(
                        color = RiPlayText,
                        fontSize = typography.titleSmall.fontSize,
                        //fontWeight = typography.titleSmall.fontWeight
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .weight(1f)
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )

                duration?.let {
                    BasicText(
                        text = duration,
                        style = TextStyle(
                            color = RiPlayText,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 4.dp)
                    )
                }

                metadataBadge?.invoke()
            }
        }
    }
    }
}

@Composable
fun SongItem(
    song: Environment.SongItem,
    isDownloaded: Boolean = false,
    thumbnailSizeDp: Dp = 50.dp,
    modifier: Modifier,
    // STEP 3i: azione "aggiungi alla coda" (null = pulsante nascosto)
    onAddToQueue: (() -> Unit)? = null,
    contextActions: List<ContextMenuAction> = emptyList()
) {
    SongItem(
        title = song.info?.name,
        authors = song.authors?.joinToString(", ") { it.name.toString() },
        duration = song.durationText,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        thumbnailContent = {

            song.thumbnail?.url.let {
                if (it != null) {
                    LoadImage(it)
                }
            }
            //onThumbnailContent?.invoke(this)
        },
        onAddToQueue = onAddToQueue,
        // STEP 3n: per la spunta "gia' in coda" (id = videoId, la STESSA chiave
        // con cui il brano viene aggiunto alla coda come Song.id)
        songId = song.key,
        contextActions = contextActions,
        metadataBadge = { EnvironmentSongTypeBadge(song.key) }
    )
}

@Composable
fun SongItem(
    songEntity: SongEntity,
    isDownloaded: Boolean = false,
    thumbnailSizeDp: Dp = 50.dp,
    modifier: Modifier,
    // STEP 3i: azione "aggiungi alla coda" (null = pulsante nascosto)
    onAddToQueue: (() -> Unit)? = null,
    contextActions: List<ContextMenuAction> = emptyList()
) {
    val song = songEntity.song
    SongItem(
        title = song.title,
        authors = song.artistsText,
        duration = song.durationText,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        thumbnailContent = {

            // Se il brano e' stato salvato nel Music Vault locale, preferisce
            // la copia locale della copertina (funziona anche offline).
            val localThumbnail = DesktopMusicVaultRepository.thumbnailFile(song)
            val remoteThumbnail = song.thumbnailUrl
            when {
                localThumbnail != null -> LocalFileImage(localThumbnail)
                remoteThumbnail != null -> LoadImage(remoteThumbnail)
                song.id.startsWith(LOCAL_KEY_PREFIX) -> LocalSongArtwork(song)
            }
            //onThumbnailContent?.invoke(this)
        },
        onAddToQueue = onAddToQueue,
        // STEP 3n: per la spunta "gia' in coda"
        songId = song.id,
        contextActions = contextActions,
        metadataBadge = { SongTypeBadge(song) }
    )
}

/**
 * Icona di tipo del brano (file locale / WebDAV / MusicVault), stessa
 * priorita' di Android. Non disegna nulla se il brano e' solo online.
 */
@Composable
fun SongTypeBadge(song: Song) {
    SongTypeBadgeById(song.id, DesktopMusicVaultRepository.effectiveState(song))
}

@Composable
fun SongTypeBadgeById(songId: String, vaultState: MusicVaultState) {
    when {
        songId.startsWith(LOCAL_KEY_PREFIX) ->
            SongOriginIcon(Res.drawable.folder, ds("action.song_local"))
        songId.startsWith(WEBDAV_KEY_PREFIX) ->
            SongOriginIcon(Res.drawable.cloud, ds("action.song_webdav"))
        vaultState != MusicVaultState.NONE ->
            MusicVaultStateIcon(vaultState)
    }
}

/**
 * Badge per i brani di provenienza online (Environment.SongItem): controlla
 * i prefissi local/WebDAV e osserva il database per lo stato MusicVault, cosi'
 * l'icona compare anche dentro playlist/album/artista.
 */
@Composable
fun EnvironmentSongTypeBadge(songId: String) {
    if (songId.startsWith(LOCAL_KEY_PREFIX) || songId.startsWith(WEBDAV_KEY_PREFIX)) {
        SongTypeBadgeById(songId, MusicVaultState.NONE)
        return
    }
    val dbSong by Database.song(songId).collectAsState(initial = null)
    SongTypeBadgeById(songId, DesktopMusicVaultRepository.effectiveState(dbSong))
}

/** Icona di origine del brano (file locale / WebDAV), come su Android. */
@Composable
private fun SongOriginIcon(
    resource: org.jetbrains.compose.resources.DrawableResource,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 17.dp
) {
    androidx.compose.material.Icon(
        painter = painterResource(resource),
        contentDescription = description,
        tint = RiPlayAccent,
        modifier = modifier
            .padding(horizontal = 4.dp)
            .size(size)
    )
}

/** Copertina di un brano locale: immagine affiancata o artwork incorporato. */
@Composable
private fun LocalSongArtwork(song: it.fast4x.riplay.data.models.Song) {
    val artwork by produceState<File?>(initialValue = null, song.id, song.mediaId) {
        value = withContext(Dispatchers.IO) { DesktopLocalArtwork.artworkFile(song) }
    }
    val file = artwork
    if (file != null) LocalFileImage(file) else LocalArtworkPlaceholder()
}

/**
 * Icona identificativa MusicVault nella riga del brano (stessa semantica
 * del pulsante Android: stato del salvataggio nel Vault).
 */
@Composable
fun MusicVaultStateIcon(
    state: it.fast4x.riplay.enums.MusicVaultState,
    modifier: Modifier = Modifier,
    size: Dp = 17.dp
) {
    val (res, description, tint) = when (state) {
        MusicVaultState.QUEUED ->
            Triple(Res.drawable.ic_musicvault_queued, ds("action.musicvault_queued"), RiPlayAccent)
        MusicVaultState.RUNNING,
        MusicVaultState.DOWNLOADING ->
            Triple(Res.drawable.ic_musicvault_downloading, ds("action.musicvault_downloading"), RiPlayAccent)
        MusicVaultState.COMPLETED ->
            Triple(Res.drawable.ic_musicvault_completed, ds("action.musicvault_saved"), RiPlayAccent)
        MusicVaultState.FILE_MISSING ->
            Triple(Res.drawable.ic_musicvault_missing, ds("action.musicvault_missing"), Color(0xFFFFC107))
        MusicVaultState.FAILED ->
            Triple(Res.drawable.ic_musicvault_failed, ds("action.musicvault_failed"), Color(0xFFFF5252))
        MusicVaultState.NONE -> return
    }
    androidx.compose.material.Icon(
        painter = painterResource(res),
        contentDescription = description,
        tint = tint,
        modifier = modifier
            .padding(horizontal = 4.dp)
            .size(size)
    )
}



@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlbumItem(
    thumbnailUrl: String?,
    title: String?,
    authors: String?,
    year: String?,
    yearCentered: Boolean? = true,
    thumbnailSizePx: Int?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showAuthors: Boolean? = false
) {

    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        AsyncImage(
            model = thumbnailUrl.let { cleanPrefix(it ?: "") }, //thumbnailUrl?.thumbnail(thumbnailSizePx)?.let { it1 -> cleanPrefix(it1) },) } //thumbnailUrl?.thumbnail(thumbnailSizePx)?.let { it1 -> cleanPrefix(it1) },
            contentDescription = null,
            //contentScale = ContentScale.Crop,
            modifier = Modifier
                .clip(DesktopAppearance.roundness.shape())
                .requiredSize(thumbnailSizeDp)
        )

        ItemInfoContainer {
            BasicText(
                text = cleanPrefix(title ?: ""),
                style = TextStyle(
                    color = RiPlayText,
                    fontSize = typography.titleSmall.fontSize,
                    //fontWeight = typography.titleSmall.fontWeight
                ),
                maxLines = 1, //if (alternative) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .basicMarquee(iterations = Int.MAX_VALUE)
            )

            if (!alternative || showAuthors == true) {
                authors?.let {
                    // ZoundHub: badge AI propagato dall'artista dell'album
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.align(
                            if (yearCentered == true) Alignment.CenterHorizontally else Alignment.Start
                        )
                    ) {
                        BasicText(
                            text = cleanPrefix(authors),
                            style = TextStyle(
                                color = RiPlayText,
                                fontSize = typography.titleSmall.fontSize,
                                //fontWeight = typography.titleSmall.fontWeight
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .basicMarquee(iterations = Int.MAX_VALUE)
                        )

                        AiArtistBadgeDesktop(artistText = authors.takeIf { it.isNotBlank() })
                    }
                }
            }

            BasicText(
                text = year ?: "",
                style = TextStyle(
                    color = RiPlayText,
                    fontSize = typography.titleSmall.fontSize,
                    //fontWeight = typography.titleSmall.fontWeight
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .align(
                        if (yearCentered == true) Alignment.CenterHorizontally else Alignment.Start)
            )
        }
    }
}

@Composable
fun AlbumItem(
    album: Environment.AlbumItem,
    yearCentered: Boolean? = true,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showAuthors: Boolean? = false
) {
    AlbumItem(
        thumbnailUrl = album.thumbnail?.url,
        title = album.info?.name,
        authors = album.authors?.joinToString(", ") { it.name.toString() },
        year = album.year,
        yearCentered = yearCentered,
        thumbnailSizePx = null,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative,
        showAuthors = showAuthors
    )
}

@Composable
fun AlbumItem(
    album: Album,
    yearCentered: Boolean? = true,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showAuthors: Boolean? = false
) {
    AlbumItem(
        thumbnailUrl = album.thumbnailUrl,
        title = album.title,
        authors = album.authorsText,
        year = album.year,
        yearCentered = yearCentered,
        thumbnailSizePx = null,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative,
        showAuthors = showAuthors
    )
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ArtistItem(
    thumbnailUrl: String?,
    name: String?,
    subscribersCount: String?,
    //thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showName: Boolean = true
) {
    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // STEP 4e (richiesta utente n.5): la copertina dell'artista nella
        // lista risultava TAGLIATA. Desktop passava l'URL GREZZO (miniatura
        // come arriva da YouTube Music: quadrata piccola o ritagliata con
        // proporzioni proprie) mentre Android richiede SEMPRE una miniatura
        // QUADRATA della dimensione giusta con toThumbnail(size)
        // (CommonUtils, gia' in commonMain). Ora come Android:
        //  - toThumbnail(240) chiede al CDN una miniatura quadrata 240px
        //    (nitida fino a 60-120dp e retrocompatibile con tutti gli usi);
        //  - ContentScale.Crop esplicito: il quadrato riempie esattamente
        //    la casella senza deformare e senza tagli fuori dal box.
        AsyncImage(
            model = thumbnailUrl?.toThumbnail(240),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .clip(DesktopAppearance.roundness.shape())
                .requiredSize(thumbnailSizeDp)
        )

        if (showName)
            ItemInfoContainer(
                horizontalAlignment = if (alternative) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                // ZoundHub: badge AI accanto al nome artista
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText(
                        text = name ?: "",
                        style = TextStyle(
                            color = RiPlayText,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight
                        ),
                        maxLines = 1, //if (alternative) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .basicMarquee(iterations = Int.MAX_VALUE)
                    )

                    AiArtistBadgeDesktop(artistText = name)
                }

                subscribersCount?.let {
                    BasicText(
                        text = subscribersCount,
                        style = TextStyle(
                            color = RiPlayText,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .basicMarquee(iterations = Int.MAX_VALUE)
                    )
                }
            }
    }
}

@Composable
fun ArtistItem(
    artist: Environment.ArtistItem,
    //thumbnailSizePx: Int,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
) {
    ArtistItem(
        thumbnailUrl = artist.thumbnail?.url,
        name = artist.info?.name,
        subscribersCount = artist.subscribersCountText,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistItem(
    thumbnailContent: @Composable BoxScope.(
        //modifier: Modifier
    ) -> Unit,
    songCount: Int?,
    name: String?,
    channelName: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showName: Boolean = true,
    showSongsCount: Boolean = true
) {
    ItemContainer(
        alternative = alternative,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier
    ) { //centeredModifier ->
        Box(
            modifier = Modifier
                .clip(DesktopAppearance.roundness.shape())
                //.background(color = colorPalette().background4)
                .requiredSize(thumbnailSizeDp)
        ) {
            thumbnailContent(
                /*
                modifier = Modifier
                    .fillMaxSize()

                 */
            )

            name?.let {
                if (it.startsWith(PIPED_PREFIX,0,true)) {
                    Image(
                        painter = painterResource(Res.drawable.piped_logo),
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(all = 5.dp),
                        contentDescription = ds("misc.playlist_cover")
                    )
                }
                if (it.startsWith(PINNED_PREFIX,0,true)) {
                    Image(
                        painter = painterResource(Res.drawable.pin),
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(all = 5.dp),
                        contentDescription = ds("misc.playlist_cover"),
                        contentScale = ContentScale.Fit
                    )
                }
                if (it.startsWith(MONTHLY_PREFIX,0,true)) {
                    Image(
                        painter = painterResource(Res.drawable.stat_month),
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier
                            .size(40.dp)
                            .padding(all = 5.dp),
                        contentDescription = ds("misc.playlist_cover"),
                        contentScale = ContentScale.Fit
                    )
                }
            }


            if (showSongsCount)
                songCount?.let {
                    BasicText(
                        text = "$songCount",
                        style = TextStyle(
                            color = Color.White,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(all = 4.dp)
                            .background(color = Color.Black.copy(alpha = 0.55f), shape = RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .align(Alignment.BottomEnd)
                    )
                }

        }


        ItemInfoContainer(
            horizontalAlignment = if (alternative && channelName == null) Alignment.CenterHorizontally else Alignment.Start,
            modifier = Modifier
                .fillMaxSize()
        ) {
            if (showName)
                if (name != null) {
                    BasicText(
                        //text = name.substringAfter(PINNED_PREFIX) ?: "",
                        text = if (name.startsWith(PINNED_PREFIX,0,true))
                            name.substringAfter(PINNED_PREFIX) else
                            if (name.startsWith(MONTHLY_PREFIX,0,true))
                                getTitleMonthlyPlaylist(name.substringAfter(MONTHLY_PREFIX)) else
                                if (name.startsWith(PIPED_PREFIX,0,true))
                                    name.substringAfter(PIPED_PREFIX) else name,
                        style = TextStyle(
                            color = RiPlayText,
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .basicMarquee(iterations = Int.MAX_VALUE)
                    )
                }

            channelName?.let {
                BasicText(
                    text = channelName,
                    style = TextStyle(
                        color = RiPlayText,
                        fontSize = typography.titleSmall.fontSize,
                        //fontWeight = typography.titleSmall.fontWeight
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .basicMarquee(iterations = Int.MAX_VALUE)
                )
            }
        }
    }
}

@Composable
fun PlaylistItem(
    thumbnailUrl: String?,
    songCount: Int?,
    name: String?,
    channelName: String?,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showSongsCount: Boolean = true
) {
    PlaylistItem(
        thumbnailContent = {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop
            )
        },
        songCount = songCount,
        showSongsCount = showSongsCount,
        name = name,
        channelName = channelName,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative,
    )
}

@Composable
fun PlaylistItem(
    playlist: Environment.PlaylistItem,
    thumbnailSizeDp: Dp,
    modifier: Modifier = Modifier,
    alternative: Boolean = false,
    showSongsCount: Boolean = true
) {
    PlaylistItem(
        thumbnailUrl = playlist.thumbnail?.url,
        songCount = playlist.songCount,
        showSongsCount = showSongsCount,
        name = playlist.info?.name,
        channelName = playlist.channel?.name,
        thumbnailSizeDp = thumbnailSizeDp,
        modifier = modifier,
        alternative = alternative
    )
}

@Composable
fun MoodItemColored(
    mood: Environment.Mood.Item,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val moodColor by remember { derivedStateOf { Color(mood.stripeColor) } }

    Column (
        verticalArrangement = Arrangement.SpaceAround,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(5.dp)
            .clip(DesktopAppearance.roundness.shape())
            .clickable { onClick() }

    ) {
        Row(
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(color = moodColor)
                .padding(start = 10.dp)
                .fillMaxHeight(0.9f)
        ) {
            Box(
                modifier = Modifier
                    .requiredWidth(150.dp)
                    //.background(color = colorPalette().background4)
                    .fillMaxSize()
            ) {

                BasicText(
                    text = mood.title,
                    style = TextStyle(
                        color = Color.White,
                        fontSize = typography.titleSmall.fontSize,
                        //fontWeight = typography.titleSmall.fontWeight
                    ),
                    modifier = Modifier.padding(horizontal = 10.dp).align(Alignment.CenterStart),
                    maxLines = 2,

                    )
            }
        }
    }
}
