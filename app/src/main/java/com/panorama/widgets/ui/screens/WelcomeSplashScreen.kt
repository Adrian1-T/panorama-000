package com.panorama.widgets.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.panorama.widgets.data.AppSettings
import com.panorama.widgets.ui.components.FallingBlossomPetals
import com.panorama.widgets.ui.components.PanOramaWordmark
import com.panorama.widgets.ui.components.PurpleCherryTree
import com.panorama.widgets.ui.components.SakuraMark
import kotlinx.coroutines.delay

@Composable
fun WelcomeSplashScreen(
    appSettings: AppSettings,
    onEnterApp: () -> Unit
) {
    var showLogo by remember { mutableStateOf(false) }
    var fadeOutLogo by remember { mutableStateOf(false) }
    var showEntryCard by remember { mutableStateOf(false) }

    val colors = MaterialTheme.colorScheme
    val isDark = appSettings.themeMode.resolvedIsDark(isSystemInDarkTheme())

    LaunchedEffect(Unit) {
        delay(150)
        showLogo = true
        delay(2200)
        fadeOutLogo = true
        delay(650)
        showEntryCard = true
    }

    val logoAlpha by animateFloatAsState(
        targetValue = when {
            fadeOutLogo -> 0f
            showLogo -> 1f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "logoAlpha"
    )

    val logoScale by animateFloatAsState(
        targetValue = if (showLogo && !fadeOutLogo) 1f else if (fadeOutLogo) 0.94f else 0.90f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "logoScale"
    )

    val bgBottom = lerp(colors.background, colors.primary, if (isDark) 0.16f else 0.14f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.background,
                        lerp(colors.background, colors.primary, 0.06f),
                        bgBottom
                    )
                )
            )
    ) {
        // Árbol de cerezo y pétalos reflejando el tema y color principal elegidos en la app
        if (appSettings.showSplashCherry) {
            PurpleCherryTree(accentColor = colors.primary, isDark = isDark, alpha = 0.95f)
            FallingBlossomPetals(accentColor = colors.primary, isDark = isDark, petalCount = 26, alpha = 0.95f)
        }

        if (!showEntryCard) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .alpha(logoAlpha)
                    .scale(logoScale),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SakuraMark(
                    accentColor = colors.primary,
                    isDark = isDark,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                PanOramaWordmark(fontSize = 48.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.45f))
                    )
                    Text(
                        text = "WIDGETS A TU MANERA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.4.sp,
                        color = colors.onSurfaceVariant
                    )
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.45f))
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showEntryCard,
            enter = fadeIn(tween(600)) + scaleIn(initialScale = 0.94f, animationSpec = tween(600)),
            exit = fadeOut(tween(300)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 28.dp)
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 340.dp),
                shape = RoundedCornerShape(30.dp),
                color = colors.surface.copy(alpha = if (isDark) 0.92f else 0.92f),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SakuraMark(
                        accentColor = colors.primary,
                        isDark = isDark,
                        modifier = Modifier.size(40.dp)
                    )

                    PanOramaWordmark(
                        fontSize = 30.sp,
                        baseColor = colors.onSurface
                    )

                    Text(
                        text = "Bienvenido",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = onEnterApp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        )
                    ) {
                        Text(
                            text = "Entrar",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }
    }
}
