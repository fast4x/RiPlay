package it.fast4x.riplay.utils

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.awt.KeyboardFocusManager
import java.awt.event.KeyEvent

/**
 * SCORCIATOIE GLOBALI DESKTOP e stato degli overlay di sistema
 * (Command Palette e cheat-sheet).
 *
 * Il dispatcher AWT installato da [installGlobalDispatcher] intercetta SOLO
 * combinazioni che non confliggono con la digitazione nei campi di testo
 * (Ctrl+K, F1 e i tasti multimediali della tastiera): cosi' funzionano anche
 * quando il focus e' dentro il browser KCEF. Le scorciatoie "singole"
 * (Spazio, frecce, lettere) sono gestite a livello Compose (bubble phase):
 * i campi di testo le consumano per primi e non vengono disturbati.
 */
object DesktopShortcuts {

    // Virtual key dei tasti multimediali (non esposte da java.awt.event.KeyEvent)
    private const val VK_MEDIA_NEXT_TRACK = 0xB0
    private const val VK_MEDIA_PREV_TRACK = 0xB1
    private const val VK_MEDIA_PLAY_PAUSE = 0xB3

    val paletteVisibleState: MutableState<Boolean> = mutableStateOf(false)
    val cheatSheetVisibleState: MutableState<Boolean> = mutableStateOf(false)
    val openMediaDialogVisibleState: MutableState<Boolean> = mutableStateOf(false)

    fun toggleOpenMediaDialog() {
        val next = !openMediaDialogVisibleState.value
        openMediaDialogVisibleState.value = next
        if (next) {
            paletteVisibleState.value = false
            cheatSheetVisibleState.value = false
        }
    }

    fun togglePalette() {
        val next = !paletteVisibleState.value
        paletteVisibleState.value = next
        if (next) cheatSheetVisibleState.value = false
    }

    fun toggleCheatSheet() {
        val next = !cheatSheetVisibleState.value
        cheatSheetVisibleState.value = next
        if (next) paletteVisibleState.value = false
    }

    fun hideOverlays() {
        paletteVisibleState.value = false
        cheatSheetVisibleState.value = false
        openMediaDialogVisibleState.value = false
    }

    private var installed = false

    /**
     * Installazione UNICA del dispatcher AWT globale (chiamare nel bootstrap
     * di main.kt). Gestisce:
     *  - Ctrl+K: apre/chiude la Command Palette;
     *  - F1: apre/chiude la guida scorciatoie;
     *  - tasti multimediali: Play/Pausa, Successivo, Precedente.
     */
    fun installGlobalDispatcher() {
        if (installed) return
        installed = true
        runCatching {
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .addKeyEventDispatcher { event ->
                    if (event.id != KeyEvent.KEY_PRESSED) return@addKeyEventDispatcher false
                    when {
                        event.isControlDown && !event.isShiftDown &&
                                event.keyCode == KeyEvent.VK_K -> {
                            togglePalette()
                            true
                        }
                        event.isControlDown && !event.isShiftDown &&
                                event.keyCode == KeyEvent.VK_O -> {
                            toggleOpenMediaDialog()
                            true
                        }
                        event.keyCode == KeyEvent.VK_F1 -> {
                            toggleCheatSheet()
                            true
                        }
                        event.keyCode == VK_MEDIA_PLAY_PAUSE -> {
                            DesktopPlaybackHub.togglePlayPause()
                            true
                        }
                        event.keyCode == VK_MEDIA_NEXT_TRACK -> {
                            DesktopPlaybackHub.onNext?.invoke()
                            true
                        }
                        event.keyCode == VK_MEDIA_PREV_TRACK -> {
                            DesktopPlaybackHub.onPrevious?.invoke()
                            true
                        }
                        else -> false
                    }
                }
        }
    }
}
