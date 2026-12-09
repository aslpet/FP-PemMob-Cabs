package com.example.fp_cabs.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import com.example.fp_cabs.domain.PlaceCategory

// Akses palet ceria yang sudah menyesuaikan tema terang/gelap.
// Contoh: val hue = dayHue(stop.dayNumber); Text(color = hue.accent, modifier = Modifier.background(hue.container))

private val DayHuesLight = listOf(HueTealLight, HueOrangeLight, HueVioletLight, HuePinkLight, HueSkyLight)
private val DayHuesDark = listOf(HueTealDark, HueOrangeDark, HueVioletDark, HuePinkDark, HueSkyDark)

/** Warna untuk hari ke-[dayNumber] (mulai 1); hari ke-6 dst. memakai warna hari ke-5, sama seperti rute di peta. */
@Composable
@ReadOnlyComposable
fun dayHue(dayNumber: Int): FunHue {
    val hues = if (LocalIsDarkTheme.current) DayHuesDark else DayHuesLight
    return hues[(dayNumber - 1).coerceIn(0, hues.lastIndex)]
}

/** Warna untuk kelompok kategori tempat. */
@Composable
@ReadOnlyComposable
fun categoryHue(category: PlaceCategory): FunHue {
    val dark = LocalIsDarkTheme.current
    return when (category) {
        PlaceCategory.FOOD -> if (dark) HueOrangeDark else HueOrangeLight
        PlaceCategory.CAFE -> if (dark) HueAmberDark else HueAmberLight
        PlaceCategory.NATURE -> if (dark) HueGreenDark else HueGreenLight
        PlaceCategory.CULTURE -> if (dark) HueVioletDark else HueVioletLight
        PlaceCategory.SHOPPING -> if (dark) HuePinkDark else HuePinkLight
        PlaceCategory.ENTERTAINMENT -> if (dark) HueSkyDark else HueSkyLight
        PlaceCategory.LODGING -> if (dark) HueSlateDark else HueSlateLight
        PlaceCategory.TRANSPORT -> if (dark) HueZincDark else HueZincLight
        PlaceCategory.ATTRACTION -> if (dark) HueTealDark else HueTealLight
    }
}
