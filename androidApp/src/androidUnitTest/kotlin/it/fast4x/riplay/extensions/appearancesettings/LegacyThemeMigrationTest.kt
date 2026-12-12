package it.fast4x.riplay.extensions.appearancesettings

import it.fast4x.riplay.extensions.appearancesettings.repository.AppearancePresetRepositoryImpl
import it.fast4x.riplay.extensions.preferences.PreferenceKey
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LegacyThemeMigrationTest {

    @Test
    fun `migration flag is preserved by preference cleanup`() {
        assertTrue(
            PreferenceKey.LEGACY_THEME_MIGRATION_DONE.key in PreferenceKey.allKeys
        )
    }

    @Test
    fun `legacy migration runs only on the first transition`() {
        assertTrue(
            AppearancePresetRepositoryImpl.shouldMigrateLegacyThemePreset(
                migrationAlreadyDone = false,
                auraExists = false,
                legacyExists = false,
            )
        )
    }

    @Test
    fun `deleted legacy theme is not recreated after migration`() {
        assertFalse(
            AppearancePresetRepositoryImpl.shouldMigrateLegacyThemePreset(
                migrationAlreadyDone = true,
                auraExists = true,
                legacyExists = false,
            )
        )
    }

    @Test
    fun `existing built-ins prevent a second migration`() {
        assertFalse(
            AppearancePresetRepositoryImpl.shouldMigrateLegacyThemePreset(
                migrationAlreadyDone = false,
                auraExists = true,
                legacyExists = false,
            )
        )
    }

    @Test
    fun `an existing legacy theme is never duplicated`() {
        assertFalse(
            AppearancePresetRepositoryImpl.shouldMigrateLegacyThemePreset(
                migrationAlreadyDone = false,
                auraExists = false,
                legacyExists = true,
            )
        )
    }
}
