package it.fast4x.riplay.ui.pages
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.ui.components.rememberSongContextActions

import it.fast4x.riplay.i18n.ds

import it.fast4x.riplay.enums.SongSortBy
import it.fast4x.riplay.enums.SortOrder
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.Text
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.items.SongItem
import it.fast4x.riplay.styling.Dimensions.layoutColumnBottomSpacer

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongsPage(
    onSongClick: (Song) -> Unit,
    // STEP 3i: pulsante "+" per aggiungere il brano alla coda di riproduzione
    onAddToQueue: (Song) -> Unit
) {
    val songs = remember { SnapshotStateList<SongEntity>() }

    LaunchedEffect(Unit) {
        // STEP 3i: ordinamento STORICO (data di riproduzione, dal piu'
        // recente): la pagina Songs e' ora la cronologia di ascolto. La
        // registrazione avviene in ThreeColumnsApp a ogni play (Event +
        // totalPlayTimeMs): i brani ascoltati compaiono in testa.
        Database.songs(SongSortBy.DatePlayed, SortOrder.Descending, showHiddenSongs = 0).collect {
            // STEP 3b: il Flow emette la lista COMPLETA ad ogni emissione:
            // senza clear ogni emissione duplicava tutti i brani
            songs.clear()
            songs += it
        }
    }

    val lazyListState = rememberLazyListState()

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Top,
        modifier = Modifier
            .fillMaxSize()
    ) {
        LazyColumn(
            state = lazyListState,
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        //.padding(horizontal = 12.dp)
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = ds("page.songs", "n" to songs.size),
                        style = TextStyle(
                            fontSize = typography.titleSmall.fontSize,
                            //fontWeight = typography.titleSmall.fontWeight,
                            color = RiPlayText,
                            textAlign = TextAlign.Start
                        )

                    )
                }
            }
            itemsIndexed(
                items = songs,
                key = { _, song -> song.song.id }
            ) { index, song ->
                SongItem(
                    songEntity = song,
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .padding(vertical = 4.dp)
                        .combinedClickable(
                            onLongClick = {

                            },
                            onClick = {
                                onSongClick(song.song)
                            }
                        ),
                    onAddToQueue = { onAddToQueue(song.song) },
                    contextActions = rememberSongContextActions(
                        title = song.song.title,
                        songForPlaylist = song.song,
                        videoId = song.song.id,
                        onPlay = { onSongClick(song.song) },
                        onAddToQueue = { onAddToQueue(song.song) }
                    )
                )
            }

            item(key = "bottom") {
                Spacer(modifier = Modifier.height(layoutColumnBottomSpacer))
            }
        }
    }
}