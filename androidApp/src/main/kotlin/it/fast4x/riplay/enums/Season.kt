package it.fast4x.riplay.enums

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import it.fast4x.riplay.R

enum class Season {
    WINTER,
    SPRING,
    SUMMER,
    AUTUMN;

    val displayName: String
        @Composable
        get() = when (this) {
            WINTER -> stringResource(R.string.season_winter)
            SPRING -> stringResource(R.string.season_spring)
            SUMMER -> stringResource(R.string.season_summer)
            AUTUMN -> stringResource(R.string.season_autumn)
        }
}
