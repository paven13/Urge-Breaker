package com.urgebreaker.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val WellnessColorScheme = lightColorScheme(
    primary = ForestGreenPrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = SurfacePastelSage,
    onPrimaryContainer = ForestGreenPrimary,
    secondary = SageGreen,
    onSecondary = SurfaceWhite,
    secondaryContainer = SageGreenPill,
    onSecondaryContainer = ForestGreenPrimary,
    background = WarmIvory,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfacePastelSage,
    onSurfaceVariant = TextSecondary,
    outline = CardStroke,
    outlineVariant = CardStrokeLight
)

@Composable
fun UrgeBreakerTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = WarmIvory.toArgb()
            window.navigationBarColor = WarmIvory.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = true
                isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = WellnessColorScheme,
        typography = Typography,
        content = content
    )
}
