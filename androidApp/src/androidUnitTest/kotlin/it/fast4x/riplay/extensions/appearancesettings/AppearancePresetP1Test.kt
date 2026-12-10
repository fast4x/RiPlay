package it.fast4x.riplay.extensions.appearancesettings

import it.fast4x.riplay.data.models.AppearancePresetEntity
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePreset
import it.fast4x.riplay.extensions.appearancesettings.models.AppearancePresetDto
import it.fast4x.riplay.extensions.appearancesettings.models.AppearanceSettings
import it.fast4x.riplay.extensions.appearancesettings.models.PresetSource
import it.fast4x.riplay.extensions.appearancesettings.models.ThemeFileJson
import it.fast4x.riplay.extensions.appearancesettings.models.ThemePublishJson
import it.fast4x.riplay.extensions.appearancesettings.repository.RemotePresetAction
import it.fast4x.riplay.extensions.appearancesettings.repository.remotePresetAction
import it.fast4x.riplay.extensions.appearancesettings.repository.shouldRefreshInstalledTheme
import it.fast4x.riplay.extensions.appearancesettings.utils.checksum
import it.fast4x.riplay.extensions.appearancesettings.utils.toDomain
import it.fast4x.riplay.extensions.appearancesettings.utils.toDto
import it.fast4x.riplay.extensions.appearancesettings.utils.toEntity
import it.fast4x.riplay.extensions.appearancesettings.utils.validateChecksum
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import it.fast4x.riplay.utils.JsonManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppearancePresetP1Test {

    @Test
    fun `entity roundtrip preserves metadata and installed state`() {
        val preset = AppearancePreset(
            id = "community.theme",
            name = "Community Theme",
            imageUrl = "https://example.com/preview.png",
            author = "Author",
            authorUrl = "https://example.com/author",
            description = "A test theme",
            version = "2.1.0",
            tags = listOf("dark", "minimal"),
            updatedAt = 123456789L,
            checksum = "sha256:abc",
            installed = false,
            source = PresetSource.REMOTE,
            settings = AppearanceSettings()
        )

        val entity = preset.toEntity()

        assertEquals("REMOTE", entity.source)
        assertFalse(entity.installed)
        assertEquals("dark,minimal", entity.tags)
        assertEquals(123456789L, entity.updatedAt)

        val restored = entity.toDomain()
        assertEquals(preset.id, restored.id)
        assertEquals(preset.name, restored.name)
        assertEquals(preset.description, restored.description)
        assertEquals(preset.authorUrl, restored.authorUrl)
        assertEquals(preset.version, restored.version)
        assertEquals(preset.tags, restored.tags)
        assertEquals(preset.checksum, restored.checksum)
        assertEquals(preset.installed, restored.installed)
        assertEquals(PresetSource.REMOTE, restored.source)
    }

    @Test
    fun `unknown source falls back to imported`() {
        val entity = AppearancePresetEntity(
            id = "legacy",
            name = "Legacy",
            author = null,
            imageUrl = null,
            localImageRes = null,
            isBuiltIn = false,
            settingsJson = JsonManager.encodeToString(AppearanceSettings()),
            source = "SOMETHING_OLD"
        )

        assertEquals(PresetSource.IMPORTED, entity.toDomain().source)
    }

    @Test
    fun `dto accepts both snake case and camel case image url`() {
        val snake = """
            {"id":"a","name":"A","image_url":"https://example.com/a.png","settings":{}}
        """.trimIndent()
        val camel = """
            {"id":"b","name":"B","imageUrl":"https://example.com/b.png","settings":{}}
        """.trimIndent()

        val snakeDto = JsonManager.decodeFromString<AppearancePresetDto>(snake)
        val camelDto = JsonManager.decodeFromString<AppearancePresetDto>(camel)

        assertEquals("https://example.com/a.png", snakeDto.imageUrl)
        assertEquals("https://example.com/b.png", camelDto.imageUrl)
    }

    @Test
    fun `entity computes checksum when missing`() {
        val preset = AppearancePreset(
            id = "checksum",
            name = "Checksum",
            source = PresetSource.USER,
            settings = AppearanceSettings(blurStrength = 42f)
        )

        val checksum = preset.toEntity().checksum

        assertTrue(checksum != null && checksum.startsWith("sha256:"))
    }

    @Test
    fun `checksum validation accepts matching hash and rejects mismatches`() {
        val settings = AppearanceSettings(blurStrength = 33f)
        val valid = AppearancePresetDto(
            id = "valid",
            name = "Valid",
            checksum = settings.checksum(),
            settings = settings
        )
        val invalid = valid.copy(checksum = "sha256:deadbeef")

        valid.validateChecksum()
        assertFailsWith<IllegalArgumentException> { invalid.validateChecksum() }
    }

    @Test
    fun `theme file json writes only non default settings`() {
        val preset = AppearancePreset(
            id = "delta",
            name = "Delta",
            source = PresetSource.USER,
            settings = AppearanceSettings(blurStrength = 77f)
        )

        val json = ThemeFileJson.encodeToString(preset.toDto())

        assertTrue(json.contains("blurStrength"))
        // showThumbnail è al valore di default e non deve essere serializzato.
        assertFalse(json.contains("showThumbnail"))

        val restored = ThemeFileJson.decodeFromString<AppearancePresetDto>(json)
        assertEquals(77f, restored.settings.blurStrength)
        assertEquals(AppearanceSettings().showThumbnail, restored.settings.showThumbnail)
    }

    @Test
    fun `publish json always includes version and settings`() {
        val json = ThemePublishJson.encodeToString(
            AppearancePresetDto(id = "publish", name = "Publish")
        )

        val obj = ThemePublishJson.parseToJsonElement(json).jsonObject
        assertEquals("1.0.0", obj["version"]?.jsonPrimitive?.content)
        assertTrue(obj.containsKey("settings"))
    }

    @Test
    fun `missing remote theme is deleted only when not installed`() {
        assertEquals(
            RemotePresetAction.DELETE,
            remotePresetAction(remoteEntity("gone", installed = false), emptySet(), false)
        )
        assertEquals(
            RemotePresetAction.KEEP_LOCAL,
            remotePresetAction(remoteEntity("installed", installed = true), emptySet(), false)
        )
    }

    @Test
    fun `remote theme still in catalog or built in is left untouched`() {
        assertEquals(
            RemotePresetAction.LEAVE,
            remotePresetAction(remoteEntity("present", installed = false), setOf("present"), false)
        )
        assertEquals(
            RemotePresetAction.LEAVE,
            remotePresetAction(remoteEntity("aura", installed = true), emptySet(), true)
        )
    }

    @Test
    fun `installed catalog theme refreshes only when version changes`() {
        assertTrue(shouldRefreshInstalledTheme(true, "1.0.0", "1.0.1"))
        assertFalse(shouldRefreshInstalledTheme(true, "1.0.1", "1.0.1"))
        assertFalse(shouldRefreshInstalledTheme(false, "1.0.0", "1.0.1"))
    }

    private fun remoteEntity(id: String, installed: Boolean) = AppearancePresetEntity(
        id = id,
        name = id,
        author = null,
        imageUrl = null,
        localImageRes = null,
        settingsJson = "{}",
        installed = installed,
        source = "REMOTE"
    )
}
