package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.model.IndiaFormatting
import com.example.data.model.PropertyEntity
import kotlin.math.roundToInt

@Composable
fun PropertyMapCanvas(
    properties: List<PropertyEntity>,
    showSqMeters: Boolean,
    onOpenProperty: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedId by remember(properties) { mutableStateOf(properties.firstOrNull()?.id) }
    val selectedProperty = properties.firstOrNull { it.id == selectedId } ?: properties.firstOrNull()

    // India bounding box approximation (lat: 8..34, lon: 68..92)
    val minLat = 11.5
    val maxLat = 30.0
    val minLon = 71.0
    val maxLon = 82.5

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            val corridorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 6
                val rows = 6
                for (c in 1 until cols) {
                    val x = size.width * c / cols
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                }
                for (r in 1 until rows) {
                    val y = size.height * r / rows
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }
                // Stylized national commercial corridor lines
                drawLine(
                    color = corridorColor,
                    start = Offset(size.width * 0.25f, size.height * 0.18f),
                    end = Offset(size.width * 0.65f, size.height * 0.82f),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
                drawLine(
                    color = corridorColor,
                    start = Offset(size.width * 0.18f, size.height * 0.55f),
                    end = Offset(size.width * 0.78f, size.height * 0.68f),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                )
            }

            Text(
                text = "India Commercial Geo-Plot (${properties.size} spaces)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )

            properties.forEach { prop ->
                val normX = ((prop.longitude - minLon) / (maxLon - minLon)).coerceIn(0.08, 0.88)
                val normY = (1.0 - ((prop.latitude - minLat) / (maxLat - minLat))).coerceIn(0.14, 0.86)
                val xPx = (normX * widthPx).roundToInt() - 60
                val yPx = (normY * heightPx).roundToInt() - 28
                val isSelected = prop.id == selectedProperty?.id

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary,
                    shadowElevation = if (isSelected) 6.dp else 2.dp,
                    modifier = Modifier
                        .offset { IntOffset(xPx.coerceAtLeast(8), yPx.coerceAtLeast(36)) }
                        .minimumInteractiveComponentSize()
                        .clickable { selectedId = prop.id }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = "${prop.city} pin",
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = IndiaFormatting.formatInrCompact(prop.monthlyRentInr),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (selectedProperty != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProperty(selectedProperty.id) },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PropertyPhoto(
                        photoRef = selectedProperty.photoRefsCsv,
                        category = selectedProperty.category,
                        contentDescription = selectedProperty.title,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedProperty.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedProperty.locality}, ${selectedProperty.city} • ${selectedProperty.latitude}, ${selectedProperty.longitude}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${IndiaFormatting.formatInrCompact(selectedProperty.monthlyRentInr)}/mo • ${IndiaFormatting.formatArea(selectedProperty.carpetAreaSqFt, showSqMeters)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { onOpenProperty(selectedProperty.id) }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = "Open listing", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
