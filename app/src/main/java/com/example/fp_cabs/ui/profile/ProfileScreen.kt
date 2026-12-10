package com.example.fp_cabs.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.BuildConfig
import com.example.fp_cabs.R
import com.example.fp_cabs.model.AuthUiState
import com.example.fp_cabs.model.ProfileStats
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.components.pressScale
import com.example.fp_cabs.ui.components.rememberCountUp
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme
import com.example.fp_cabs.ui.theme.LocalThemeReveal
import kotlinx.coroutines.delay

/**
 * Profil: judul dengan tombol mode gelap di kanan atas, kartu identitas (avatar + statistik di
 * kanan), lalu Pengaturan berisi status izin aplikasi dan versi. Tiap bagian masuk bergantian.
 */
@Composable
fun ProfileScreen(
    uiState: AuthUiState,
    onSetDarkTheme: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onLogoutClick: () -> Unit,
    contentPadding: PaddingValues
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val profile = uiState.userProfile
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Traveler Cabs"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp,
            end = 24.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                Text(
                    text = "Profil",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                ThemeToggleButton(onSetDarkTheme = onSetDarkTheme)
            }
        }

        item(key = "identity") {
            Staggered(index = 0) {
                IdentityCard(name = displayName, email = profile?.email, stats = uiState.stats)
            }
        }

        item(key = "settings") {
            Staggered(index = 1) { SettingsSection(onOpenSettings = onOpenSettings) }
        }

        item(key = "logout") {
            Staggered(index = 2) {
                CabsOutlinedButton(
                    text = "Keluar dari akun",
                    onClick = { showLogoutDialog = true },
                    contentColor = MaterialTheme.colorScheme.error,
                    leading = {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                )
            }
        }
    }

    if (showLogoutDialog) {
        LogoutDialog(
            onConfirm = {
                showLogoutDialog = false
                onLogoutClick()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

/** Masuk bergantian: tiap bagian naik dan memudar masuk sedikit setelah bagian sebelumnya. */
@Composable
private fun Staggered(index: Int, content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(70L * index)
        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow))
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 28.dp.toPx()
        }
    ) { content() }
}

/**
 * Tombol bulat bulan/matahari di kanan atas. Ikonnya berputar dan berganti; tema baru menyebar
 * sebagai gelombang dari tombol ini (LocalThemeReveal).
 */
@Composable
private fun ThemeToggleButton(onSetDarkTheme: (Boolean) -> Unit) {
    val isDark = LocalIsDarkTheme.current
    val reveal = LocalThemeReveal.current
    var center by remember { mutableStateOf(Offset.Zero) }
    val press = remember { MutableInteractionSource() }
    val rotation by animateFloatAsState(
        targetValue = if (isDark) 360f else 0f,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "theme_icon_rotation"
    )

    Surface(
        onClick = {
            val target = !isDark
            if (reveal != null) reveal.reveal(center) { onSetDarkTheme(target) } else onSetDarkTheme(target)
        },
        enabled = reveal?.isAnimating != true,
        interactionSource = press,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .pressScale(press)
            .size(44.dp)
            .onGloballyPositioned { center = it.boundsInRoot().center }
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = isDark,
                transitionSpec = {
                    (fadeIn(tween(250, delayMillis = 100)) + scaleIn(initialScale = 0.4f, animationSpec = tween(350)))
                        .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.4f, animationSpec = tween(250)))
                },
                label = "theme_icon"
            ) { dark ->
                Icon(
                    imageVector = if (dark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                    contentDescription = if (dark) "Ganti ke mode terang" else "Ganti ke mode gelap",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = rotation }
                )
            }
        }
    }
}

/** Figma: Profile · Logout dialog. */
@Composable
private fun LogoutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    CabsDialog(onDismissRequest = onDismiss) {
        Text(
            text = "Keluar dari Cabs?",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Itinerary-mu tetap tersimpan. Masuk lagi dengan email dan password untuk membukanya.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            TextButton(onClick = onDismiss, shape = MaterialTheme.shapes.small) {
                Text("Batal", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(
                onClick = onConfirm,
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                contentPadding = PaddingValues(horizontal = 20.dp)
            ) {
                Text("Keluar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Kartu identitas: avatar besar + nama di kiri, tiga statistik bertumpuk di kanan. */
@Composable
private fun IdentityCard(name: String, email: String?, stats: ProfileStats) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .height(IntrinsicSize.Min)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1.15f)
            ) {
                val pop = remember { Animatable(0.6f) }
                LaunchedEffect(Unit) {
                    pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
                }
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                        .size(96.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialsOf(name, email),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!email.isNullOrBlank()) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalCabsColors.current.textMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                StatLine(value = stats.savedCount, label = "Rencana tersimpan")
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 10.dp))
                StatLine(value = stats.finishedCount, label = "Perjalanan selesai")
                HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 10.dp))
                StatLine(value = stats.photoCount, label = "Foto diambil")
            }
        }
    }
}

@Composable
private fun StatLine(value: Int, label: String) {
    Column {
        Text(
            text = rememberCountUp(value.toString()),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalCabsColors.current.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Pengaturan
// ---------------------------------------------------------------------------------------------

@Composable
private fun SettingsSection(onOpenSettings: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(onClickLabel = "Buka pengaturan", onClick = onOpenSettings)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Settings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = LocalCabsColors.current.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = 64.dp, end = 16.dp)
            )
            SettingsRow(icon = Icons.Outlined.Info, label = "Versi aplikasi") {
                Text(
                    text = BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalCabsColors.current.textMuted
                )
            }
        }
    }
}

@Composable
private fun SettingsRow(icon: ImageVector, label: String, trailing: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

/** "Muhammad Khosy" → "MK", "budi" → "B"; kalau nama kosong pakai huruf pertama email. */
private fun initialsOf(name: String, email: String?): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val fromName = words.take(2).joinToString("") { it.first().uppercase() }
    if (fromName.isNotEmpty() && name != "Traveler Cabs") return fromName
    return email?.firstOrNull()?.uppercase() ?: "C"
}
