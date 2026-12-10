package it.fast4x.riplay.plugins

/**
 * Cosa questa build può fare sui plugin. Non è una preferenza utente: è una
 * capability del binario, dichiarata per flavor.
 *
 * - full: può scaricare/installare/aggiornare APK (REQUEST_INSTALL_PACKAGES).
 * - foss: non installa APK (policy F-Droid); mostra "Ottieni" aprendo repo_url.
 */
interface PluginManagementPolicy {
    val canInstallAndUpdate: Boolean
    val canUninstall: Boolean
    val canOpenPluginApp: Boolean
}
