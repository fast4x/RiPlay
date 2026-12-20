package it.fast4x.riplay.ui.components.navigation.header

import android.content.Context
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.utils.colorPalette

@Composable
fun ModernTopAppBar(
    modifier: Modifier = Modifier,
    navController: NavController,
    backButton: @Composable () -> Unit = {},
    context: Context,
) {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

    var isVisible by remember { mutableStateOf(false) }

    val offsetY by animateIntAsState(
        targetValue = if (isVisible) 0 else -300,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "offsetY"
    )

    val alpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "alpha"
    )

    LaunchedEffect(Unit) {
        isVisible = true
    }

    val insetsPadding = if (appSettings.isEnabledFullScreen) TopAppBarDefaults.windowInsets
        .only(WindowInsetsSides.Horizontal).asPaddingValues()
    else TopAppBarDefaults.windowInsets.asPaddingValues()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(0, offsetY) }
            .alpha(alpha),
        color = Color.Transparent,
        shadowElevation = 0.dp
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth() // Cambiato da fillMaxSize per gestire l'altezza dinamica
                .background(colorPalette().background0)
                .padding(insetsPadding) // Il padding ora spinge il contenuto verso il basso correttamente
        ) {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {

                backButton()

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    AppTitle(navController, context)
                }

                Spacer(modifier = Modifier.width(8.dp))

                ActionBar(navController)
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colorPalette().text.copy(alpha = 0.08f)),
            )
        }
    }
}

