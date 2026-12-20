package it.fast4x.riplay.ui.components.themed

import it.fast4x.riplay.ui.components.atelier.AtelierType

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.fast4x.riplay.R
import it.fast4x.riplay.ui.components.tv.tvFocusRing
import it.fast4x.riplay.ui.styling.color
import it.fast4x.riplay.utils.colorPalette

/**
 * Testo "citato" (tipicamente la bio Wikipedia dell'artista o la descrizione
 * dell'album) usato nella sezione "Info e Community".
 *
 * Il testo è limitato a [collapsedMaxLines] righe; se supera il limite compare
 * un "Leggi tutto"/"Leggi meno" per espanderlo/comprimerlo. Le virgolette
 * caporali sono parte del componente, così le tre schermate che lo usano
 * (Artist, Album, UserChannel) restano identiche.
 */
@Composable
fun ExpandableQuotedText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    collapsedMaxLines: Int = 5,
) {
    // Chiave = text: se arriva un testo diverso (o la bio viene caricata dopo
    // il primo frame) lo stato torna compresso, per non aprirsi a metà di un
    // contenuto nuovo.
    var expanded by rememberSaveable(text) { mutableStateOf(false) }
    var overflowing by remember(text) { mutableStateOf(false) }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            BasicText(
                text = "“",
                style = AtelierType.label.copy(color = colorPalette().text),
                modifier = Modifier
                    .offset(y = (-8).dp)
                    .align(Alignment.Top)
            )

            BasicText(
                text = text,
                style = style,
                maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (!expanded)
                        overflowing = layoutResult.hasVisualOverflow
                },
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .weight(1f)
            )

            BasicText(
                text = "„",
                style = AtelierType.label.copy(color = colorPalette().text),
                modifier = Modifier
                    .offset(y = 4.dp)
                    .align(Alignment.Bottom)
            )
        }

        // Mostrato solo se il testo è effettivamente troncato (o se è già
        // aperto, per poterlo richiudere).
        if (overflowing || expanded) {
            BasicText(
                text = stringResource(
                    if (expanded) R.string.read_less else R.string.read_more
                ),
                style = AtelierType.label.copy(color = colorPalette().text).color(colorPalette().accent),
                modifier = Modifier
                    .padding(start = 24.dp)
                    .tvFocusRing(focusedScale = 1f)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 6.dp)
            )
        }
    }
}
