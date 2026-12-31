package it.fast4x.riplay.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.fast4x.riplay.i18n.ds
import it.fast4x.riplay.ui.theme.RiPlaySurface
import it.fast4x.riplay.ui.theme.RiPlayText
import it.fast4x.riplay.utils.DesktopOnboarding
import it.fast4x.riplay.utils.DesktopUpdateChecker
import org.jetbrains.compose.resources.painterResource
import riplay.composeapp.generated.resources.Res
import riplay.composeapp.generated.resources.app_icon

/**
 * ONBOARDING del primo avvio desktop (equivalente desktop di welcome/
 * onboarding Android): overlay a due passi sopra la UI.
 *
 *  - Passo 1: benvenuto, logo, versione e punti di forza;
 *  - Passo 2: scelte rapide (accedi a YouTube Music, importa la musica
 *    locale, scegli tema e aspetto) + "Inizia subito".
 *
 * Ogni scelta chiude il wizard (DesktopOnboarding.complete) e porta alla
 * sezione corrispondente.
 */
@Composable
fun DesktopOnboardingOverlay(
    onGoToAccounts: () -> Unit,
    onGoToLocal: () -> Unit,
    onGoToAppearance: () -> Unit
) {
    var step by remember { mutableStateOf(0) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { /* scrim: assorbe i click, non chiude */ }
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(RiPlaySurface)
                .border(1.dp, RiPlayAccent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(26.dp)
        ) {
            if (step == 0) {
                OnboardingWelcome(onStart = { step = 1 })
            } else {
                OnboardingSetup(
                    onBack = { step = 0 },
                    onGoToAccounts = {
                        DesktopOnboarding.complete()
                        onGoToAccounts()
                    },
                    onGoToLocal = {
                        DesktopOnboarding.complete()
                        onGoToLocal()
                    },
                    onGoToAppearance = {
                        DesktopOnboarding.complete()
                        onGoToAppearance()
                    },
                    onSkip = { DesktopOnboarding.complete() }
                )
            }
        }
    }
}

@Composable
private fun OnboardingWelcome(onStart: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Image(
            painter = painterResource(Res.drawable.app_icon),
            contentDescription = "RiPlay",
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(text = "RiPlay", color = RiPlayText, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            text = ds("onboarding.tagline", "version" to DesktopUpdateChecker.localVersion),
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(18.dp))
        OnboardingFeature(Icons.Filled.Search, ds("onboarding.feature.online"))
        OnboardingFeature(Icons.Filled.QueueMusic, ds("onboarding.feature.queue"))
        OnboardingFeature(Icons.Filled.Lyrics, ds("onboarding.feature.lyrics"))
        OnboardingFeature(Icons.Filled.Folder, ds("onboarding.feature.local"))
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(RiPlayAccent)
                    .desktopListItemHover(
                        shape = RoundedCornerShape(14.dp),
                        hoverColor = Color.White.copy(alpha = 0.16f),
                        hoverScale = 1.03f
                    )
                    .clickable(onClick = onStart)
                    .padding(horizontal = 22.dp, vertical = 10.dp)
            ) {
                Text(
                    text = ds("onboarding.start"),
                    color = Color.Black,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OnboardingFeature(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RiPlayAccent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(text = text, color = RiPlayText.copy(alpha = 0.85f), fontSize = 13.sp)
    }
}

@Composable
private fun OnboardingSetup(
    onBack: () -> Unit,
    onGoToAccounts: () -> Unit,
    onGoToLocal: () -> Unit,
    onGoToAppearance: () -> Unit,
    onSkip: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = ds("onboarding.setup.title"),
            color = RiPlayText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = ds("onboarding.setup.desc"),
            color = RiPlayText.copy(alpha = 0.55f),
            fontSize = 13.sp,
            lineHeight = 18.sp
        )
        Spacer(Modifier.height(16.dp))
        OnboardingChoice(
            icon = Icons.Filled.AccountCircle,
            title = ds("onboarding.setup.accounts.title"),
            desc = ds("onboarding.setup.accounts.desc"),
            onClick = onGoToAccounts
        )
        Spacer(Modifier.height(8.dp))
        OnboardingChoice(
            icon = Icons.Filled.Folder,
            title = ds("onboarding.setup.local.title"),
            desc = ds("onboarding.setup.local.desc"),
            onClick = onGoToLocal
        )
        Spacer(Modifier.height(8.dp))
        OnboardingChoice(
            icon = Icons.Filled.Palette,
            title = ds("onboarding.setup.appearance.title"),
            desc = ds("onboarding.setup.appearance.desc"),
            onClick = onGoToAppearance
        )
        Spacer(Modifier.height(14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            DesktopTextButton(onClick = onBack) {
                Text(ds("common.back"), color = RiPlayText.copy(alpha = 0.65f))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(RiPlayAccent.copy(alpha = 0.16f))
                    .desktopListItemHover(
                        shape = RoundedCornerShape(14.dp),
                        hoverColor = RiPlayAccent.copy(alpha = 0.16f),
                        hoverScale = 1.03f
                    )
                    .clickable(onClick = onSkip)
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Text(
                    text = ds("onboarding.skip"),
                    color = RiPlayAccent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun OnboardingChoice(
    icon: ImageVector,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RiPlayText.copy(alpha = 0.06f))
            .border(1.dp, RiPlayText.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
            .desktopListItemHover(
                shape = RoundedCornerShape(14.dp),
                hoverColor = RiPlayText.copy(alpha = 0.08f),
                hoverScale = 1.02f
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RiPlayAccent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = RiPlayText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = desc, color = RiPlayText.copy(alpha = 0.55f), fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}