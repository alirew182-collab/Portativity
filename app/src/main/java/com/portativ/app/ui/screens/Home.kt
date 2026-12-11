package com.portativ.app.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.domain.Power
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val refreshing by vm.refreshing.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val favIds = favs.map { it.deviceId }.toSet()
    val usd = snap.rates.rates["USD"] ?: 470.0
    // «Подобрано для вас»: лучшее соотношение мощность/цена среди продающихся.
    val forYou = remember(snap.devices) { snap.devices.filter { it.status == "sale" && it.minUsd > 0 }.sortedByDescending { Power.of(it) / Math.sqrt(it.minUsd) }.take(8) }
    val newest = remember(snap.devices) { snap.devices.filter { it.year >= 2026 }.sortedByDescending { it.year }.take(8) }

    PullToRefreshBox(refreshing, { vm.refresh() }) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(R.string.home_hello), style = MaterialTheme.typography.headlineMedium)
                }
            }
            item {
                val ctx = LocalContext.current
                val text = when {
                    snap.offline && snap.updatedAt > 0 -> stringResource(R.string.data_offline) + " · " + stringResource(R.string.data_as_of, DateUtils.getRelativeTimeSpanString(snap.updatedAt).toString())
                    snap.source == "seed" -> stringResource(R.string.data_seed)
                    else -> stringResource(R.string.data_as_of, DateUtils.formatDateTime(ctx, snap.updatedAt, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME))
                }
                InfoBanner(text)
            }
            item {
                Card(onClick = { nav.navigate("pick") }, modifier = Modifier.fillMaxWidth().padding(16.dp), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
                    Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.home_quick_pick), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
                            Text(stringResource(R.string.home_quick_pick_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.home_for_you)) { IconButton({ nav.navigate("chart") }) { Icon(Icons.Rounded.ShowChart, stringResource(R.string.chart_title)) } } }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (forYou.isEmpty()) items(4) { Skeleton(Modifier.size(220.dp, 210.dp)) }
                    items(forYou, key = { it.id }) { d ->
                        DeviceCard(d, money(snap.msrpKzt(d), snap, settings, approx = true), d.id in favIds, { nav.navigate("detail/${d.id}") }, { vm.toggleFavorite(d.id) }, Modifier.width(230.dp), compact = true)
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.home_deals)) }
            if (snap.deals.isEmpty()) item { Text(stringResource(R.string.deals_empty), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(snap.deals, key = { it.deviceId }) { deal ->
                        val d = snap.device(deal.deviceId) ?: return@items
                        DeviceCard(d, money(deal.priceKzt, snap, settings), d.id in favIds, { nav.navigate("detail/${d.id}") }, { vm.toggleFavorite(d.id) }, Modifier.width(230.dp), compact = true, badge = "−${deal.dropPct}%")
                    }
                }
            }
            val drops = favs.filter { f -> snap.deals.any { it.deviceId == f.deviceId } || (f.targetKzt != null && f.lastKzt != null && f.lastKzt <= f.targetKzt) }
            if (drops.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.home_drops)) }
                items(drops, key = { "drop-" + it.deviceId }) { f ->
                    val d = snap.device(f.deviceId) ?: return@items
                    ListItem(headlineContent = { Text(d.title()) }, supportingContent = { f.lastKzt?.let { Text(money(it, snap, settings)) } }, modifier = Modifier.clickable { nav.navigate("detail/${d.id}") })
                }
            }
            item { SectionTitle(stringResource(R.string.home_new)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(newest, key = { "new-" + it.id }) { d ->
                        DeviceCard(d, money(snap.msrpKzt(d), snap, settings, approx = true), d.id in favIds, { nav.navigate("detail/${d.id}") }, { vm.toggleFavorite(d.id) }, Modifier.width(200.dp), compact = true)
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.home_news)) }
            if (snap.news.isEmpty()) item { Text(stringResource(R.string.news_empty), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(snap.news.take(15), key = { it.id }) { n ->
                ListItem(
                    headlineContent = { Text(n.title, maxLines = 2) },
                    supportingContent = { Text("${n.source} · ${n.publishedAt.take(10)}") },
                    modifier = Modifier.clickable { runCatching { uri.openUri(n.url) } },
                )
            }
        }
    }
}
