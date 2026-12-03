package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val RsgShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun createColorScheme(palette: RsgThemePalette): ColorScheme {
    if (palette.isLogoWallpaper) {
        return lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD1FAE5),
            onPrimaryContainer = Color(0xFF044D22),
            secondary = palette.secondary,
            onSecondary = Color(0xFF0A0B0E),
            secondaryContainer = Color(0xFFFEF3C7),
            onSecondaryContainer = Color(0xFF78350F),
            tertiary = RsgStaticColors.EmeraldGlow,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFA7F3D0),
            onTertiaryContainer = Color(0xFF064E3B),
            background = palette.bgDeep,
            onBackground = palette.textPrimary,
            surface = Color(0xFFFFFFFF),
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            error = RsgStaticColors.RoseGlow,
            onError = Color.White,
            outline = palette.borderSubtle
        )
    }

    return darkColorScheme(
        primary = RsgStaticColors.GoldPrimary,
        onPrimary = Color(0xFF0A0B0E),
        primaryContainer = RsgStaticColors.GoldDeep,
        onPrimaryContainer = RsgStaticColors.GoldSoft,
        secondary = RsgStaticColors.CyanGlow,
        onSecondary = Color(0xFF051923),
        secondaryContainer = RsgStaticColors.CyanDeep,
        onSecondaryContainer = Color.White,
        tertiary = RsgStaticColors.EmeraldGlow,
        onTertiary = Color(0xFF042F2E),
        tertiaryContainer = RsgStaticColors.EmeraldDeep,
        onTertiaryContainer = Color.White,
        background = palette.bgDeep,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        error = RsgStaticColors.RoseGlow,
        onError = Color.White,
        outline = palette.borderSubtle
    )
}

@Composable
fun MyApplicationTheme(
    theme: RsgAppTheme = RsgAppTheme.BLACK_VOID,
    content: @Composable () -> Unit
) {
    val palette = theme.palette
    val colorScheme = createColorScheme(palette)

    CompositionLocalProvider(
        LocalRsgTheme provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = RsgShapes,
            content = content
        )
    }
}
