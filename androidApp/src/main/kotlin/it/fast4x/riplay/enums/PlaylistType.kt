package it.fast4x.riplay.enums

import it.fast4x.riplay.R

enum class PlaylistType {
    Playlist,
    PinnedPlaylist,
    MonthlyPlaylist,
    PodcastPlaylist,
    YTPlaylist,
    OnDevicePlaylist;

    val iconRes: Int
        get() = when (this) {
            Playlist -> R.drawable.playlist
            PinnedPlaylist -> R.drawable.pin
            MonthlyPlaylist -> R.drawable.calendar
            PodcastPlaylist -> R.drawable.podcast
            YTPlaylist -> R.drawable.internet
            OnDevicePlaylist -> R.drawable.devices
        }
}