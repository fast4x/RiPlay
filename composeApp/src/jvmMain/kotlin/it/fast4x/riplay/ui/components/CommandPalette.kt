package it.fast4x.riplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.theme.RiPlaySurface
import it.fast4x.riplay.ui.theme.RiPlayText
import kotlinx.coroutines.delay

/**
 * Voce della COMMAND PALETTE (Ctrl+K): etichetta visibile, sottotitolo
 * opzionale, scorciatoia mostrata a destra, parole chiave per il filtro.
 */
data class PaletteCommand(
    val id: String,
    val label: String,
    val subtitle: String? = null,
    val hint: String? = null,
    val icon: ImageVector? = null,
    val keywords: String = "",
    val run: () -> Unit
)

/** Riga della guida scorciatoie (tasti + chiave i18n descrizione). */
data class ShortcutRow(val keys: String, val descriptionKey: String)

/** Catalogo delle scorciatoie mostrato nel cheat-sheet (F1). */
object DesktopShortcutCatalog {
    val rows: List<ShortcutRow> = listOf(
        ShortcutRow("Ctrl + K", "shortcuts.palette"),
        ShortcutRow("Ctrl + O", "shortcuts.open_media"),
        ShortcutRow("F1", "shortcuts.cheatsheet"),
        ShortcutRow("Space", "shortcuts.playpause"),
        ShortcutRow("Ctrl + ← / →", "shortcuts.prevnext"),
        ShortcutRow("Shift + ← / →", "shortcuts.seek"),
        ShortcutRow("Ctrl + ↑ / ↓", "shortcuts.volume"),
        ShortcutRow("S", "shortcuts.shuffle"),
        ShortcutRow("R", "shortcuts.repeat"),
        ShortcutRow("Q", "shortcuts.queue"),
        ShortcutRow("Ctrl + F", "shortcuts.search")
    )
}

/**
 * COMMAND PALETTE (Ctrl+K): overlay con campo di ricerca, elenco comandi
 * filtrato, navigazione con frecce e invio. Se la query non e' vuota, in
 * cima compare "Cerca «query»" che apre la ricerca con il testo pronto.
 */
@Composable
fun CommandPaletteOverlay(
    commands: List<PaletteCommand>,
    onSearch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        delay(90)
        runCatching { focusRequester.requestFocus() }
    }

    val trimmed = query.trim()
    val searchLabel = if (trimmed.isNotEmpty()) ds("palette.search", "query" to trimmed) else null
    val filtered = remember(query, commands) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) commands else commands.filter { c ->
            c.label.lowercase().contains(q) ||
                    c.keywords.lowercase().contains(q) ||
                    (c.subtitle?.lowercase()?.contains(q) == true)
        }
    }
    val total = filtered.size + if (searchLabel != null) 1 else 0

    fun runIndex(index: Int) {
        if (index == 0 && searchLabel != null) {
            onSearch(trimmed)
            return
        }
        val realIndex = if (searchLabel != null) index - 1 else index
        filtered.getOrNull(realIndex)?.let { command ->
            onDismiss()
            command.run()
        }
    }

    LaunchedEffect(query) { selected = 0 }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .padding(top = 92.dp)
                .width(640.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(RiPlaySurface)
                .border(1.dp, RiPlayAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* assorbe i click interni */ }
                .padding(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; selected = 0 },
                singleLine = true,
                placeholder = {
                    Text(
                        text = ds("palette.hint"),
                        color = RiPlayText.copy(alpha = 0.45f),
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = RiPlayText.copy(alpha = 0.55f),
                        modifier = Modifier.size(18.dp)
                    )
                },
                keyboardOptions = KeyboardOptions(
                    imeAction = androidx.compose.ui.text.input.ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = {
                    if (total > 0) runIndex(selected)
                }),
                textStyle = TextStyle(color = RiPlayText, fontSize = 14.sp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RiPlayAccent,
                    unfocusedBorderColor = RiPlayText.copy(alpha = 0.18f),
                    cursorColor = RiPlayAccent,
                    focusedContainerColor = RiPlayText.copy(alpha = 0.04f),
                    unfocusedContainerColor = RiPlayText.copy(alpha = 0.04f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionDown -> {
                                    if (total > 0) selected = (selected + 1) % total
                                    true
                                }
                                Key.DirectionUp -> {
                                    if (total > 0) selected = (selected - 1 + total) % total
                                    true
                                }
                                Key.Enter, Key.NumPadEnter -> {
                                    if (total > 0) runIndex(selected)
                                    total > 0
                                }
                                Key.Escape -> {
                                    onDismiss()
                                    true
                                }
                                else -> false
                            }
                        } else false
                    }
            )

            Spacer(Modifier.height(8.dp))

            if (total == 0) {
                Text(
                    text = ds("palette.empty"),
                    color = RiPlayText.copy(alpha = 0.5f),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    if (searchLabel != null) {
                        item(key = "__search") {
                            PaletteRow(
                                label = searchLabel,
                                subtitle = ds("palette.search.subtitle"),
                                hint = "Enter",
                                icon = Icons.Filled.Search,
                                selected = selected == 0,
                                onClick = { runIndex(0) }
                            )
                        }
                    }
                    itemsIndexed(filtered, key = { _, c -> c.id }) { idx, command ->
                        val index = idx + if (searchLabel != null) 1 else 0
                        PaletteRow(
                            label = command.label,
                            subtitle = command.subtitle,
                            hint = command.hint,
                            icon = command.icon,
                            selected = selected == index,
                            onClick = { runIndex(index) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = ds("palette.footer"),
                color = RiPlayText.copy(alpha = 0.4f),
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun PaletteRow(
    label: String,
    subtitle: String?,
    hint: String?,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) RiPlayAccent.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) RiPlayAccent else RiPlayText.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = RiPlayText,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = RiPlayText.copy(alpha = 0.45f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = hint,
                color = RiPlayText.copy(alpha = 0.55f),
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(RiPlayText.copy(alpha = 0.08f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * CHEAT-SHEET delle scorciatoie (F1): elenco tasti + descrizione.
 */
@Composable
fun ShortcutsCheatSheetOverlay(onDismiss: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .width(540.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(RiPlaySurface)
                .border(1.dp, RiPlayAccent.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* assorbe i click interni */ }
                .padding(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = ds("shortcuts.title"),
                    color = RiPlayText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Esc",
                    color = RiPlayText.copy(alpha = 0.55f),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(RiPlayText.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                DesktopShortcutCatalog.rows.forEach { row ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = row.keys,
                            color = RiPlayAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(RiPlayAccent.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = ds(row.descriptionKey),
                            color = RiPlayText.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = ds("shortcuts.footer"),
                color = RiPlayText.copy(alpha = 0.45f),
                fontSize = 11.sp
            )
        }
    }
}
