package com.portativ.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.domain.LandedCalc
import com.portativ.app.domain.StoreLinks
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhereToBuyScreen(vm: AppViewModel, nav: NavController, id: String, dvm: DetailViewModel = hiltViewModel()) {
    LaunchedEffect(id) { dvm.load(id) }
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val st by dvm.state.collectAsStateWithLifecycle()
    val d = snap.device(id) ?: return
    val ctx = LocalContext.current
    var onlyKz by remember { mutableStateOf(false) }
    val usd = snap.rates.rates["USD"] ?: 470.0; val eur = snap.rates.rates["EUR"] ?: 510.0
    val s = settings
    val offers = st.prices?.offers.orEmpty()
    val now = System.currentTimeMillis()
    // Итог «под ключ» для каждой найденной цены
    val landed = offers.associate { o ->
        val store = snap.stores.find { it.id == o.storeId }
        o.url to LandedCalc.kz(o.priceKzt, store?.country ?: "CN", store?.proxy == true, (d.g ?: 500) / 1000.0, eur, usd, snap.customs,
            s?.ownShippingKzt, s?.proxyPct ?: 8.0, s?.proxyFixedUsd ?: 3.0).total
    }
    val cheapest = landed.minByOrNull { it.value }?.key
    val groups = snap.stores.filter { !onlyKz || it.kz == "yes" || it.kz == "proxy" }.groupBy { it.group }

    Scaffold(topBar = { TopAppBar({ Text(d.title()) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } }) }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { Row(Modifier.padding(horizontal = 16.dp)) { FilterChip(onlyKz, { onlyKz = !onlyKz }, { Text(stringResource(R.string.filter_ships_kz)) }) } }
            StoreLinks.GROUP_ORDER.forEach { g ->
                val stores = groups[g] ?: return@forEach
                item { SectionTitle(str("buy_group_$g")) }
                if (g == "cn") item {
                    var open by remember { mutableStateOf(false) }
                    Card(onClick = { open = !open }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Text(stringResource(R.string.buy_proxy_guide_title), style = MaterialTheme.typography.titleMedium)
                            if (open) Text(stringResource(R.string.buy_proxy_guide), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(stores.sortedBy { st0 -> offers.filter { it.storeId == st0.id }.minOfOrNull { landed[it.url] ?: Double.MAX_VALUE } ?: Double.MAX_VALUE }, key = { it.id }) { store ->
                    val o = offers.filter { it.storeId == store.id }.minByOrNull { landed[it.url] ?: Double.MAX_VALUE }
                    val url = o?.url ?: StoreLinks.searchUrl(store, StoreLinks.query(d, store))
                    ListItem(
                        headlineContent = { Text(store.name) },
                        supportingContent = {
                            Column {
                                Text(if (o != null) stringResource(R.string.buy_found) + " · " + stringResource(R.string.buy_checked_ago, ((now - st.pricesAt) / 3_600_000).toInt().coerceAtLeast(0)) else stringResource(R.string.buy_search), style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                    if (store.kz == "yes") Pill(stringResource(R.string.buy_ships_kz))
                                    if (store.proxy) Pill(stringResource(R.string.buy_needs_proxy), color = MaterialTheme.colorScheme.tertiaryContainer, onColor = MaterialTheme.colorScheme.onTertiaryContainer)
                                    if (store.days != "—") Pill(stringResource(R.string.buy_days, store.days), color = MaterialTheme.colorScheme.surfaceVariant, onColor = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (store.warranty != "—") Text(stringResource(R.string.buy_risks, str("warranty_${store.warranty}"), when { store.returns == "none" -> stringResource(R.string.returns_none); store.returns == "seller" -> stringResource(R.string.returns_seller); store.returns.endsWith("d") -> stringResource(R.string.returns_days, store.returns.dropLast(1).toIntOrNull() ?: 0); else -> store.returns }), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (s?.affiliate == true && store.method.startsWith("api:")) Text(stringResource(R.string.buy_affiliate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        trailingContent = {
                            Column(horizontalAlignment = Alignment.End) {
                                if (o != null) {
                                    if (o.url == cheapest) Pill(stringResource(R.string.buy_cheapest), color = MaterialTheme.colorScheme.primary, onColor = MaterialTheme.colorScheme.onPrimary)
                                    PriceSticker(money(o.priceKzt, snap, settings), angle = 0f)
                                    Text(stringResource(R.string.buy_total, money(landed[o.url] ?: o.priceKzt, snap, settings)), style = MaterialTheme.typography.labelSmall)
                                } else Icon(Icons.AutoMirrored.Rounded.OpenInNew, null)
                            }
                        },
                        modifier = Modifier.clickable { StoreOpener.open(ctx, url, store.app) },
                    )
                }
            }
        }
    }
}

