package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object RsgStaticColors {
    val GoldPrimary = Color(0xFFFFD700)
    val GoldWarm = Color(0xFFF59E0B)
    val GoldDeep = Color(0xFFB45309)
    val GoldSoft = Color(0xFFFFF3B0)

    val EmeraldGlow = Color(0xFF10B981)
    val EmeraldDeep = Color(0xFF047857)
    val CyanGlow = Color(0xFF06B6D4)
    val CyanDeep = Color(0xFF0E7490)
    val RoseGlow = Color(0xFFF43F5E)
    val RoseDeep = Color(0xFFBE123C)
    val VioletGlow = Color(0xFF8B5CF6)
    val VioletDeep = Color(0xFF5B21B6)
    val SkyGlow = Color(0xFF3B82F6)
    val SkyDeep = Color(0xFF1D4ED8)
    val CoralGlow = Color(0xFFFB923C)
    val CoralDeep = Color(0xFFC2410C)
    val TealGlow = Color(0xFF14B8A6)
    val IndigoGlow = Color(0xFF6366F1)
}

// Theme-Aware Card & Surface Colors (Deep Black for standard themes, Crisp White for RSG Logo Theme)
val RsgSurfaceCard: Color
    @Composable
    get() = LocalRsgTheme.current.surfaceCard

val RsgSurfaceElevated: Color
    @Composable
    get() = LocalRsgTheme.current.surfaceElevated

val RsgSurfaceGlass: Color
    @Composable
    get() = LocalRsgTheme.current.surfaceGlass

// Royal Gold Accents (Deep rich amber/forest on RSG Logo Theme for sharp legibility)
val RsgGoldPrimary: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF92400E) else RsgStaticColors.GoldPrimary

val RsgGoldWarm: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF9A3412) else RsgStaticColors.GoldWarm

val RsgGoldDeep: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF78350F) else RsgStaticColors.GoldDeep

val RsgGoldSoft: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF054D22) else RsgStaticColors.GoldSoft

// Colorful 3D Glowing Accents (Automatically deepened on RSG Logo Theme so every text pops crisply)
val RsgEmeraldGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF046C34) else RsgStaticColors.EmeraldGlow

val RsgEmeraldDeep: Color
    @Composable
    get() = RsgStaticColors.EmeraldDeep

val RsgCyanGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF0E7490) else RsgStaticColors.CyanGlow

val RsgCyanDeep: Color
    @Composable
    get() = RsgStaticColors.CyanDeep

val RsgRoseGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFFBE123C) else RsgStaticColors.RoseGlow

val RsgRoseDeep: Color
    @Composable
    get() = RsgStaticColors.RoseDeep

val RsgVioletGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF5B21B6) else RsgStaticColors.VioletGlow

val RsgVioletDeep: Color
    @Composable
    get() = RsgStaticColors.VioletDeep

val RsgSkyGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF1D4ED8) else RsgStaticColors.SkyGlow

val RsgSkyDeep: Color
    @Composable
    get() = RsgStaticColors.SkyDeep

val RsgCoralGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFFC2410C) else RsgStaticColors.CoralGlow

val RsgCoralDeep: Color
    @Composable
    get() = RsgStaticColors.CoralDeep

val RsgTealGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF0F766E) else RsgStaticColors.TealGlow

val RsgIndigoGlow: Color
    @Composable
    get() = if (LocalRsgTheme.current.isLogoWallpaper) Color(0xFF3730A3) else RsgStaticColors.IndigoGlow

// High-Contrast Clear Text & Content Hierarchy
val RsgTextPrimary: Color
    @Composable
    get() = LocalRsgTheme.current.textPrimary

val RsgTextSecondary: Color
    @Composable
    get() = LocalRsgTheme.current.textSecondary

val RsgTextMuted: Color
    @Composable
    get() = LocalRsgTheme.current.textMuted

val RsgBorderSubtle: Color
    @Composable
    get() = LocalRsgTheme.current.borderSubtle

// Dynamic Theme-Aware Screen Wallpaper Background Behind Cards
val RsgBgDeep: Color
    @Composable
    get() = LocalRsgTheme.current.bgDeep

val RsgBgPrimary: Color
    @Composable
    get() = LocalRsgTheme.current.bgPrimary
