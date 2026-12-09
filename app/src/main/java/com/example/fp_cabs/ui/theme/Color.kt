package com.example.fp_cabs.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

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

// Peta mini pada ilustrasi onboarding (RouteMap). Sama di tema terang & gelap karena
// ilustrasinya mengikuti Figma: latar hijau pucat, jalan putih, rute teal.
val MapIllustrationBackground = Color(0xFFE6EEEA)
val MapIllustrationStreet = Color(0xFFFFFFFF)
val MapIllustrationBlock = Color(0xFFCFE6D8)
val MapIllustrationRoute = Color(0xFF0D9488)

// ---- Palet ceria (hari & kategori tempat) ----
// Setiap keluarga warna punya pasangan untuk tema terang (aksen 700 di atas wadah 100) dan gelap
// (aksen 300 di atas wadah 950), supaya teks aksen tetap terbaca di atas wadahnya.
// Indigo sengaja tidak dipakai di sini karena khusus untuk AI (AiAccent).

/** Satu keluarga warna: [accent] untuk ikon/teks, [container] untuk latar badge/kartu. */
data class FunHue(val accent: Color, val container: Color)

val HueTealLight = FunHue(Color(0xFF0F766E), Color(0xFFCCFBF1))
val HueTealDark = FunHue(Color(0xFF5EEAD4), Color(0xFF042F2E))
val HueOrangeLight = FunHue(Color(0xFFC2410C), Color(0xFFFFEDD5))
val HueOrangeDark = FunHue(Color(0xFFFDBA74), Color(0xFF431407))
val HueAmberLight = FunHue(Color(0xFFB45309), Color(0xFFFEF3C7))
val HueAmberDark = FunHue(Color(0xFFFCD34D), Color(0xFF451A03))
val HueGreenLight = FunHue(Color(0xFF15803D), Color(0xFFDCFCE7))
val HueGreenDark = FunHue(Color(0xFF86EFAC), Color(0xFF052E16))
val HueVioletLight = FunHue(Color(0xFF6D28D9), Color(0xFFEDE9FE))
val HueVioletDark = FunHue(Color(0xFFC4B5FD), Color(0xFF2E1065))
val HuePinkLight = FunHue(Color(0xFFBE185D), Color(0xFFFCE7F3))
val HuePinkDark = FunHue(Color(0xFFF9A8D4), Color(0xFF500724))
val HueSkyLight = FunHue(Color(0xFF0369A1), Color(0xFFE0F2FE))
val HueSkyDark = FunHue(Color(0xFF7DD3FC), Color(0xFF082F49))
val HueSlateLight = FunHue(Color(0xFF334155), Color(0xFFE2E8F0))
val HueSlateDark = FunHue(Color(0xFFCBD5E1), Color(0xFF1E293B))
val HueZincLight = FunHue(Color(0xFF3F3F46), Color(0xFFE4E4E7))
val HueZincDark = FunHue(Color(0xFFD4D4D8), Color(0xFF27272A))

// Warna rute per hari di peta (sama di kedua tema karena dasar peta TomTom sudah menyesuaikan).
// Urutannya sama dengan keluarga warna hari di Palette.kt: teal, oranye, violet, pink, biru langit.
val MultiDayRouteColors = listOf(
    Color(0xFF0D9488), // Hari 1: Ocean Teal
    Color(0xFFEA580C), // Hari 2: Oranye
    Color(0xFF7C3AED), // Hari 3: Violet
    Color(0xFFDB2777), // Hari 4: Pink
    Color(0xFF0284C7)  // Hari 5+: Biru langit
)

/** Versi hex untuk style MapLibre; diturunkan dari [MultiDayRouteColors] supaya tidak bisa berbeda. */
val MultiDayRouteHex: List<String> = MultiDayRouteColors.map { color ->
    "#%06X".format(color.toArgb() and 0xFFFFFF)
}
