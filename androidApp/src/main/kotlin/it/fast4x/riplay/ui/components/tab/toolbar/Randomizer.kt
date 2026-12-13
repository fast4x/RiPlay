package it.fast4x.riplay.ui.components.tab.toolbar

import androidx.compose.runtime.Composable
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.colorPalette
import kotlin.random.Random

interface Randomizer<T> {

    companion object {
        /**
         * To ensure true randomness, Random must not
         * be a constant variable
         */
        fun nextInt( until: Int ) =
            Random( System.currentTimeMillis() ).nextInt( until )
    }

    fun getItems(): List<T>

    fun onClick( index: Int )
}