package com.example.fp_cabs.ui.album

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.fp_cabs.model.AlbumUiState
import com.example.fp_cabs.model.Itinerary
import com.example.fp_cabs.model.ItineraryStatus
import com.example.fp_cabs.ui.components.RouteThumbnail
import com.example.fp_cabs.ui.components.StartTripConfirmDialog
import com.example.fp_cabs.util.Formatters
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    uiState: AlbumUiState,
    onOpenPreview: (String) -> Unit,
    onStartOrResumeTrip: (String) -> Unit,
    onOpenRecap: (String) -> Unit,
    onDeleteItinerary: (String) -> Unit,
    onGoToPlanner: () -> Unit,
    outerPadding: PaddingValues
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var itineraryToDelete by remember { mutableStateOf<Itinerary?>(null) }
    var itineraryToStart by remember { mutableStateOf<Itinerary?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(outerPadding)
    ) {
        Text(
            text = "Perjalananku",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Tersimpan (${uiState.savedItineraries.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Selesai (${uiState.finishedItineraries.size})") }
            )
        }

        // Galat dari ViewModel (gagal memuat/menghapus) sebelumnya tidak pernah ditampilkan.
        val errorMessage = uiState.errorMessage
        var dismissedError by remember(errorMessage) { mutableStateOf(false) }
        if (errorMessage != null && !dismissedError) {
            AlbumErrorBanner(message = errorMessage, onDismiss = { dismissedError = true })
        }

        if (selectedTab == 0) {
            if (uiState.savedItineraries.isEmpty()) {
                EmptyAlbumState(
                    title = "Belum ada itinerary tersimpan",
                    subtitle = "Susun rencana perjalananmu bersama Cabs AI Planner.",
                    actionLabel = "Buat dengan AI",
                    onAction = onGoToPlanner
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.savedItineraries, key = { it.id }) { item ->
                        SavedItineraryCard(
                            itinerary = item,
                            onPreviewClick = { onOpenPreview(item.id) },
                            onStartClick = {
                                // Melanjutkan tidak perlu konfirmasi; memulai tidak bisa dibatalkan.
                                if (item.status == ItineraryStatus.IN_PROGRESS) onStartOrResumeTrip(item.id)
                                else itineraryToStart = item
                            },
                            onDeleteClick = { itineraryToDelete = item }
                        )
                    }
                }
            }
        } else {
            if (uiState.finishedItineraries.isEmpty()) {
                EmptyAlbumState(
                    title = "Belum ada perjalanan selesai",
                    subtitle = "Selesaikan perjalanan pertamamu untuk melihat recap & album foto di sini.",
                    actionLabel = null,
                    onAction = null
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.finishedItineraries, key = { it.id }) { item ->
                        FinishedItineraryCard(
                            itinerary = item,
                            thumbnailPath = uiState.thumbnailPaths[item.id],
                            onClick = { onOpenRecap(item.id) },
                            onDeleteClick = { itineraryToDelete = item }
                        )
                    }
                }
            }
        }
    }

    itineraryToStart?.let { target ->
        StartTripConfirmDialog(
            tripTitle = target.title,
            onConfirm = {
                itineraryToStart = null
                onStartOrResumeTrip(target.id)
            },
            onDismiss = { itineraryToStart = null }
        )
    }

    if (itineraryToDelete != null) {
        val target = itineraryToDelete!!
        AlertDialog(
            onDismissRequest = { itineraryToDelete = null },
            title = { Text("Hapus itinerary ini?") },
            text = { Text("\"${target.title}\" dan foto-fotonya di HP ini akan dihapus permanen.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteItinerary(target.id)
                        itineraryToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { itineraryToDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun SavedItineraryCard(
    itinerary: Itinerary,
    onPreviewClick: () -> Unit,
    onStartClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isInProgress = itinerary.status == ItineraryStatus.IN_PROGRESS

    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable { onPreviewClick() }
    ) {
        Column {
            Box {
                RouteThumbnail(
                    itinerary = itinerary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                )
                StatusChip(
                    text = if (isInProgress) "Sedang berjalan · Hari ${itinerary.currentDayNumber}" else "Siap dimulai",
                    highlighted = isInProgress,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
                CardTitleRow(title = itinerary.title, onDeleteClick = onDeleteClick)
                Text(
                    text = tripMeta(itinerary, "${itinerary.stops.size} destinasi"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 12.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (isInProgress) {
                    Button(
                        onClick = onStartClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp)
                    ) {
                        Text("Lanjutkan perjalanan")
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPreviewClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Lihat & ubah")
                        }
                        FilledTonalButton(
                            onClick = onStartClick,
                            shape = RoundedCornerShape(12.dp),
                            // secondaryContainer di tema ini warna AI, jadi pakai warna utama (teal).
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Mulai")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinishedItineraryCard(
    itinerary: Itinerary,
    thumbnailPath: String?,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .clickable { onClick() }
    ) {
        Column {
            Box {
                if (thumbnailPath != null) {
                    // Foto pertama dari perjalanan ini sebagai sampul.
                    AsyncImage(
                        model = File(thumbnailPath),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                } else {
                    RouteThumbnail(
                        itinerary = itinerary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                    )
                }
                StatusChip(
                    text = if (itinerary.photoCount > 0) "Selesai · ${itinerary.photoCount} foto" else "Selesai",
                    highlighted = false,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }

            Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 14.dp)) {
                CardTitleRow(title = itinerary.title, onDeleteClick = onDeleteClick)
                Text(
                    text = tripMeta(itinerary, "${itinerary.stops.size} destinasi"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 12.dp)
                )
            }
        }
    }
}

private val CardShape = RoundedCornerShape(20.dp)

/** "Surabaya · 12 Des 2026 · 4 destinasi" — bagian yang kosong dilewati. */
private fun tripMeta(itinerary: Itinerary, extra: String): String =
    listOf(
        itinerary.city.orEmpty(),
        Formatters.dateRange(itinerary.startDate, itinerary.endDate),
        extra
    ).filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun StatusChip(text: String, highlighted: Boolean, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CardTitleRow(title: String, onDeleteClick: () -> Unit) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Opsi untuk $title")
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDeleteClick()
                    }
                )
            }
        }
    }
}

@Composable
private fun EmptyAlbumState(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.PhotoLibrary,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun AlbumErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onDismiss) {
                Text("Tutup", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
