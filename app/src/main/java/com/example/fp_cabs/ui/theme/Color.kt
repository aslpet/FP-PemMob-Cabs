package com.example.fp_cabs.ui.theme

import androidx.compose.ui.graphics.Color

// Light Mode Tokens (Clean Mono & Ocean Teal)
val LightBackground = Color(0xFFFAFAFA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF4F4F5)
val LightOutline = Color(0xFFE4E4E7)
val LightOutlineStrong = Color(0xFFD4D4D8)
val LightTextPrimary = Color(0xFF18181B)
val LightTextSecondary = Color(0xFF52525B)
val LightTextMuted = Color(0xFF71717A)

val LightPrimary = Color(0xFF0F766E)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFCCFBF1)
val LightOnPrimaryContainer = Color(0xFF115E59)

val LightAiAccent = Color(0xFF4F46E5)
val LightAiContainer = Color(0xFFEEF2FF)
val LightOnAiContainer = Color(0xFF3730A3)

val LightSuccess = Color(0xFF10B981)
val LightSuccessContainer = Color(0xFFD1FAE5)
val LightWarning = Color(0xFFF59E0B)
val LightWarningContainer = Color(0xFFFEF3C7)
val LightError = Color(0xFFEF4444)
val LightErrorContainer = Color(0xFFFEE2E2)

// Dark Mode Tokens (Clean Mono & Ocean Teal)
val DarkBackground = Color(0xFF09090B)
val DarkSurface = Color(0xFF18181B)
val DarkSurfaceVariant = Color(0xFF27272A)
val DarkOutline = Color(0xFF27272A)
val DarkOutlineStrong = Color(0xFF3F3F46)
val DarkTextPrimary = Color(0xFFFAFAFA)
val DarkTextSecondary = Color(0xFFA1A1AA)
val DarkTextMuted = Color(0xFF71717A)

val DarkPrimary = Color(0xFF2DD4BF)
val DarkOnPrimary = Color(0xFF042F2E)
val DarkPrimaryContainer = Color(0xFF115E59)
val DarkOnPrimaryContainer = Color(0xFFCCFBF1)

val DarkAiAccent = Color(0xFF818CF8)
val DarkAiContainer = Color(0xFF1E1B4B)
val DarkOnAiContainer = Color(0xFFC7D2FE)

val DarkSuccess = Color(0xFF34D399)
val DarkSuccessContainer = Color(0xFF064E3B)
val DarkWarning = Color(0xFFFBBF24)
val DarkWarningContainer = Color(0xFF451A03)
val DarkError = Color(0xFFF87171)
val DarkErrorContainer = Color(0xFF450A0A)

// Scrim di belakang dialog & overlay (Figma Foundations: hitam 45%). Sama di kedua tema.
val Scrim = Color(0x73000000)

// Latar peta pada ilustrasi statis (onboarding). Sama di tema terang & gelap karena
// jalan & rute di vector-nya berwarna tetap (putih/teal), mengikuti Figma.
val MapIllustrationBackground = Color(0xFFE6EEEA)

// Multi-day Map Route Colors (DESIGN.md 2.2)
val MultiDayRouteColors = listOf(
    Color(0xFF0D9488), // Day 1: Ocean Teal
    Color(0xFF4F46E5), // Day 2: Soft Indigo
    Color(0xFFD97706), // Day 3: Warm Amber
    Color(0xFFE11D48), // Day 4: Coral Rose
    Color(0xFF059669)  // Day 5+: Emerald
)

val MultiDayRouteHex = listOf(
    "#0D9488",
    "#4F46E5",
    "#D97706",
    "#E11D48",
    "#059669"
)
