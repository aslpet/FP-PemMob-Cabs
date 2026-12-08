package com.example.fp_cabs.ui.profile

import com.example.fp_cabs.ui.components.rememberCountUp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.BuildConfig
import com.example.fp_cabs.model.AuthUiState
import com.example.fp_cabs.model.ProfileStats
import com.example.fp_cabs.ui.components.CabsDialog
import com.example.fp_cabs.ui.components.CabsOutlinedButton
import com.example.fp_cabs.ui.theme.LocalCabsColors
import com.example.fp_cabs.ui.theme.LocalIsDarkTheme
import com.example.fp_cabs.ui.theme.LocalThemeReveal

/** Figma: 06 · Profile. */
@Composable
fun ProfileScreen(
    uiState: AuthUiState,
    onSetDarkTheme: (Boolean) -> Unit,
    onLogoutClick: () -> Unit,
    contentPadding: PaddingValues
) {
    var showLogoutDialog by remember { mutableStateOf(false) }
    val profile = uiState.userProfile
    val displayName = profile?.displayName?.takeIf { it.isNotBlank() } ?: "Traveler Cabs"
    val stats = uiState.stats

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
            Text(
                text = "Profil",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        item(key = "identity") {
            IdentityCard(name = displayName, email = profile?.email)
        }

        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                StatsGrid(stats = stats)
                Text(
                    text = "Kota dan foto dihitung dari perjalanan yang sudah selesai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalCabsColors.current.textMuted
                )
            }
        }

        item(key = "settings") {
            SettingsCard(onSetDarkTheme = onSetDarkTheme)
        }

        item(key = "logout") {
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

@Composable
private fun ProfileCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
        content = content
    )
}

@Composable
private fun IdentityCard(name: String, email: String?) {
    ProfileCard {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialsOf(name, email),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!email.isNullOrBlank()) {
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalCabsColors.current.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsGrid(stats: ProfileStats) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(value = stats.savedCount, label = "Rencana tersimpan", modifier = Modifier.weight(1f))
            StatTile(value = stats.finishedCount, label = "Perjalanan selesai", modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(value = stats.citiesVisited, label = "Kota dikunjungi", modifier = Modifier.weight(1f))
            StatTile(value = stats.photoCount, label = "Foto diambil", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatTile(value: Int, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = rememberCountUp(value.toString()),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = LocalCabsColors.current.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Mode gelap (dengan animasi gelombang dari sakelar) dan versi aplikasi. */
@Composable
private fun SettingsCard(onSetDarkTheme: (Boolean) -> Unit) {
    val isDark = LocalIsDarkTheme.current
    val reveal = LocalThemeReveal.current
    var switchCenter by remember { mutableStateOf(Offset.Zero) }

    ProfileCard {
        Column {
            SettingsRow(icon = Icons.Outlined.DarkMode, label = "Mode gelap") {
                Switch(
                    checked = isDark,
                    onCheckedChange = { target ->
                        if (reveal != null) reveal.reveal(switchCenter) { onSetDarkTheme(target) }
                        else onSetDarkTheme(target)
                    },
                    enabled = reveal?.isAnimating != true,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = LocalCabsColors.current.outlineStrong,
                        uncheckedThumbColor = LocalCabsColors.current.outlineStrong
                    ),
                    modifier = Modifier.onGloballyPositioned { switchCenter = it.boundsInRoot().center }
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            SettingsRow(icon = Icons.Outlined.Info, label = "Versi aplikasi") {
                Text(
                    text = BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.labelMedium,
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
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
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
