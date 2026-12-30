package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemePreference

private val NightColorScheme = darkColorScheme(
    primary = PitchEmerald,
    onPrimary = Color(0xFF022C22),
    primaryContainer = PitchEmeraldDim,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = BroadcastGold,
    onSecondary = Color(0xFF2B1800),
    secondaryContainer = BroadcastGoldContainer,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = BoundaryCyan,
    onTertiary = Color(0xFF042F3A),
    tertiaryContainer = BoundaryCyanContainer,
    onTertiaryContainer = Color(0xFFA5F3FC),
    error = SeamCrimson,
    onError = Color(0xFFFFFFFF),
    errorContainer = SeamCrimsonContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = NightCanvas,
    onBackground = NightOnSurface,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurfaceHigh,
    onSurfaceVariant = NightOnSurfaceMuted,
    surfaceContainerLowest = Color(0xFF060B0E),
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceHigh,
    surfaceContainerHigh = NightSurfaceHighest,
    surfaceContainerHighest = Color(0xFF283B4A),
    outline = NightOutline,
    outlineVariant = NightOutlineSoft
)

private val DayColorScheme = lightColorScheme(
    primary = DayEmerald,
    onPrimary = Color.White,
    primaryContainer = DayEmeraldContainer,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = DayGold,
    onSecondary = Color.White,
    secondaryContainer = DayGoldContainer,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = DayCyan,
    onTertiary = Color.White,
    tertiaryContainer = DayCyanContainer,
    onTertiaryContainer = Color(0xFF164E63),
    error = DayCrimson,
    onError = Color.White,
    errorContainer = DayCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = DayCanvas,
    onBackground = DayOnSurface,
    surface = DaySurface,
    onSurface = DayOnSurface,
    surfaceVariant = DaySurfaceHigh,
    onSurfaceVariant = DayOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FBFA),
    surfaceContainer = DaySurfaceHigh,
    surfaceContainerHigh = DaySurfaceHighest,
    surfaceContainerHighest = Color(0xFFCADAD1),
    outline = DayOutline,
    outlineVariant = Color(0xFFD5E1DA)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CreaseLiveTheme(
    themePreference: ThemePreference = ThemePreference.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            if (activity != null) {
                val controller = WindowCompat.getInsetsController(activity.window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (useDark) NightColorScheme else DayColorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
