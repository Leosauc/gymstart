package com.example.gymstart.core.ui.theme

import androidx.compose.material3.darkColorScheme

import androidx.compose.material3.lightColorScheme

import androidx.compose.ui.graphics.Color

val BrandOrange = Color(0xFFFF6B1A)
val BrandCharcoal = Color(0xFF2E3440)
val BrandYellow = Color(0xFFFFC233)

internal val GymLightColors = lightColorScheme(
    primary = Color(0xFFC2410C),
    onPrimary = Color (0xFFFFFFFF),
    primaryContainer = Color (0xFFFFDBCB),
    onPrimaryContainer = Color (0xFF3A1400),

    secondary = BrandCharcoal,
    onSecondary = Color (0xFFFFFFFF),
    secondaryContainer = Color (0xFFDDE2EC),
    onSecondaryContainer = Color (0xFF171C26),

    tertiary = Color (0xFF8A5A00),
    onTertiary = Color (0xFFFFFFFF),
    tertiaryContainer = Color (0xFFFFDEA6),
    onTertiaryContainer = Color (0xFF2B1A00),

    background = Color (0xFFFFF8F4),
    onBackground = Color(0xFF1F1B18),
    surface = Color(0xFFFFF8F4),
    onSurface = Color(0xFF1F1B18),
    surfaceVariant = Color(0xFFF3DED4),
    onSurfaceVariant = Color(0xFF53443C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF1EA),
    surfaceContainer = Color(0xFFFBEBE3),
    surfaceContainerHigh = Color(0xFFF5E5DD),
    surfaceContainerHighest = Color(0xFFEFE0D8),
    outline = Color(0xFF85736A),
    outlineVariant = Color(0xFFD8C2B8),
)
internal val GymDarkColors = darkColorScheme(
    primary = Color(0xFFFF8A4C),
    onPrimary = Color(0xFF3A1400),
    primaryContainer = Color(0xFF8C2F05),
    onPrimaryContainer = Color(0xFFFFDBCB),

    secondary = Color(0xFFC1C7D3),
    onSecondary = Color(0xFF2B313C),
    secondaryContainer = Color(0xFF414754),
    onSecondaryContainer = Color(0xFFDDE2EC),

    tertiary = BrandYellow,
    onTertiary = Color(0xFF452B00),
    tertiaryContainer = Color(0xFF634000),
    onTertiaryContainer = Color(0xFFFFDEA6),

    background = Color(0xFF14161A),
    onBackground = Color(0xFFE6E1DD),
    surface = Color(0xFF14161A),
    onSurface = Color(0xFFE6E1DD),
    surfaceVariant = Color(0xFF2A2D33),
    onSurfaceVariant = Color(0xFFC5C6CF),
    surfaceContainerLowest = Color(0xFF0F1114),
    surfaceContainerLow = Color(0xFF1A1D22),
    surfaceContainer = Color(0xFF1E2126),
    surfaceContainerHigh = Color(0xFF282B31),
    surfaceContainerHighest = Color(0xFF33363C),
    outline = Color(0xFF8F9099),
    outlineVariant = Color(0xFF44474F),
)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)