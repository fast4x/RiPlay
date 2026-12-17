package it.fast4x.riplay.enums

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.fast4x.riplay.R

enum class SeasonEffectIntensity {
    Low,
    Normal;

    val displayName: String
        @Composable
        get() = when (this) {
            Low -> stringResource(R.string.season_intensity_low)
            Normal -> stringResource(R.string.season_intensity_normal)
        }
}
