package com.example.fp_cabs.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.ui.components.CabsLogo
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.MultiDayRouteColors
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val title: String,
    val body: String,
    val illustration: @Composable BoxScope.() -> Unit
)

/** Perkenalan singkat 3 halaman; hanya muncul sekali sebelum login pertama. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pages = listOf(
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
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isLast = pagerState.currentPage == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CabsLogo(size = 36.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Cabs",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            // Tetap memakan tempat di halaman terakhir supaya header tidak bergeser.
            TextButton(
                onClick = onFinish,
                enabled = !isLast,
                modifier = Modifier.alpha(if (isLast) 0f else 1f)
            ) {
                Text("Lewati", style = MaterialTheme.typography.labelLarge)
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { index ->
            val page = pages[index]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp)
                    .padding(top = 40.dp),
                // Rata atas supaya ilustrasi di semua halaman ada di posisi yang sama saat digeser.
                verticalArrangement = Arrangement.Top
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(28.dp)),
                    contentAlignment = Alignment.Center,
                    content = page.illustration
                )
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = page.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                repeat(pages.size) { i -> PageDot(selected = i == pagerState.currentPage) }
            }
            Button(
                onClick = {
                    if (isLast) onFinish()
                    else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(52.dp)
            ) {
                Text(if (isLast) "Mulai sekarang" else "Lanjut", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun PageDot(selected: Boolean) {
    val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "dot_width")
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else LocalCabsColors.current.outlineStrong,
        label = "dot_color"
    )
    Box(
        modifier = Modifier
            .height(8.dp)
            .width(width)
            .background(color, CircleShape)
    )
}

// ---------- Ilustrasi (digambar dengan komponen, bukan gambar stok) ----------

@Composable
private fun ChatIllustration() {
    val cabsColors = LocalCabsColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .align(Alignment.End)
                .widthIn(max = 230.dp)
        ) {
            Text(
                text = "Besok seharian di Surabaya, mau kulineran",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        Row(verticalAlignment = Alignment.Top) {
            Surface(shape = CircleShape, color = cabsColors.aiContainer, modifier = Modifier.size(32.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = cabsColors.aiAccent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp, 20.dp, 20.dp, 20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.widthIn(max = 240.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = "Siap! Ini 5 tempat legendaris, mulai sarapan jam 08.00.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf("Rawon", "Lontong balap", "Bebek").forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                            Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(item, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.RouteIllustration() {
    val dotFill = MaterialTheme.colorScheme.surface
    Canvas(modifier = Modifier.matchParentSize().padding(28.dp)) {
        val points = listOf(
            Offset(size.width * 0.1f, size.height * 0.8f),
            Offset(size.width * 0.35f, size.height * 0.45f),
            Offset(size.width * 0.62f, size.height * 0.62f),
            Offset(size.width * 0.9f, size.height * 0.18f)
        )
        for (i in 0 until points.lastIndex) {
            drawLine(
                color = MultiDayRouteColors[0],
                start = points[i],
                end = points[i + 1],
                strokeWidth = 5.dp.toPx(),
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14.dp.toPx(), 9.dp.toPx()))
            )
        }
        points.forEach { p ->
            drawCircle(dotFill, radius = 11.dp.toPx(), center = p)
            drawCircle(MultiDayRouteColors[0], radius = 11.dp.toPx(), center = p, style = Stroke(4.dp.toPx()))
        }
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(20.dp)
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text("08:00", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Rawon Setan", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun GuideIllustration() {
    val cabsColors = LocalCabsColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(6.dp, MaterialTheme.colorScheme.surface),
            modifier = Modifier.size(128.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .size(64.dp)
                        .rotate(35f)
                )
            }
        }
        Spacer(modifier = Modifier.width(20.dp))
        Column {
            Text("1,2 km", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurface)
            Text("± 8 mnt lagi", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Surface(shape = RoundedCornerShape(50), color = cabsColors.successContainer) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhotoCamera, null, tint = cabsColors.success, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("+3 foto", style = MaterialTheme.typography.labelMedium, color = cabsColors.success)
                }
            }
        }
    }
}
