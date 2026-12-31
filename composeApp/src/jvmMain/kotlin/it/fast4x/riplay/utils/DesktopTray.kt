package it.fast4x.riplay.utils

import it.fast4x.riplay.i18n.ds
import java.awt.AWTEvent
import java.awt.Color
import java.awt.EventQueue
import java.awt.Font
import java.awt.Frame
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Polygon
import java.awt.RenderingHints
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.Window
import java.awt.event.AWTEventListener
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.MouseMotionAdapter
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.util.Base64
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import javax.swing.JDialog
import javax.swing.JPanel

/*
 *
 * Implementazione java.awt.SystemTray (nativa, nessuna dipendenza extra):
 * le azioni arrivano sul thread AWT-EDT; le scritte di stato Compose sono
 * consentite da qualunque thread. I comandi player passano da
 * [DesktopPlaybackHub] (registrato da ThreeColumnsApp all'avvio): quindi
 * funzionano anche a finestra nascosta. Se il sistema non ha tray
 * (SystemTray.isSupported() false) la classe resta inerte e la chiusura
 * della finestra torna a uscire dall'app (main.kt).
 */
object DesktopTray {

    /** TRUE se il sistema offre un'area di notifica (verifica sicura). */
    val isSupported: Boolean
        get() = runCatching { SystemTray.isSupported() }.getOrDefault(false)

    /** TRUE se l'icona e' davvero stata aggiunta (main.kt: decide se la
     *  chiusura della finestra nasconde o esce). */
    var running: Boolean = false
        private set

    /** Callback registrate da main.kt (composizione). */
    @Volatile var showWindow: (() -> Unit)? = null
    @Volatile var requestExit: (() -> Unit)? = null

    private var trayIcon: TrayIcon? = null
    private var menuWindow: TrayMenuWindow? = null

    /** Istante dell'ultimo click destro GESTITO (antirimbalzo pressed/
     *  released, vedi [onTrayRightClick]). */
    private var lastRightClickActMs = 0L

    private var menuHiddenByFocusLossAtMs = 0L

    /** Voce del menu (action = comando al click). */
    private class MenuEntry(val label: String, val action: (() -> Unit)?)

    /** Segnaposto separatore nella lista delle voci. */
    private object MenuSeparator

    private val MENU_SEPARATOR = MenuSeparator

    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "riplay-tray").apply { isDaemon = true }
    }

    fun start() {
        if (running) return
        if (!isSupported) {
            println("[RiPlay-Tray] SystemTray non supportato su questo sistema: tray disattivato")
            return
        }
        runCatching {
            val tray = SystemTray.getSystemTray()

            val icon = TrayIcon(appIconImage(), "RiPlay")
            icon.isImageAutoSize = true

            icon.addMouseListener(object : MouseAdapter() {
                override fun mouseClicked(e: MouseEvent) {
                    // DOPPIO CLICK = riapri la finestra (singolo click:
                    // niente, per non rubare il gesto al menu)
                    if (e.clickCount >= 2 && e.button == MouseEvent.BUTTON1) {
                        showWindow?.invoke()
                    }
                }

                override fun mousePressed(e: MouseEvent) = onTrayRightClick(e)

                override fun mouseReleased(e: MouseEvent) = onTrayRightClick(e)
            })

            tray.add(icon)
            trayIcon = icon
            running = true
            println("[RiPlay-Tray] icona nel tray attiva (doppio click = mostra la finestra, " +
                    "click destro = menu)")

            // aggiorna etichetta play/pausa + tooltip (brano in riproduzione)
            scheduler.scheduleWithFixedDelay({
                runCatching { refreshDynamicLabel() }.getOrNull()
            }, 2L, 2L, TimeUnit.SECONDS)
        }.onFailure {
            println("[RiPlay-Tray] tray non disponibile: ${it.message}")
        }
    }

    /** Riporta la finestra in primo piano DOPO che la composizione l'ha
     *  resa di nuovo visibile (300ms: un frame per il passaggio di stato). */
    fun bringToFrontLater() {
        scheduler.schedule({
            EventQueue.invokeLater {
                runCatching {
                    // la principale e' l'ultima creata: portandole tutte in
                    // fronte in ordine, l'app finisce sopra (la splash, se
                    // ancora viva, e' sempre alwaysOnTop e non disturba)
                    java.awt.Window.getWindows().forEach { w ->
                        if (w.isVisible || w.isShowing) w.toFront()
                    }
                }
            }
        }, 300L, TimeUnit.MILLISECONDS)
    }


    private fun onTrayRightClick(e: MouseEvent) {
        if (e.button != MouseEvent.BUTTON3) return
        val now = System.currentTimeMillis()
        if (now - lastRightClickActMs < 300) {
            println("[RiPlay-Tray] click destro: secondo evento dello stesso click, ignoro")
            return
        }
        lastRightClickActMs = now
        println("[RiPlay-Tray] click destro ricevuto a (${e.xOnScreen},${e.yOnScreen}) " +
                "(${if (e.id == MouseEvent.MOUSE_PRESSED) "pressed" else "released"})")
        val w = menuWindow
        if (w != null && w.isVisible) {
            println("[RiPlay-Tray] menu: click destro mentre aperto -> chiudo (toggle)")
            w.dismiss()
        } else if (System.currentTimeMillis() - menuHiddenByFocusLossAtMs < 350) {
            menuHiddenByFocusLossAtMs = 0L
            println("[RiPlay-Tray] menu: chiuso dal click corrente (focus alla taskbar), non riapro")
        } else {
            runCatching { openMenuAt(e.xOnScreen, e.yOnScreen) }
                .onFailure { println("[RiPlay-Tray] ERRORE aprendo il menu: $it") }
        }
    }

    /** Costruisce le voci con lo stato CORRENTE del player e apre il menu
     *  disegnato su misura nel punto dell'icona del tray (si e' gia' sull'
     *  AWT-EDT: gli eventi del TrayIcon arrivano lì). */
    private fun openMenuAt(eventX: Int, eventY: Int) {
        val pointer = runCatching { MouseInfo.getPointerInfo() }.getOrNull()
        val px = pointer?.location?.x ?: eventX
        val py = pointer?.location?.y ?: eventY
        if (px != eventX || py != eventY) {
            println("[RiPlay-Tray] spazio coordinate diverso: evento=($eventX,$eventY), " +
                    "puntatore=($px,$py) -> uso il puntatore (coerente con setLocation)")
        }
        val playing =
            runCatching { DesktopPlaybackHub.activeController?.state?.value?.isPlaying == true }
                .getOrDefault(false)
        val entries: List<Any> = listOf(
            MenuEntry(ds("tray.show")) { showWindow?.invoke() },
            MENU_SEPARATOR,
            MenuEntry(ds("player.previous")) {
                runCatching { DesktopPlaybackHub.onPrevious?.invoke() }
            },
            MenuEntry(if (playing) ds("player.pause") else ds("player.play")) {
                runCatching {
                    val c = DesktopPlaybackHub.activeController ?: return@runCatching
                    if (c.state.value.isPlaying) c.pause() else c.play()
                }
            },
            MenuEntry(ds("player.next")) {
                runCatching { DesktopPlaybackHub.onNext?.invoke() }
            },
            MENU_SEPARATOR,
            MenuEntry(ds("tray.quit")) { requestExit?.invoke() },
        )
        val owner = findOwnerWindow()
        val existing = menuWindow
        val win = if (existing != null && (existing.owner != null || owner == null)) {
            existing
        } else {
            // Se il primo click e' arrivato prima che esistesse una finestra
            // applicativa, ricrea il menu con l'owner ora disponibile cosi'
            // il WM lo tratta comunque da subito come popup transiente.
            existing?.dispose()
            TrayMenuWindow(owner).also { menuWindow = it }
        }
        win.openAt(entries, px, py, pointer?.device)
    }

    /**
     * Finestra proprietaria del menu (la principale di RiPlay).
     *
     * Su X11/Linux AWT imposta _NET_WM_STATE_SKIP_TASKBAR e WM_TRANSIENT_FOR
     * per ogni finestra con owner: senza owner il JDialog del menu veniva
     * trattato dal window manager come una finestra applicativa separata,
     * creando una seconda voce di RiPlay nella taskbar/dock. Inoltre il tipo
     * UTILITY evita decorazioni e raggruppamento come app autonoma.
     */
    private fun findOwnerWindow(): Window? {
        val displayable = Window.getWindows().filter {
            it.isDisplayable && it !is TrayMenuWindow && it !is JDialog
        }
        return displayable.filterIsInstance<Frame>()
            .maxByOrNull { it.width.toLong() * it.height.toLong() }
            ?: displayable.maxByOrNull { it.width.toLong() * it.height.toLong() }
    }

    /** Aggiorna il tooltip con il titolo del brano corrente.
     *  Eseguito sull'EDT: le proprieta' AWT non vanno toccate da thread
     *  esterni. (Il menu ricostruisce le voci ad ogni apertura, quindi non
     *  serve piu' aggiornare l'etichetta play/pausa a tempo.) */
    private fun refreshDynamicLabel() {
        val title = runCatching { DesktopPlaybackHub.currentSongTitle() }.getOrNull()
        EventQueue.invokeLater {
            runCatching {
                trayIcon?.toolTip = if (title.isNullOrBlank()) "RiPlay"
                                    else "RiPlay — $title"
            }
        }
    }


    private var cachedAppIcon: BufferedImage? = null

    private fun appIconImage(): BufferedImage {
        cachedAppIcon?.let { return it }
        val decoded = runCatching {
            val png = Base64.getMimeDecoder().decode(APP_ICON_PNG_B64.trim())
            ImageIO.read(ByteArrayInputStream(png))
        }.getOrNull()
        return (decoded ?: drawFallbackIcon()).also { cachedAppIcon = it }
    }

    private class TrayMenuWindow(owner: Window?) : JDialog(owner) {

        /** Riga disegnata: voce (indice in [entries]) o separatore. */
        private class Row(val entryIdx: Int, val separator: Boolean,
                          val y: Int, val height: Int)

        private var entries: List<Any> = emptyList()
        private var rows: List<Row> = emptyList()
        private var hoverRow = -1

        /** STEP 10k: istante dell'ultima azione su una voce: antirimbalzo
         *  pressione/rilascio per far agire lo stesso click fisico una
         *  volta sola (vedi [RowPanel] e [clickOutsideRows]). */
        private var lastRowActMs = 0L

        /** STEP 10k: i pannelli delle voci (componenti Swing reali). */
        private val rowPanels = ArrayList<RowPanel>()

        /** Istante di apertura (per la grazia focus, vedi windowLostFocus). */
        private var openedAtMs = 0L

        /** STEP 10j: timer dei tentativi ripetuti di presa del focus (il
         *  primo requestFocusInWindow puo' perdere la gara con
         *  l'attivazione della taskbar scatenata dal click sull'icona). */
        private var focusRetryTimer: javax.swing.Timer? = null

        /** Ascoltatore globale attivo solo a menu aperto ([installGrab]). */
        private var outsideGrab: AWTEventListener? = null

        private val bg = Color(0xF9, 0xF9, 0xF9)
        private val hoverBg = Color(0xEA, 0xEA, 0xEA)
        private val fg = Color(0x1B, 0x1B, 0x1B)
        private val borderCol = Color(0xD9, 0xD9, 0xD9)
        private val font = Font("Segoe UI", Font.PLAIN, 12)

        init {
            isUndecorated = true
            // Popup/utility transiente del tray: niente voce separata in
            // taskbar/dock (su X11 l'owner aggiunge anche SKIP_TASKBAR).
            // Va impostato PRIMA che la finestra diventi displayable.
            setType(Window.Type.UTILITY)
            focusableWindowState = true
            isAlwaysOnTop = true          // mai sotto la taskbar o l'app
            background = bg

            val cp0 = contentPane as javax.swing.JComponent
            cp0.background = bg
            cp0.isOpaque = true
            cp0.border = javax.swing.border.LineBorder(borderCol, 1)
            cp0.layout = null
            addWindowFocusListener(object : WindowAdapter() {
                override fun windowGainedFocus(e: WindowEvent) {
                    println("[RiPlay-Tray] menu: focus ottenuto")
                }

                override fun windowLostFocus(e: WindowEvent) {
                    if (!isVisible) return
                    val dt = System.currentTimeMillis() - openedAtMs
                    if (dt < 200) {
                        println("[RiPlay-Tray] menu: focus perso dopo ${dt}ms " +
                                "dall'apertura (gara di attivazione, ignoro e riprovo)")
                        return
                    }
                    println("[RiPlay-Tray] menu: chiuso (focus andato a un'altra finestra " +
                            "dopo ${dt}ms)")
                    hideNow(byFocusLoss = true)
                }
            })

            addMouseListener(object : MouseAdapter() {
                override fun mousePressed(e: MouseEvent) = clickOutsideRows(e)

                override fun mouseReleased(e: MouseEvent) = clickOutsideRows(e)

                override fun mouseExited(e: MouseEvent) = setHover(-1)
            })
            addMouseMotionListener(object : MouseMotionAdapter() {
                override fun mouseMoved(e: MouseEvent) {
                    setHover(rows.indexOfFirst {
                        !it.separator && e.y >= it.y && e.y < it.y + it.height
                    })
                }
            })
            // ESC = chiudi
            addKeyListener(object : KeyAdapter() {
                override fun keyPressed(e: KeyEvent) {
                    if (e.keyCode == KeyEvent.VK_ESCAPE) {
                        println("[RiPlay-Tray] menu: chiuso con ESC")
                        hideNow()
                    }
                }
            })
        }

        /** Chiude il menu (usato anche dal toggle del click destro). */
        fun dismiss() = hideNow()

        private fun installGrab() {
            if (outsideGrab != null) return
            val l = AWTEventListener { ev ->
                if (ev is KeyEvent && ev.id == KeyEvent.KEY_PRESSED &&
                    ev.keyCode == KeyEvent.VK_ESCAPE && isVisible) {
                    println("[RiPlay-Tray] menu: chiuso con ESC (grab globale)")
                    hideNow()
                    return@AWTEventListener
                }
                if (ev is MouseEvent && ev.id == MouseEvent.MOUSE_PRESSED && isVisible) {
                    // la sorgente puo' non essere un Component (es. gli
                    // eventi del TrayIcon, che arrivano pure qui): non e'
                    // un click su una finestra dell'app, ignora
                    val src = ev.source as? java.awt.Component
                        ?: return@AWTEventListener
                    val win = javax.swing.SwingUtilities.getWindowAncestor(src)
                    if (win != null && win !== this) {
                        println("[RiPlay-Tray] menu: click su un'altra finestra dell'app -> chiudo")
                        hideNow()
                    }
                }
            }
            outsideGrab = l
            Toolkit.getDefaultToolkit().addAWTEventListener(
                l, AWTEvent.MOUSE_EVENT_MASK or AWTEvent.KEY_EVENT_MASK)
        }

        private fun removeGrab() {
            val l = outsideGrab ?: return
            outsideGrab = null
            runCatching { Toolkit.getDefaultToolkit().removeAWTEventListener(l) }
        }

        /** Costruisce righe e dimensioni, posiziona sopra il punto del tray
         *  (dentro l'area utile dello schermo, senza coprire la taskbar) e
         *  mostra la finestra prendendone il focus. */
        fun openAt(newEntries: List<Any>, screenX: Int, screenY: Int,
                   pointerDevice: GraphicsDevice?) {
            entries = newEntries
            hoverRow = -1

            val fm = getFontMetrics(font)
            val rowH = fm.height + 16          // la spaziatura che mancava
            val sepH = 9
            val padX = 14
            val textW = entries.filterIsInstance<MenuEntry>()
                .maxOfOrNull { fm.stringWidth(it.label) } ?: 0
            val w = textW + padX * 2 + 12
            var h = 8
            val built = ArrayList<Row>()
            entries.forEachIndexed { i, e ->
                if (e is MenuSeparator) {
                    built.add(Row(-1, true, h, sepH)); h += sepH
                } else {
                    built.add(Row(i, false, h, rowH)); h += rowH
                }
            }
            h += 8
            rows = built
            setSize(w, h)

            lastRowActMs = 0L
            val cp = contentPane as javax.swing.JComponent
            cp.removeAll()
            rowPanels.clear()
            built.forEachIndexed { idx, row ->
                val p = RowPanel(idx, row)
                p.setBounds(1, row.y, w - 2, row.height)
                cp.add(p)
                rowPanels.add(p)
            }
            cp.revalidate()
            cp.repaint()

            val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()

            val screen = pointerDevice?.defaultConfiguration
                ?: ge.screenDevices.map { it.defaultConfiguration }
                    .firstOrNull { it.bounds.contains(screenX, screenY) }
                ?: ge.defaultScreenDevice.defaultConfiguration
            val b = screen.bounds
            val ins = Toolkit.getDefaultToolkit().getScreenInsets(screen)
            val nx = (screenX - w / 2).coerceIn(b.x + ins.left, b.x + b.width - ins.right - w)
            val above = screenY - h - 6        // il tray e' in basso: apri sopra
            val bottom = b.y + b.height - ins.bottom - h
            var ny = if (above >= b.y + ins.top) above
                     else (screenY + 6).coerceAtMost(bottom)

            ny = ny.coerceIn(b.y + ins.top, bottom.coerceAtLeast(b.y + ins.top))
            setLocation(nx, ny)

            openedAtMs = System.currentTimeMillis()
            installGrab()
            isVisible = true
            toFront()
            requestFocusInWindow()
            startFocusRetries()
            repaint()
            println("[RiPlay-Tray] menu: apro a ($nx,$ny) ${w}x${h}px " +
                    "(riga $rowH px, metriche font ${fm.height} px, schermo " +
                    "${b.x},${b.y} ${b.width}x${b.height}, dpi " +
                    "${Toolkit.getDefaultToolkit().screenResolution})")
        }


        private fun startFocusRetries() {
            focusRetryTimer?.stop()
            var attempt = 0
            val t = javax.swing.Timer(80, null)
            t.isRepeats = true
            t.addActionListener {
                attempt++
                if (!isVisible || isFocused || attempt > 5) {
                    if (attempt > 5) {
                        println("[RiPlay-Tray] menu: focus non ottenuto dopo $attempt " +
                                "tentativi (chiudibile comunque: tray, voci, ESC)")
                    }
                    t.stop()
                    return@addActionListener
                }
                toFront()
                val ok = requestFocusInWindow()
                println("[RiPlay-Tray] menu: tentativo focus #$attempt (richiesta accettata: $ok)")
            }
            t.start()
            focusRetryTimer = t
        }

        private fun hideNow(byFocusLoss: Boolean = false) {
            focusRetryTimer?.stop()
            removeGrab()
            if (isVisible) {
                isVisible = false
                hoverRow = -1
                if (byFocusLoss) {
                    DesktopTray.menuHiddenByFocusLossAtMs = System.currentTimeMillis()
                }
            }
        }

        private fun setHover(idx: Int) {
            if (idx == hoverRow) return
            val old = hoverRow
            hoverRow = idx

            listOf(old, idx).filter { it in rowPanels.indices }
                .forEach { rowPanels[it].repaint() }
        }


        private fun clickOutsideRows(e: MouseEvent) {
            val row = rows.firstOrNull { e.y >= it.y && e.y < it.y + it.height }
            val entry = row?.takeIf { !it.separator }
                ?.let { entries[it.entryIdx] as? MenuEntry }
            if (entry != null) activateEntry(entry) else hideNow()
        }


        private fun activateEntry(entry: MenuEntry) {
            val now = System.currentTimeMillis()
            if (now - lastRowActMs < 300) {
                println("[RiPlay-Tray] menu: secondo evento dello stesso click sulla voce, ignoro")
                return
            }
            lastRowActMs = now
            println("[RiPlay-Tray] menu: scelta la voce \"${entry.label}\"")
            runCatching { entry.action?.invoke() }
                .onFailure { println("[RiPlay-Tray] menu: ERRORE nell'azione della voce: $it") }
            hideNow()
        }


        private inner class RowPanel(val rowIdx: Int, val row: Row) : JPanel() {

            init {
                isOpaque = true
                background = bg
                if (!row.separator) {
                    addMouseListener(object : MouseAdapter() {
                        override fun mousePressed(e: MouseEvent) = activate()

                        override fun mouseReleased(e: MouseEvent) = activate()

                        override fun mouseEntered(e: MouseEvent) = setHover(rowIdx)

                        override fun mouseExited(e: MouseEvent) {
                            if (hoverRow == rowIdx) setHover(-1)
                        }
                    })
                }
            }

            /** Esegue la voce (solo righe non separatore: i separatori non
             *  hanno listener). */
            private fun activate() {
                val entry = entries.getOrNull(row.entryIdx) as? MenuEntry
                             ?: return
                activateEntry(entry)
            }

            override fun paintComponent(g: Graphics) {
                val g2 = g.create() as Graphics2D
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                        RenderingHints.VALUE_ANTIALIAS_ON)
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
                    if (row.separator) {
                        g2.color = bg
                        g2.fillRect(0, 0, width, height)
                        g2.color = borderCol
                        g2.fillRect(9, height / 2, width - 18, 1)
                    } else {
                        g2.color = bg
                        g2.fillRect(0, 0, width, height)
                        if (rowIdx == hoverRow) {
                            g2.color = hoverBg
                            g2.fillRect(3, 0, width - 6, height)
                        }
                        val label = (entries[row.entryIdx] as MenuEntry).label
                        g2.font = font
                        val fm = g2.getFontMetrics(font)
                        g2.color = fg
                        g2.drawString(label, 13,
                                      (height - fm.height) / 2 + fm.ascent)
                    }
                } finally {
                    g2.dispose()
                }
            }
        }
    }

    /** Disegno di riserva (cerchio accent + triangolo play), usato solo se
     *  il PNG incorporato non fosse decodificabile. */
    private fun drawFallbackIcon(): BufferedImage {
        val s = 64
        val img = BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics() as Graphics2D
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        // cerchio accent (RiPlayAccent 0xFF30D158, leggermente scurito per
        // restare leggibile su taskbar chiare)
        g.color = Color(0x2A, 0xB8, 0x4D)
        g.fillOval(0, 0, s - 1, s - 1)
        // bordo interno piu' scuro
        g.color = Color(0x22, 0x8F, 0x3E)
        g.drawOval(1, 1, s - 3, s - 3)
        // triangolo play bianco
        g.color = Color.WHITE
        val tri = Polygon()
        tri.addPoint((s * 0.40).toInt(), (s * 0.28).toInt())
        tri.addPoint((s * 0.40).toInt(), (s * 0.72).toInt())
        tri.addPoint((s * 0.75).toInt(), (s * 0.50).toInt())
        g.fillPolygon(tri)
        g.dispose()
        return img
    }

    /**
     * Icona del tray: PNG 64x64 incorporato in base64, derivato dal logo
     * RiPlay. Il glifo e' bianco pieno (non un ritaglio trasparente) cosi'
     * resta leggibile e riconoscibile anche ridotto a 16-24 px sui pannelli
     * Linux chiari e scuri; la sorgente 64 px evita l'effetto impastato del
     * downscaling da 128 px. Stringa raw multi-riga: il MimeDecoder ignora
     * gli a-capo.
     */
    private const val APP_ICON_PNG_B64 = """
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
"""
}
