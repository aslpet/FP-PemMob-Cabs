package com.example.fp_cabs.ui.preview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fp_cabs.ui.theme.TABULAR_NUMS
import com.example.fp_cabs.model.ItineraryStop

@Composable
fun SheetsTableSection(
    stops: List<ItineraryStop>,
    isMultiDay: Boolean,
    transportMode: String,
    isEditable: Boolean,
    onStopRowClick: (ItineraryStop) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Detail Sheets / Tabel",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeaderCell("No", 42.dp)
                    if (isMultiDay) HeaderCell("Hari", 56.dp)
                    HeaderCell("Waktu", 104.dp)
                    HeaderCell("Destinasi", 160.dp)
                    HeaderCell("Kategori", 108.dp)
                    HeaderCell("Durasi", 76.dp)
                    HeaderCell("Transport", 92.dp)
                    HeaderCell("Est. Biaya", 96.dp)
                    HeaderCell("Catatan", 180.dp)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                stops.forEachIndexed { idx, stop ->
                    val rowBg = if (idx % 2 == 0) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.background
                    }

                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .clickable(enabled = isEditable) { onStopRowClick(stop) }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BodyCell("${stop.order}", 42.dp)
                        if (isMultiDay) BodyCell("H${stop.dayNumber}", 56.dp)
                        BodyCell("${stop.startTime}–${stop.endTime}", 104.dp)
                        BodyCell(stop.name, 160.dp, bold = true)
                        BodyCell(stop.category, 108.dp)
                        BodyCell("${stop.durationMinutes} mnt", 76.dp)
                        BodyCell(
                            if (stop.travelDurationFromPrevMin > 0) "${stop.travelDurationFromPrevMin} mnt ($transportMode)" else "-",
                            92.dp
                        )
                        BodyCell(
                            if (stop.estimatedCost > 0) "Rp${stop.estimatedCost}" else "Gratis",
                            96.dp
                        )
                        BodyCell(
                            stop.notes.ifBlank { "-" },
                            180.dp
                        )
                    }
                    if (idx < stops.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, width: Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp)
    )
}

@Composable
private fun BodyCell(text: String, width: Dp, bold: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (bold) FontWeight.Medium else FontWeight.Normal,
            fontFeatureSettings = TABULAR_NUMS
        ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp)
    )
}
