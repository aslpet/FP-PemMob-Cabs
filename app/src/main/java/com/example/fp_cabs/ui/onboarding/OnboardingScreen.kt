package com.example.fp_cabs.ui.onboarding

import com.example.fp_cabs.ui.components.pressScale
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.R
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.MapIllustrationBackground
import kotlinx.coroutines.launch
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.roundToInt

private data class OnboardingPage(
    val title: String,
    val body: String,
    val illustration: @Composable () -> Unit
)

/**
 * Perkenalan singkat 4 halaman; hanya muncul sekali sebelum login pertama.
 * Pola carousel: ilustrasi digeser dengan parallax, titik indikator mengikuti jari secara kontinu,
 * judul & isi muncul bergiliran dengan pegas, dan tombol "Lanjut" berubah menjadi "Mulai".
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = listOf(
        OnboardingPage(
            title = "Halo, ini Cabs",
            body = "Teman jalan-jalanmu: rencanakan lewat chat, lalu dipandu sampai tujuan.",
            illustration = { WelcomeIllustration() }
        ),
        OnboardingPage(
            title = "Ceritakan, Cabs yang menyusun",
            body = "Bilang saja mau ke mana dan ngapain. AI Cabs menyusun jadwal lengkap, dari tempat makan sampai jam berangkat.",
            illustration = { ChatIllustration() }
        ),
        OnboardingPage(
            title = "Rute rapi dalam satu layar",
            body = "Lihat urutan tempat, jarak, dan perkiraan biaya. Ubah sesukamu sebelum berangkat.",
            illustration = { RouteIllustration() }
        ),
        OnboardingPage(
            title = "Dipandu sampai tujuan",
            body = "Arah dan jarak ke tempat berikutnya selalu terlihat. Foto di tiap tempat masuk ke album perjalananmu.",
            illustration = { GuideIllustration() }
        )
    )
    val context = LocalContext.current
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    // Halaman yang sedang "dipegang" jari, dipakai teks & tombol supaya berganti saat geser melewati setengah.
    val page = pagerState.currentPage
    val isLast = page == pages.lastIndex

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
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
            val skipAlpha by animateFloatAsState(if (isLast) 0f else 1f, tween(200), label = "skip_alpha")
            TextButton(
                onClick = onFinish,
                enabled = !isLast,
                modifier = Modifier.alpha(skipAlpha)
            ) {
                Text(
                    "Lewati",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Hanya ilustrasi yang digeser (dengan parallax); teks & dots di bawah ikut halaman aktif.
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { index ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .graphicsLayer {
                        val offset = (pagerState.currentPage - index) + pagerState.currentPageOffsetFraction
                        val distance = abs(offset).coerceIn(0f, 1f)
                        if (!reduceMotion) {
                            // Ilustrasi bergerak lebih lambat dari jari dan sedikit mengecil saat menjauh.
                            translationX = offset * size.width * 0.35f
                            val scale = 1f - 0.12f * distance
                            scaleX = scale
                            scaleY = scale
                        }
                        alpha = 1f - 0.6f * distance
                    },
                contentAlignment = Alignment.Center
            ) {
                pages[index].illustration()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PagerDots(
                count = pages.size,
                position = { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            )
            StaggeredPageText(
                pageKey = page,
                title = pages[page].title,
                body = pages[page].body,
                animate = !reduceMotion
            )
        }

        val press = remember { MutableInteractionSource() }
        Button(
            interactionSource = press,
            onClick = {
                if (isLast) onFinish()
                else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
            },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.pressScale(press)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 40.dp)
                .height(52.dp)
        ) {
            AnimatedContent(
                targetState = isLast,
                transitionSpec = {
                    (slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn()) togetherWith
                        (slideOutVertically(tween(150)) { -it } + fadeOut(tween(150)))
                },
                label = "cta_label"
            ) { last ->
                Text(if (last) "Mulai" else "Lanjut", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Judul lalu isi muncul bergiliran (naik sedikit + memudar masuk) dengan pegas, setiap kali
 * halaman berganti. Tinggi blok dijaga minimal supaya tombol di bawahnya tidak melompat.
 */
@Composable
private fun StaggeredPageText(pageKey: Int, title: String, body: String, animate: Boolean) {
    // Mulai dari 0 supaya halaman pertama juga masuk dengan animasi, tanpa berkedip sekejap.
    val titleProgress = remember { Animatable(if (animate) 0f else 1f) }
    val bodyProgress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(pageKey) {
        if (!animate) return@LaunchedEffect
        titleProgress.snapTo(0f)
        bodyProgress.snapTo(0f)
        val pegas = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
        launch { titleProgress.animateTo(1f, pegas) }
        delay(80)
        bodyProgress.animateTo(1f, pegas)
    }
    val shift = with(LocalDensity.current) { 18.dp.toPx() }
    Column(
        modifier = Modifier.heightIn(min = 150.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.graphicsLayer {
                alpha = titleProgress.value.coerceIn(0f, 1f)
                translationY = (1f - titleProgress.value) * shift
            }
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer {
                alpha = bodyProgress.value.coerceIn(0f, 1f)
                translationY = (1f - bodyProgress.value) * shift
            }
        )
    }
}

/** Titik indikator yang mengikuti posisi geser secara kontinu (titik aktif memanjang). */
@Composable
private fun PagerDots(count: Int, position: () -> Float) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = LocalCabsColors.current.outlineStrong
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Halaman ${position().roundToInt() + 1} dari $count"
        }
    ) {
        repeat(count) { i ->
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .layout { measurable, constraints ->
                        // 0 = tepat di halaman ini, 1 = satu halaman atau lebih jauh.
                        val closeness = 1f - abs(position() - i).coerceIn(0f, 1f)
                        val w = (6.dp + 14.dp * closeness).roundToPx()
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

/** Halaman pembuka: logo Cabs dengan lingkaran yang "bernapas". */
@Composable
private fun WelcomeIllustration() {
    val transition = rememberInfiniteTransition(label = "welcome")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(260.dp)) {
        Box(
            modifier = Modifier
                .size(240.dp)
                .graphicsLayer { scaleX = pulse; scaleY = pulse }
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(170.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
        )
        Image(
            painter = painterResource(R.drawable.ic_cabs_logo),
            contentDescription = "Logo Cabs",
            modifier = Modifier.size(104.dp)
        )
    }
}

// ---------- Ilustrasi (dari frame Figma, digambar dengan komponen + vector) ----------

private val IllustrationWidth = 310.dp

@Composable
private fun ChatIllustration() {
    val cabsColors = LocalCabsColors.current
    Column(
        modifier = Modifier.width(IllustrationWidth),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 6.dp, bottomStart = 18.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.align(Alignment.End)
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
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
            StopChip(time = "08.00", name = "Rawon Setan")
            StopChip(time = "10.30", name = "Lontong balap")
        }
    }
}

@Composable
private fun StopChip(time: String, name: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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

@Composable
private fun RouteIllustration() {
    FloatingCard(modifier = Modifier.width(IllustrationWidth)) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Image(
                painter = painterResource(R.drawable.ill_onboarding_route),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(MapIllustrationBackground)
            )
            RouteStopRow(number = 1, name = "Rawon Setan", time = "08.00", distance = "—")
            RouteStopRow(number = 2, name = "Lontong balap", time = "10.30", distance = "2,4 km")
            RouteStopRow(number = 3, name = "Pasar Atom", time = "13.00", distance = "3,1 km")
        }
    }
}

@Composable
private fun RouteStopRow(number: Int, name: String, time: String, distance: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(time, style = MaterialTheme.typography.labelMedium, color = LocalCabsColors.current.textMuted)
        }
        Text(distance, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GuideIllustration() {
    Box(modifier = Modifier.width(IllustrationWidth).height(330.dp)) {
        Image(
            painter = painterResource(R.drawable.ill_onboarding_guide),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MapIllustrationBackground)
        )
        FloatingCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 130.dp)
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
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("450 m", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "ke Rawon Setan · 6 menit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(6.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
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
