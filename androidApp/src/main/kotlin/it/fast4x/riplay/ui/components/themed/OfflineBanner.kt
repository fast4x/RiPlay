package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.R
import it.fast4x.riplay.utils.colorPalette

/** Banner mostrato in cima alla Home quando non c'è connessione (contenuti dalla cache). */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
    val colorPalette = colorPalette()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .background(colorPalette.background2)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.airplane),
            contentDescription = null,
            tint = colorPalette.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(R.string.home_offline_banner),
            style = AtelierType.body.copy(color = colorPalette().text),
            color = colorPalette.textSecondary
        )
    }
}
