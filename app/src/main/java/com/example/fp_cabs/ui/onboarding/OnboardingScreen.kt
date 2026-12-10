package com.example.fp_cabs.ui.onboarding

import android.os.Build
import android.provider.Settings
import android.view.animation.OvershootInterpolator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.domain.PlaceCategory
import com.example.fp_cabs.ui.components.icon
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.MapIllustrationBackground
import com.example.fp_cabs.ui.theme.MapIllustrationBlock
import com.example.fp_cabs.ui.theme.MapIllustrationRoute
import com.example.fp_cabs.ui.theme.MapIllustrationStreet
import com.example.fp_cabs.ui.theme.categoryHue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.roundToInt

private data class OnboardingPage(
    val title: String,
    val illustration: @Composable () -> Unit
)

/**
 * Perkenalan singkat 4 halaman; hanya muncul sekali sebelum login pertama.
 * Halaman berpindah dengan digeser (tanpa tombol "Lanjut"). Semua yang berpindah (ilustrasi, judul,
 * titik indikator, latar gradasi, dan tombol "Mulai" di halaman terakhir) mengikuti posisi jari
 * secara kontinu, sehingga tidak ada yang tiba-tiba berganti di tengah geseran.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val welcomeTitleAlpha = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val pages = listOf(
        OnboardingPage("Halo, ini Cabs") { WelcomeIllustration(titleAlpha = welcomeTitleAlpha) },
        OnboardingPage("Ceritakan, Cabs yang menyusun") { ChatIllustration() },
        OnboardingPage("Dipandu sampai tujuan") { GuideIllustration() },
        OnboardingPage("Simpan kenangannya") { MemoriesIllustration() }
    )
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val haptics = LocalHapticFeedback.current
    val lastIndex = pages.lastIndex
    // Posisi geser kontinu, mis. 1,4 = 40% jalan dari halaman 2 ke halaman 3.
    val position = { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    // 0 → 1 selama menggeser dari halaman sebelum terakhir ke halaman terakhir.
    val finishReveal = { (position() - (lastIndex - 1)).coerceIn(0f, 1f) }
    val canFinish by remember { derivedStateOf { finishReveal() > 0.5f } }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    // Gradasi satu palet (teal): cahaya besar di atas dan cahaya kecil di bawah, bergeser pelan
    // berlawanan arah saat halaman digeser supaya latar terasa hidup tanpa ramai.
    val glowTop = MaterialTheme.colorScheme.primaryContainer
    val glowBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                val drift = if (reduceMotion) 0f else position() / lastIndex.coerceAtLeast(1)
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glowTop, glowTop.copy(alpha = 0f)),
                        center = Offset(size.width * (0.15f + 0.7f * drift), size.height * 0.3f),
                        radius = size.width * 1.05f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(glowBottom, glowBottom.copy(alpha = 0f)),
                        center = Offset(size.width * (0.95f - 0.6f * drift), size.height * 0.95f),
                        radius = size.width * 0.85f
                    )
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Baris atas setinggi 40 dp. "Lewati" tetap memakan tempat di halaman terakhir
        // supaya konten tidak bergeser.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            TextButton(
                onClick = onFinish,
                enabled = !canFinish,
                modifier = Modifier.graphicsLayer { alpha = 1f - finishReveal() }
            ) {
                Text(
                    "Lewati",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Ilustrasi digeser dengan parallax: bergerak lebih lambat dari jari dan sedikit mengecil.
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { index ->
            // Hanya dua boolean yang dibaca saat komposisi; posisi per frame dibaca di graphicsLayer,
            // jadi halaman tidak dikomposisi ulang di setiap frame geseran.
            // Mulai beranimasi begitu halaman mulai terlihat (±10%), jadi isinya masuk sambil digeser.
            val active by remember(index) { derivedStateOf { abs(position() - index) < 0.9f } }
            val keep by remember(index) { derivedStateOf { abs(position() - index) < 1f } }
            CompositionLocalProvider(LocalPageMotion provides PageMotion(active, keep, reduceMotion)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                        .graphicsLayer {
                            val offset = position() - index
                            val d = abs(offset).coerceIn(0f, 1f)
                            if (!reduceMotion) {
                                translationX = offset * size.width * 0.35f
                                val scale = 1f - 0.1f * d
                                scaleX = scale
                                scaleY = scale
                            }
                            alpha = 1f - 0.7f * d
                        },
                    contentAlignment = Alignment.Center
                ) {
                    pages[index].illustration()
                }
            }
        }

        PagerTitles(
            titles = pages.map { it.title },
            currentPage = pagerState.currentPage,
            position = position,
            animate = !reduceMotion,
            firstPageAlpha = { welcomeTitleAlpha.value.coerceIn(0f, 1f) },
            modifier = Modifier.padding(horizontal = 24.dp)
        )

        // "Mulai" hanya di halaman terakhir. Ruangnya membuka perlahan mengikuti geseran (bukan
        // muncul tiba-tiba), sehingga ilustrasi & judul ikut naik dengan mulus.
        val press = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clipToBounds()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val h = (placeable.height * finishReveal()).roundToInt()
                    // Tombol menempel ke bawah ruangnya, jadi tampak naik dari balik titik indikator.
                    layout(placeable.width, h) { placeable.place(0, h - placeable.height) }
                }
        ) {
            Button(
                interactionSource = press,
                onClick = { if (canFinish) onFinish() },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .padding(start = 24.dp, end = 24.dp, top = 28.dp)
                    .fillMaxWidth()
                    .height(52.dp)
                    .graphicsLayer {
                        val r = finishReveal()
                        alpha = r * r
                        val s = 0.94f + 0.06f * r
                        scaleX = s
                        scaleY = s
                    }
                    .pressScale(press)
                    // Selagi tersembunyi, tombol tidak dibacakan pembaca layar.
                    .then(if (canFinish) Modifier else Modifier.clearAndSetSemantics { })
            ) {
                Text("Mulai", style = MaterialTheme.typography.labelLarge)
            }
        }

        PagerDots(
            count = pages.size,
            position = position,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 48.dp, bottom = 104.dp)
        )
    }
}

// ---------- Gerak masuk per halaman ----------

/**
 * @param active halaman cukup terlihat, isinya boleh mulai beranimasi
 * @param keep halaman masih terlihat sebagian; animasi ditahan (tidak diulang dari 0)
 */
private data class PageMotion(val active: Boolean, val keep: Boolean, val reduceMotion: Boolean)

private val LocalPageMotion = staticCompositionLocalOf { PageMotion(active = true, keep = true, reduceMotion = true) }

/** Pegas lembut tanpa pantulan berlebih: dipakai sebagian besar elemen ilustrasi. */
private val EntranceSpring: AnimationSpec<Float> = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow)

/**
 * Progres 0→1 untuk satu elemen ilustrasi: berjalan setelah [delayMs] saat halamannya tiba, dan
 * kembali ke 0 setelah halamannya keluar layar supaya diputar lagi saat dikunjungi ulang.
 * Dibaca di dalam `graphicsLayer`/`drawBehind` supaya tidak memicu recomposition tiap frame.
 * Dengan "Hapus animasi" aktif, elemen langsung tampil penuh.
 */
@Composable
private fun entrance(delayMs: Long = 0L, spec: AnimationSpec<Float> = EntranceSpring): Animatable<Float, AnimationVector1D> {
    val motion = LocalPageMotion.current
    val progress = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(motion.active, motion.keep, motion.reduceMotion) {
        when {
            motion.reduceMotion -> progress.snapTo(1f)
            motion.active -> if (progress.targetValue < 1f) {
                delay(delayMs)
                progress.animateTo(1f, spec)
            }
            !motion.keep -> progress.snapTo(0f)
        }
    }
    return progress
}

private fun Animatable<Float, AnimationVector1D>.alphaValue(): Float = value.coerceIn(0f, 1f)

/**
 * Judul semua halaman ditumpuk; masing-masing memudar dan bergeser mengikuti posisi jari, jadi
 * judul lama keluar dan judul baru masuk bersamaan dengan ilustrasinya. Tinggi kotak = judul
 * terpanjang, sehingga tidak ada yang melompat.
 */
@Composable
private fun PagerTitles(
    titles: List<String>,
    currentPage: Int,
    position: () -> Float,
    animate: Boolean,
    firstPageAlpha: () -> Float = { 1f },
    modifier: Modifier = Modifier
) {
    val shift = with(LocalDensity.current) { 56.dp.toPx() }
    // Judul satu baris menempel ke bawah, dekat titik indikator.
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        titles.forEachIndexed { i, title ->
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val d = position() - i
                        val pageAlpha = (1f - abs(d) * 1.8f).coerceIn(0f, 1f)
                        alpha = if (i == 0) pageAlpha * firstPageAlpha() else pageAlpha
                        if (animate) translationX = -d * shift
                    }
                    // Hanya judul halaman aktif yang dibacakan pembaca layar.
                    .then(if (i == currentPage) Modifier.semantics { heading() } else Modifier.clearAndSetSemantics { })
            )
        }
    }
}

/** Titik indikator yang mengikuti posisi geser secara kontinu (titik aktif memanjang). */
@Composable
private fun PagerDots(count: Int, position: () -> Float, modifier: Modifier = Modifier) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = LocalCabsColors.current.outlineStrong
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Halaman ${position().roundToInt() + 1} dari $count"
        }
    ) {
        repeat(count) { i ->
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .layout { measurable, constraints ->
                        // 1 = tepat di halaman ini, 0 = satu halaman atau lebih jauh.
                        val closeness = 1f - abs(position() - i).coerceIn(0f, 1f)
                        val w = (8.dp + 16.dp * closeness).roundToPx()
                        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                        layout(w, placeable.height) { placeable.place(0, 0) }
                    }
                    .drawBehind {
                        val closeness = 1f - abs(position() - i).coerceIn(0f, 1f)
                        drawRoundRect(
                            color = lerp(inactive, active, closeness),
                            cornerRadius = CornerRadius(size.height / 2, size.height / 2)
                        )
                    }
            )
        }
    }
}

// ---------- Ilustrasi ----------

private val IllustrationWidth = 310.dp

/** Halaman pembuka: GIF logo Cabs berjalan dari kiri ke tengah, lalu judul muncul saat tiba di tengah. */
@Composable
private fun WelcomeIllustration(titleAlpha: Animatable<Float, AnimationVector1D>) {
    val context = LocalContext.current
    val motion = LocalPageMotion.current
    val walkIn = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }

    LaunchedEffect(motion.active, motion.keep, motion.reduceMotion) {
        when {
            motion.reduceMotion -> {
                walkIn.snapTo(1f)
                titleAlpha.snapTo(1f)
            }
            motion.active -> {
                if (walkIn.value < 1f) {
                    walkIn.animateTo(1f, tween(durationMillis = 1200, easing = FastOutSlowInEasing))
                }
                if (titleAlpha.value < 1f) {
                    titleAlpha.animateTo(1f, tween(durationMillis = 450, easing = FastOutSlowInEasing))
                }
            }
            !motion.keep -> {
                walkIn.snapTo(0f)
                titleAlpha.snapTo(0f)
            }
        }
    }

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

    val tint = MaterialTheme.colorScheme.onBackground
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

    val slideDistancePx = with(LocalDensity.current) { 280.dp.toPx() }

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(220.dp)) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data("file:///android_asset/cabs_logo.gif")
                .build(),
            imageLoader = gifImageLoader,
            contentDescription = "Logo Cabs",
            contentScale = ContentScale.Fit,
            colorFilter = logoColorFilter,
            modifier = Modifier
                .size(190.dp)
                .graphicsLayer {
                    translationX = -(1f - walkIn.value) * slideDistancePx
                }
        )
    }
}

/** Chat: pesan pengguna masuk dari kanan, balasan Cabs dari kiri, lalu chip destinasi bergulir masuk. */
@Composable
private fun ChatIllustration() {
    val cabsColors = LocalCabsColors.current
    val user = entrance(0L)
    val reply = entrance(320L)
    val chips = listOf(
        "08.00" to "Rawon Setan",
        "10.30" to "Lontong balap",
        "13.00" to "Pasar Atom"
    )
    val chipProgress = chips.indices.map { entrance(600L + it * 120L, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) }
    val slide = with(LocalDensity.current) { 56.dp.toPx() }

    Column(
        modifier = Modifier.width(IllustrationWidth),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 6.dp, bottomStart = 18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.End)
                .graphicsLayer {
                    alpha = user.alphaValue()
                    translationX = (1f - user.value) * slide
                }
        ) {
            Text(
                text = "Besok seharian di Surabaya, mau kulineran",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .widthIn(max = 224.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.graphicsLayer {
                alpha = reply.alphaValue()
                translationX = -(1f - reply.value) * slide
            }
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 242.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_spark),
                        contentDescription = null,
                        tint = cabsColors.aiAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cabs", style = MaterialTheme.typography.labelMedium, color = cabsColors.aiAccent)
                }
                Text(
                    text = "Siap! Ini 5 tempat legendaris, mulai sarapan jam 08.00.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Column(
            modifier = Modifier.padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chips.forEachIndexed { i, (time, name) ->
                val p = chipProgress[i]
                StopChip(
                    time = time,
                    name = name,
                    // "Bergulir": naik dari bawah sambil memutar sedikit lalu tegak dengan pegas.
                    modifier = Modifier.graphicsLayer {
                        alpha = p.alphaValue()
                        translationY = (1f - p.value) * slide
                        rotationZ = (1f - p.value) * -6f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                )
            }
        }
    }
}

@Composable
private fun StopChip(time: String, name: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(time, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Kartu mengambang (elevation level 1 di Figma: surface + outline + bayangan tipis). */
@Composable
private fun FloatingCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 4.dp,
        content = content
    )
}

/**
 * Peta mini (jalan, blok, rute tiga titik) dari ilustrasi Figma 310×160, digambar ulang supaya
 * garis rute bisa "tergambar" mengikuti [routeProgress] (0–1). Titik tempat muncul memantul saat
 * garis mencapainya. Tinggi lain (mis. 180) cukup meregangkan sumbu Y.
 */
@Composable
private fun RouteMap(routeProgress: () -> Float, modifier: Modifier = Modifier) {
    val overshoot = remember { OvershootInterpolator(2.5f) }
    Canvas(modifier = modifier.background(MapIllustrationBackground)) {
        val sx = size.width / 310f
        val sy = size.height / 160f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)

        // Jalan.
        listOf(
            Triple(p(0f, 48f), p(310f, 35.2f), 10f),
            Triple(p(0f, 118.4f), p(310f, 131.2f), 10f),
            Triple(p(74.4f, 0f), p(93f, 160f), 10f),
            Triple(p(223.2f, 0f), p(192.2f, 160f), 10f),
            Triple(p(0f, 83.2f), p(310f, 73.6f), 5f),
            Triple(p(148.8f, 0f), p(139.5f, 160f), 5f)
        ).forEach { (a, b, w) -> drawLine(MapIllustrationStreet, a, b, strokeWidth = w * sx) }
        // Blok bangunan.
        listOf(Pair(p(105.4f, 92.8f), p(167.4f, 112f)), Pair(p(235.6f, 48f), p(279f, 67.2f))).forEach { (tl, br) ->
            drawRoundRect(
                color = MapIllustrationBlock,
                topLeft = tl,
                size = Size(br.x - tl.x, br.y - tl.y),
                cornerRadius = CornerRadius(6f * sx)
            )
        }

        // Rute: dua kurva melewati tiga titik.
        val firstLeg = Path().apply {
            moveTo(p(37.2f, 134.4f).x, p(37.2f, 134.4f).y)
            val c1 = p(86.8f, 96f); val c2 = p(105.4f, 57.6f); val e = p(155f, 64f)
            cubicTo(c1.x, c1.y, c2.x, c2.y, e.x, e.y)
        }
        val route = Path().apply {
            val start = p(37.2f, 134.4f)
            moveTo(start.x, start.y)
            val a1 = p(86.8f, 96f); val a2 = p(105.4f, 57.6f); val a = p(155f, 64f)
            cubicTo(a1.x, a1.y, a2.x, a2.y, a.x, a.y)
            val b1 = p(204.6f, 70.4f); val b2 = p(229.4f, 35.2f); val b = p(266.6f, 28.8f)
            cubicTo(b1.x, b1.y, b2.x, b2.y, b.x, b.y)
        }
        val measure = PathMeasure()
        measure.setPath(firstLeg, false)
        val firstLength = measure.length
        measure.setPath(route, false)
        val total = measure.length

        val progress = routeProgress().coerceIn(0f, 1f)
        if (progress > 0f) {
            val drawn = Path()
            measure.getSegment(0f, total * progress, drawn, true)
            drawPath(drawn, MapIllustrationRoute, style = Stroke(width = 5f * sx, cap = StrokeCap.Round))
        }

        // Titik tempat: muncul saat garis rute sampai di sana.
        val stops = listOf(0f to p(37.2f, 134.4f), firstLength / total to p(155f, 64f), 1f to p(266.6f, 28.8f))
        if (progress > 0f) stops.forEach { (at, center) ->
            // Membesar selama 12% terakhir sebelum garis tiba (titik awal: 10% pertama).
            val reach = maxOf(at, 0.1f)
            val local = ((progress - reach) / 0.12f + 1f).coerceIn(0f, 1f)
            if (local > 0f) {
                val r = 10f * sx * overshoot.getInterpolation(local)
                drawCircle(MapIllustrationStreet, radius = r, center = center)
                drawCircle(MapIllustrationRoute, radius = r, center = center, style = Stroke(width = 3.5f * sx))
            }
        }
    }
}

/** Dipandu: rute tergambar di peta, lalu kartu panduan naik dengan pegas dan bilah progres terisi. */
@Composable
private fun GuideIllustration() {
    val route = entrance(150L, tween(1100, easing = FastOutSlowInEasing))
    val card = entrance(850L)
    val bar = entrance(1250L, tween(700, easing = FastOutSlowInEasing))
    val rise = with(LocalDensity.current) { 72.dp.toPx() }
    val barColor = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.width(IllustrationWidth).height(330.dp)) {
        RouteMap(
            routeProgress = { route.value },
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(MaterialTheme.shapes.large)
        )
        FloatingCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 130.dp)
                .graphicsLayer {
                    alpha = card.alphaValue()
                    translationY = (1f - card.value) * rise
                }
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nav_arrow),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .size(26.dp)
                                .graphicsLayer { rotationZ = 90f * card.value } // berputar ke kanan: "belok kanan"
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("450 m", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "belok kanan ke Rawon Setan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                        .drawBehind {
                            val w = size.width * 0.42f * bar.value.coerceIn(0f, 1f)
                            if (w > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    size = Size(w, size.height),
                                    cornerRadius = CornerRadius(size.height / 2, size.height / 2)
                                )
                            }
                        }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.small)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Sudah sampai", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Box(
                        modifier = Modifier
                            .border(1.dp, LocalCabsColors.current.outlineStrong, MaterialTheme.shapes.small)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Lewati", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

private data class MemoryCard(val category: PlaceCategory, val name: String, val day: String)

/** Kenangan: tiga kartu foto bertumpuk lalu menyebar seperti kipas, disusul label Album. */
@Composable
private fun MemoriesIllustration() {
    val cards = listOf(
        MemoryCard(PlaceCategory.NATURE, "Sunrise Bromo", "Hari 2"),
        MemoryCard(PlaceCategory.FOOD, "Rawon Setan", "Hari 1"),
        MemoryCard(PlaceCategory.CULTURE, "House of Sampoerna", "Hari 1")
    )
    val stack = entrance(0L)
    val spread = entrance(350L, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    val badge = entrance(900L)
    val density = LocalDensity.current
    val fanX = with(density) { 84.dp.toPx() }
    val fanY = with(density) { 22.dp.toPx() }
    val rise = with(density) { 48.dp.toPx() }

    Box(
        modifier = Modifier.width(IllustrationWidth).height(330.dp),
        contentAlignment = Alignment.Center
    ) {
        // Kartu samping digambar dulu supaya kartu tengah berada di atas.
        listOf(0, 2, 1).forEach { i ->
            val side = i - 1 // -1 kiri, 0 tengah, 1 kanan
            PhotoCard(
                card = cards[i],
                modifier = Modifier
                    .padding(bottom = 36.dp)
                    .graphicsLayer {
                        alpha = stack.alphaValue()
                        translationY = (1f - stack.value) * rise
                        if (side != 0) {
                            val s = spread.value
                            rotationZ = side * 12f * s
                            translationX = side * fanX * s
                            translationY += fanY * s
                            scaleX = 0.9f
                            scaleY = 0.9f
                        }
                    }
            )
        }
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    alpha = badge.alphaValue()
                    val s = 0.7f + 0.3f * badge.value
                    scaleX = s
                    scaleY = s
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Album · 12 foto",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

/** Kartu bergaya polaroid; "foto"-nya berupa ilustrasi kategori tempat. */
@Composable
private fun PhotoCard(card: MemoryCard, modifier: Modifier = Modifier) {
    val hue = categoryHue(card.category)
    Surface(
        modifier = modifier.width(150.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 6.dp
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Brush.verticalGradient(listOf(hue.container, hue.accent.copy(alpha = 0.35f)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = card.category.icon(card.name),
                    contentDescription = null,
                    tint = hue.accent,
                    modifier = Modifier.size(56.dp)
                )
            }
            Text(
                text = card.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(card.day, style = MaterialTheme.typography.labelSmall, color = LocalCabsColors.current.textMuted)
        }
    }
}
