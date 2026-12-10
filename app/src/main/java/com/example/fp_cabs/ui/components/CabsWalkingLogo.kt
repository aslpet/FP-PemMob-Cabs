package com.example.fp_cabs.ui.components

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.fp_cabs.R

/** Lama satu putaran langkah di cabs_logo.gif. */
const val WALK_CYCLE_MS = 960L

/** Tinggi sosok logo dibanding tinggi kanvas GIF (344 dari 480 px). */
private const val LOGO_HEIGHT_FRACTION = 0.718f

/** Perbandingan lebar dan tinggi ic_cabs_logo. */
private const val LOGO_ASPECT = 143f / 180f

/**
 * Logo Cabs yang sedang berjalan (GIF). Frame pertamanya sama dengan logo diam, jadi logo diam
 * ditampilkan dulu sampai GIF siap. Warnanya mengikuti tema.
 *
 * @param playing false = logo diam saja (mis. animasi sistem dimatikan).
 * @param onReady dipanggil saat GIF mulai tampil.
 */
@Composable
fun CabsWalkingLogo(modifier: Modifier = Modifier, playing: Boolean = true, onReady: () -> Unit = {}) {
    val context = LocalContext.current
    var gifReady by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.onBackground

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (!gifReady || !playing) {
            Image(
                painter = painterResource(R.drawable.ic_cabs_logo),
                contentDescription = "Logo Cabs",
                colorFilter = ColorFilter.tint(tint),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxHeight(LOGO_HEIGHT_FRACTION).aspectRatio(LOGO_ASPECT)
            )
        }
        if (playing) {
            val gifImageLoader = remember(context) {
                ImageLoader.Builder(context)
                    .components {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            add(ImageDecoderDecoder.Factory())
                        } else {
                            add(GifDecoder.Factory())
                        }
                    }
                    .build()
            }
            // GIF-nya hitam di atas putih: gelapnya piksel dijadikan opasitas, warnanya dari tema.
            val logoColorFilter = remember(tint) {
                ColorFilter.colorMatrix(
                    ColorMatrix(
                        floatArrayOf(
                            0f, 0f, 0f, 0f, tint.red * 255f,
                            0f, 0f, 0f, 0f, tint.green * 255f,
                            0f, 0f, 0f, 0f, tint.blue * 255f,
                            -0.354f, -0.695f, -0.131f, 0f, 286f
                        )
                    )
                )
            }
            AsyncImage(
                model = remember(context) {
                    ImageRequest.Builder(context).data("file:///android_asset/cabs_logo.gif").build()
                },
                imageLoader = gifImageLoader,
                contentDescription = if (gifReady) "Logo Cabs" else null,
                contentScale = ContentScale.Fit,
                colorFilter = logoColorFilter,
                onSuccess = {
                    gifReady = true
                    onReady()
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
