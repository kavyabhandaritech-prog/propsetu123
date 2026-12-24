package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.PropertyCategory

fun resolvePropertyPhotoFallbackRes(firstRef: String, category: PropertyCategory): Int = when {
    firstRef == "drawable:img_hero_residential" -> R.drawable.img_hero_residential_1797619434534
    firstRef == "drawable:img_residential_flat" -> R.drawable.img_residential_flat_1797619434805
    firstRef == "drawable:img_independent_house" -> R.drawable.img_independent_house_1797619433627
    firstRef == "drawable:img_pg_hostel" -> R.drawable.img_pg_hostel_1797619433758
    firstRef == "drawable:img_flatmate_coliving" -> R.drawable.img_flatmate_coliving_1797619456769
    firstRef == "drawable:img_hero_commercial" -> R.drawable.img_hero_commercial
    firstRef == "drawable:img_office_space" -> R.drawable.img_office_space
    firstRef == "drawable:img_retail_showroom" -> R.drawable.img_retail_showroom
    firstRef == "drawable:img_warehouse_logistics" -> R.drawable.img_warehouse_logistics
    category in listOf(
        PropertyCategory.RESIDENTIAL_FLAT,
        PropertyCategory.STUDIO_APARTMENT
    ) -> R.drawable.img_residential_flat_1797619434805
    category == PropertyCategory.INDEPENDENT_HOUSE -> R.drawable.img_independent_house_1797619433627
    category in listOf(
        PropertyCategory.PG_COLIVING,
        PropertyCategory.HOSTEL,
        PropertyCategory.SINGLE_ROOM
    ) -> R.drawable.img_pg_hostel_1797619433758
    category in listOf(
        PropertyCategory.SHARED_ROOM,
        PropertyCategory.FLATMATE_SHARE,
        PropertyCategory.COLIVING
    ) -> R.drawable.img_flatmate_coliving_1797619456769
    category in listOf(PropertyCategory.WAREHOUSE, PropertyCategory.INDUSTRIAL_SHED, PropertyCategory.FACTORY) ->
        R.drawable.img_warehouse_logistics
    category in listOf(PropertyCategory.RETAIL_SHOP, PropertyCategory.SHOWROOM, PropertyCategory.HOSPITALITY) ->
        R.drawable.img_retail_showroom
    category == PropertyCategory.COMMERCIAL_BUILDING || category == PropertyCategory.HEALTHCARE ->
        R.drawable.img_hero_commercial
    else -> R.drawable.img_office_space
}

@Composable
fun PropertyPhoto(
    photoRef: String,
    category: PropertyCategory,
    contentDescription: String,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = 720,
    targetHeightPx: Int = 450
) {
    val firstRef = remember(photoRef) { photoRef.split(",").firstOrNull()?.trim().orEmpty() }
    val fallbackResId = remember(firstRef, category) { resolvePropertyPhotoFallbackRes(firstRef, category) }
    val isExternalRef = firstRef.startsWith("content://") ||
        firstRef.startsWith("file://") ||
        firstRef.startsWith("http")
    val dataSource: Any = if (isExternalRef) firstRef else fallbackResId
    val context = LocalContext.current
    val placeholderColor = MaterialTheme.colorScheme.surfaceVariant
    val placeholderPainter = remember(placeholderColor) { ColorPainter(placeholderColor) }
    val safeW = targetWidthPx.coerceAtLeast(120)
    val safeH = targetHeightPx.coerceAtLeast(120)
    val imageRequest = remember(context, dataSource, fallbackResId, safeW, safeH) {
        ImageRequest.Builder(context)
            .data(dataSource)
            .fallback(fallbackResId)
            .error(fallbackResId)
            .size(safeW, safeH)
            .crossfade(160)
            .build()
    }
    AsyncImage(
        model = imageRequest,
        placeholder = placeholderPainter,
        error = placeholderPainter,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VerifiedBrokerBadge(modifier: Modifier = Modifier) {
    StatusPill(
        text = "Verified Broker",
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        icon = Icons.Outlined.Verified,
        modifier = modifier
    )
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            androidx.compose.material3.TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector = Icons.Outlined.Apartment,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun InfoNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MetricStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightColor: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = highlightColor,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PropSetuBrandLogo(
    modifier: Modifier = Modifier,
    badgeSize: Dp = 36.dp,
    showWordmark: Boolean = true,
    subtitle: String? = null
) {
    val badgeBg = MaterialTheme.colorScheme.primary
    val archColor = MaterialTheme.colorScheme.onPrimary
    val accentDot = Color(0xFFD97706)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = badgeBg,
            shape = RoundedCornerShape(badgeSize * 0.28f),
            shadowElevation = 1.dp,
            modifier = Modifier.size(badgeSize)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(badgeSize * 0.2f)
            ) {
                val w = size.width
                val h = size.height
                val roofPath = Path().apply {
                    moveTo(w * 0.08f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.92f, h * 0.52f)
                }
                drawPath(
                    path = roofPath,
                    color = archColor,
                    style = Stroke(
                        width = (w * 0.13f).coerceAtLeast(2.4f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                val bridgePath = Path().apply {
                    moveTo(w * 0.20f, h * 0.86f)
                    lineTo(w * 0.20f, h * 0.62f)
                    quadraticTo(w * 0.50f, h * 0.42f, w * 0.80f, h * 0.62f)
                    lineTo(w * 0.80f, h * 0.86f)
                }
                drawPath(
                    path = bridgePath,
                    color = archColor.copy(alpha = 0.92f),
                    style = Stroke(
                        width = (w * 0.11f).coerceAtLeast(2.0f),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawCircle(
                    color = accentDot,
                    radius = (w * 0.105f).coerceAtLeast(2.2f),
                    center = Offset(w * 0.50f, h * 0.72f)
                )
            }
        }
        if (showWordmark) {
            Column {
                Text(
                    text = "PropSetu",
                    style = if (badgeSize >= 38.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

