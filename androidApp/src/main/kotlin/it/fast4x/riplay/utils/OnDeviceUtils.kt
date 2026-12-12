package it.fast4x.riplay.utils

import android.util.Log
import it.fast4x.riplay.commonutils.durationToMillis
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.OnDeviceFolderSortBy
import it.fast4x.riplay.enums.SortOrder
import it.fast4x.riplay.extensions.ondevice.Folder
import it.fast4x.riplay.data.models.Blacklist
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity
import it.fast4x.riplay.enums.BlacklistType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import timber.log.Timber

class OnDeviceOrganize {
    companion object {
        fun sortSongs(sortOrder: SortOrder, sortBy: OnDeviceFolderSortBy, songs: List<SongEntity>): List<SongEntity> {
            return when (sortBy) {
                OnDeviceFolderSortBy.Title -> {
                    if (sortOrder == SortOrder.Ascending)
                        songs.sortedBy { it.song.title }
                    else
                        songs.sortedByDescending { it.song.title }
                }
                OnDeviceFolderSortBy.Artist -> {
                    if (sortOrder == SortOrder.Ascending)
                        songs.sortedBy { it.song.artistsText }
                    else
                        songs.sortedByDescending { it.song.artistsText }
                }
                OnDeviceFolderSortBy.Duration -> {
                    if (sortOrder == SortOrder.Ascending)
                        songs.sortedBy { durationToMillis(it.song.durationText ?: "0:00") }
                    else
                        songs.sortedByDescending {
                            durationToMillis(
                                it.song.durationText ?: "0:00"
                            )
                        }
                }
            }
        }
        /**
         * Estrae il path relativo (senza volume) dalla cartella configurata in
         * impostazioni ("On device music folder" -> AppSettings.folderPath):
         *  - "" oppure "/"              -> "" (nessun filtro)
         *  - "/Music"                   -> "Music"     (memoria interna)
         *  - "/storage/<vol>/Musik/..." -> "Musik/..." (scheda SD / volume secondario)
         */
        fun relativeFolderFromConfiguredPath(folderPath: String): String {
            val f = folderPath.trim()
            return when {
                f.isEmpty() || f == "/" -> ""
                f.startsWith("/storage/") -> {
                    val parts = f.split("/")
                    if (parts.size >= 4) parts.drop(3).joinToString("/") else ""
                }
                f.startsWith("/") -> f.substring(1)
                else -> f
            }.trim('/')
        }

        /**
         * `true` se la cartella del brano corrisponde a [relativeFolder] (path
         * relativo al volume, già normalizzato). Confronta con `Song.folder`, che
         * su Android 10+ è `RELATIVE_PATH` (es. "Musik/DickBrave/") e su versioni
         * precedenti è il path assoluto della directory del file. Un
         * [relativeFolder] vuoto NON filtra (ritorna `true` per tutti i brani).
         */
        fun matchesRelativeFolder(songFolder: String?, relativeFolder: String): Boolean {
            if (relativeFolder.isEmpty()) return true
            val f = songFolder?.trim('/') ?: return false
            if (f.isEmpty()) return false
            return f == relativeFolder ||
                f.startsWith("$relativeFolder/") ||
                f.endsWith("/$relativeFolder") ||
                f.contains("/$relativeFolder/")
        }

        fun organizeSongsIntoFolders(songs: List<Song>): Folder {
            val rootFolder = Folder("/", fullPath = "/")

            for (song in songs) {
                if (song.folder == "/") {
                    rootFolder.addSong(song)
                }
                else {
                    val pathSegments = song.folder?.split('/') ?: emptyList()
                    var currentFolder = rootFolder
                    var currentFullPath = ""

                    for (segment in pathSegments) {
                        if (segment.isNotBlank()) {
                            currentFullPath += "/$segment"
                            val existingFolder = currentFolder.subFolders.find { it.name == segment }
                            currentFolder = if (existingFolder != null) {
                                existingFolder
                            } else {
                                val newFolder = Folder(name = segment, parent = currentFolder, fullPath = "$currentFullPath/")
                                currentFolder.addSubFolder(newFolder)
                                newFolder
                            }
                        }
                    }

                    currentFolder.addSong(song)
                }
            }

            return rootFolder
        }

        fun getFolderByPath(rootFolder: Folder, path: String): Folder? {
            if (path == "/") {
                return rootFolder
            }

            val pathSegments = path.trim('/').split('/')

            var currentFolder = rootFolder

            for (segment in pathSegments) {
                val folder = currentFolder.subFolders.find { it.name == segment }

                if (folder != null) {
                    currentFolder = folder
                } else {
                    return null
                }
            }

            return currentFolder
        }
        fun logFolderStructure(folder: Folder, indent: String = "") {
            Log.d("FolderStructure", "$indent Folder: ${folder.name}")

            // Log songs in the current folder
            for (song in folder.songs) {
                Log.d("FolderStructure", "$indent - Song: ${song.title} - Relative Path: ${song.folder}")
            }

            // Recursively log subfolders
            for (subFolder in folder.subFolders) {
                logFolderStructure(subFolder, "$indent    ")
            }
        }
    }
}

class OnDeviceBlacklist() {
    /**
     * Entry abilitate (Song/Video/Folder) caricate in modo SINCRONO.
     *
     * Prima il caricamento avveniva in una coroutine lanciata da `init`: la
     * scansione di MediaStore chiamava subito `checkIf()` con la lista ancora
     * vuota, quindi la blacklist non veniva mai applicata ai brani on-device.
     * Il costruttore è usato solo dentro `loadAudioFilesInternal()` (IO thread).
     */
    val entries: List<Blacklist> = try {
        runBlocking(Dispatchers.IO) {
            Database.blacklistedN(
                listOf(
                    BlacklistType.Song.name,
                    BlacklistType.Video.name,
                    BlacklistType.Folder.name
                )
            )
        }
    } catch (e: Exception) {
        Timber.e("OnDeviceBlacklist error ${e.stackTraceToString()}")
        emptyList()
    }

    /** Path abilitati (mantenuto per compatibilità con i controlli esistenti). */
    val paths: List<String>
        get() = entries.map { it.path }

    fun checkIf(path: String): Boolean =
        entries.any { isBlacklistedPath(it.type, it.path, path) }
}
