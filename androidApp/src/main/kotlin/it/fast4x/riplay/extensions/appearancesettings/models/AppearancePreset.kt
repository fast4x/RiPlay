package it.fast4x.riplay.extensions.appearancesettings.models

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames

data class AppearancePreset(
    val id: String,
    val name: String,
    val imageRes: Int? = null,
    val imageUrl: String? = null,
    val author: String? = null,
    val authorUrl: String? = null,
    val shareUrl: String? = null,
    val description: String? = null,
    val version: String = "1.0.0",
    val tags: List<String> = emptyList(),
    val updatedAt: Long = 0L,
    val checksum: String? = null,
    val installed: Boolean = true,
    val source: PresetSource = PresetSource.BUILTIN,
    val settings: AppearanceSettings
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class AppearancePresetDto(
    val id: String,
    val name: String,
    @SerialName("image_url")
    @JsonNames("imageUrl")
    val imageUrl: String? = null,
    val author: String? = null,
    @SerialName("author_url")
    @JsonNames("authorUrl")
    val authorUrl: String? = null,
    @SerialName("share_url")
    @JsonNames("shareUrl")
    val shareUrl: String? = null,
    val description: String? = null,
    val version: String = "1.0.0",
    val tags: List<String> = emptyList(),
    val checksum: String? = null,
    // Default esplicito: un catalogo remoto senza "settings" non deve
    // far fallire l'intera deserializzazione.
    val settings: AppearanceSettings = AppearanceSettings()
)

/**
 * Formato dei file tema esportati: serializza solo i campi diversi dai default
 * (delta), così i temi restano piccoli e compatibili con l'evoluzione dello schema.
 */
@OptIn(ExperimentalSerializationApi::class)
val ThemeFileJson = Json {
    encodeDefaults = false
    explicitNulls = false
    ignoreUnknownKeys = true
    coerceInputValues = true
    prettyPrint = true
}

/**
 * Formato usato per il manifest di pubblicazione: include sempre i campi
 * obbligatori come `version` e `settings`, anche quando coincidono con i default.
 */
@OptIn(ExperimentalSerializationApi::class)
val ThemePublishJson = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
    coerceInputValues = true
    prettyPrint = true
}