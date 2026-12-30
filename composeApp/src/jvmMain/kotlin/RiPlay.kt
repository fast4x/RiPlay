// Entrypoint JVM ufficiale dell'app desktop: classe "RiPlay" (non "MainKt").
// Su Linux il toolkit AWT/X11 ricava WM_CLASS dal nome della classe che
// contiene main() (sun.awt.X11.XToolkit): con "MainKt" il taskbar/dock
// (GNOME/KDE) non riconosceva RiPlay e mostrava l'icona generica con il
// tooltip "MainKt". Con questa classe il WM_CLASS diventa "RiPlay" e
// combacia con le voci .desktop (StartupWMClass=RiPlay).
// NB: "MainKt.main()" resta come alias legacy in main.kt per le run
// configuration IDE gia' esistenti.
@file:JvmName("RiPlay")

fun main(args: Array<String>) {
    riplayEntry()
}
