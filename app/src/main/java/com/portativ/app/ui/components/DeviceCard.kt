package com.portativ.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.portativ.app.R
import com.portativ.app.data.model.Device
import com.portativ.app.domain.Power
import com.portativ.app.ui.sharedDevice
import com.portativ.app.ui.title

/** Карточка в стиле витрины: цветная «полка», силуэт, ценник-стикер, батарейка мощности. */
@Composable
fun DeviceCard(
    d: Device, price: String, fav: Boolean, onClick: () -> Unit, onFav: () -> Unit,
    modifier: Modifier = Modifier, compact: Boolean = false, badge: String? = null, inCompare: Boolean = false, onCompare: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val shelf = d.shellColor()
    ElevatedCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(24.dp)) {
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(shelf.copy(alpha = 0.22f), shelf.copy(alpha = 0.05f)))).padding(top = 10.dp, start = 12.dp, end = 12.dp)) {
            Silhouette(d, Modifier.fillMaxWidth(if (compact) 0.95f else 0.8f).align(Alignment.Center).sharedDevice("sil-${d.id}"))
            PriceSticker(price, Modifier.align(Alignment.BottomStart).padding(bottom = 6.dp))
            Row(Modifier.align(Alignment.TopEnd)) {
                if (onCompare != null) IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onCompare() }) {
                    Icon(if (inCompare) Icons.Rounded.CheckCircle else Icons.Rounded.CompareArrows, stringResource(R.string.cd_compare))
                }
                IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onFav() }) {
                    Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (fav) R.string.cd_unfavorite else R.string.cd_favorite), tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            badge?.let { Pill(it, Modifier.align(Alignment.TopStart).padding(top = 4.dp), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary) }
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(d.title(), style = MaterialTheme.typography.titleMedium, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${d.brand} · ${d.year}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), maxLines = 1)
                PowerMeter(Power.of(d), height = 14)
            }
        }
    }
}
