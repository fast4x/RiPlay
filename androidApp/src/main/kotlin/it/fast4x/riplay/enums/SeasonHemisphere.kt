package it.fast4x.riplay.enums

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.fast4x.riplay.R

enum class SeasonHemisphere {
    Auto,
    Northern,
    Southern;

    val displayName: String
        @Composable
        get() = when (this) {
            Auto -> stringResource(R.string.season_hemisphere_auto)
            Northern -> stringResource(R.string.season_hemisphere_northern)
            Southern -> stringResource(R.string.season_hemisphere_southern)
        }
}
