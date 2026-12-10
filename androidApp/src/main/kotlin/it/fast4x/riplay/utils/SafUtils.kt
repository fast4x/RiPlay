package it.fast4x.riplay.utils

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile

/**
 * Converte un URI SAF `content://.../tree/...` in un percorso leggibile, SOLO
 * per la UI:
 *  - memoria interna:   "primary:Music"             -> "/Music"
 *  - scheda SD:         "1234-5678:Musik/DickBrave"  -> "/storage/1234-5678/Musik/DickBrave"
 *
 * L'URI originale resta la fonte di verità e va salvato così com'è.
 */
fun readablePathFromTreeUri(uri: Uri): String? = runCatching {
    // getTreeDocumentId lancia IllegalArgumentException se l'URI non è un tree
    // URI: runCatching la intercetta e ritorna null (evitiamo isTreeUri, API 24).
    val docId = DocumentsContract.getTreeDocumentId(uri)
    val split = docId.split(":")
    val volume = split[0]
    val relative = split.getOrNull(1).orEmpty()
    if (volume.equals("primary", ignoreCase = true))
        "/$relative".ifEmpty { "/" }
    else
        "/storage/$volume/$relative"
}.getOrNull()

/**
 * Nome leggibile di una cartella scelta con il picker SAF, da mostrare in UI.
 *
 * Prova prima il nome reale del documento (es. "Download", "Backup RiPlay") e
 * in caso di provider che non espongono il nome ricade sul percorso leggibile
 * ricavato dall'URI.
 */
fun folderDisplayName(context: Context, uriString: String): String {
    if (uriString.isBlank()) return ""

    val uri = runCatching { Uri.parse(uriString) }.getOrNull()
    if (uri != null && uriString.startsWith("content://")) {
        val documentName = runCatching {
            DocumentFile.fromTreeUri(context, uri)?.name
        }.getOrNull()
        if (!documentName.isNullOrBlank()) return documentName
    }

    val readablePath = uri?.let { readablePathFromTreeUri(it) }
    if (!readablePath.isNullOrBlank()) return readablePath

    return runCatching { Uri.decode(uriString) }.getOrDefault(uriString)
}
