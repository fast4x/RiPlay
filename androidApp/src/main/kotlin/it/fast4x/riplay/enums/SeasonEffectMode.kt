package it.fast4x.riplay.enums

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.fast4x.riplay.R

enum class SeasonEffectMode {
    Auto,
    Manual;

    val displayName: String
        @Composable
        get() = when (this) {
            Auto -> stringResource(R.string.season_mode_auto)
            Manual -> stringResource(R.string.season_mode_manual)
        }
}
