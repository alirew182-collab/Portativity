package com.portativ.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.airbnb.lottie.compose.*
import com.portativ.app.R
import com.portativ.app.domain.LandedCalc
import com.portativ.app.domain.Money
import com.portativ.app.domain.Power
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubScreen(title: String, nav: NavController, content: @Composable (PaddingValues) -> Unit) =
    Scaffold(topBar = { TopAppBar({ Text(title) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } }) }) { content(it) }

@Composable
fun ChartScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var sel by remember { mutableStateOf<String?>(null) }
    SubScreen(stringResource(R.string.chart_title), nav) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(stringResource(R.string.chart_hint), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.bodySmall)
            val pts = snap.devices.filter { it.perf > 0 && it.minUsd > 0 }.map { ScatterPoint(it.id, it.title(), snap.msrpKzt(it), Power.of(it).toDouble(), it.shellColor(), it.id == sel) }
            val loc = appLocale(); val cur = settings?.currency ?: "KZT"
            ScatterChart(pts, { Money.format(it, cur, snap.rates, loc) }, Modifier.weight(1f).fillMaxWidth().padding(8.dp), onTap = { sel = it }, description = stringResource(R.string.chart_title))
            sel?.let { id -> snap.device(id) }?.let { d ->
                ListItem(headlineContent = { Text(d.title()) }, supportingContent = { Text(money(snap.msrpKzt(d), snap, settings, approx = true) + " · ${Power.of(d)}/10") },
                    leadingContent = { Box(Modifier.width(72.dp)) { Silhouette(d, Modifier.fillMaxWidth()) } }, modifier = Modifier.clickable { nav.navigate("detail/${d.id}") })
            }
        }
    }
}

@Composable
fun FavoritesScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Text(stringResource(R.string.fav_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp))
        if (favs.isEmpty()) EmptyState(stringResource(R.string.fav_empty))
        LazyColumn {
            items(favs, key = { it.deviceId }) { f ->
                val d = snap.device(f.deviceId) ?: return@items
                val base = f.lastKzt ?: snap.msrpKzt(d)
                var target by remember(f.targetKzt) { mutableFloatStateOf((f.targetKzt ?: base * 0.9).toFloat()) }
                ElevatedCard(onClick = { nav.navigate("detail/${d.id}") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).animateItem()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(96.dp)) { Silhouette(d, Modifier.fillMaxWidth().sharedDevice("sil-${d.id}")) }
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(d.title(), style = MaterialTheme.typography.titleMedium)
                            PriceSticker(money(base, snap, settings, approx = f.lastKzt == null), angle = -2f)
                        }
                        IconButton({ vm.toggleFavorite(d.id) }) { Icon(Icons.Rounded.Delete, stringResource(R.string.cd_unfavorite)) }
                    }
                    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp)) {
                        Text(stringResource(R.string.fav_target, money(target.toDouble(), snap, settings)), style = MaterialTheme.typography.bodySmall)
                        Slider(target, { target = it }, onValueChangeFinished = { vm.setTarget(d.id, target.toDouble()) }, valueRange = (base * 0.5).toFloat()..(base * 1.1).toFloat())
                    }
                }
            }
        }
    }
}

@Composable
fun FirmwareScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    SubScreen(stringResource(R.string.fw_screen_title), nav) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            item { InfoBanner(stringResource(R.string.fw_warning)) }
            listOf("yes", "partial", "modchip", "no").forEach { s ->
                val list = snap.devices.filter { it.fw.s == s }
                if (list.isEmpty()) return@forEach
                item { SectionTitle(str("fw_$s")) }
                items(list, key = { "fw-" + it.id }) { d ->
                    val guide = d.src.firstOrNull { it.u.contains("guide") || it.u.contains("onion") }
                    ListItem(headlineContent = { Text(d.title()) }, supportingContent = { Text(str("fw_m_${d.fw.m}")) },
                        trailingContent = { if (guide != null) IconButton({ runCatching { uri.openUri(guide.u) } }) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.fw_guide)) } })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var price by remember { mutableStateOf("300") }
    var cur by remember { mutableStateOf("USD") }
    var from by remember { mutableStateOf("CN") }
    var weight by remember { mutableStateOf("0.6") }
    var proxy by remember { mutableStateOf(settings?.proxyPct?.toString() ?: "8") }
    var fixed by remember { mutableStateOf(settings?.proxyFixedUsd?.toString() ?: "3") }
    var ship by remember { mutableStateOf(settings?.ownShippingKzt?.toInt()?.toString() ?: "") }
    val usd = snap.rates.rates["USD"] ?: 470.0; val eur = snap.rates.rates["EUR"] ?: 510.0
    val kzt = Money.toKzt(price.toDoubleOrNull() ?: 0.0, cur, snap.rates)
    val needsProxy = from in setOf("CN", "JP")
    val l = LandedCalc.kz(kzt.takeIf { !it.isNaN() } ?: 0.0, from, needsProxy, weight.toDoubleOrNull() ?: 0.5, eur, usd, snap.customs, ship.toDoubleOrNull(), proxy.toDoubleOrNull() ?: 8.0, fixed.toDoubleOrNull() ?: 3.0)
    SubScreen(stringResource(R.string.calc_title), nav) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(price, { price = it }, label = { Text(stringResource(R.string.calc_price)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Money.CURRENCIES.forEach { c -> FilterChip(cur == c, { cur = c }, { Text(Money.label(c)) }) } }
            Text(stringResource(R.string.calc_from), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("KZ", "CN", "RU", "US", "DE", "JP", "KR", "TR", "AE").forEach { c -> FilterChip(from == c, { from = c }, { Text(c) }) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(weight, { weight = it }, label = { Text(stringResource(R.string.calc_weight)) }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(proxy, { proxy = it }, label = { Text(stringResource(R.string.calc_proxy)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(fixed, { fixed = it }, label = { Text(stringResource(R.string.calc_proxy_fixed) + ", $") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(ship, { ship = it }, label = { Text(stringResource(R.string.calc_shipping) + ", ₸") }, placeholder = { Text(stringResource(R.string.calc_shipping_auto)) }, singleLine = true, modifier = Modifier.weight(1f))
            }
            TextButton({ vm.updateSettings { it.copy(proxyPct = proxy.toDoubleOrNull() ?: 8.0, proxyFixedUsd = fixed.toDoubleOrNull() ?: 3.0, ownShippingKzt = ship.toDoubleOrNull()) } }) { Text(stringResource(R.string.action_save)) }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    listOf(R.string.calc_item to l.item, R.string.calc_ship to l.shipping, R.string.calc_proxy_fee to l.proxy, R.string.calc_duty to l.duty, R.string.calc_vat to l.vat).forEach { (k, v) -> Spec(k, money(v, snap, settings)) }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.calc_total), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f)); PriceSticker(money(l.total, snap, settings, approx = true)) }
                }
            }
            Text(stringResource(R.string.calc_rules, snap.customs.source.ifEmpty { "≤ 200 € / 31 kg" }, snap.customs.checked), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun InfoScreen(vm: AppViewModel, nav: NavController, kind: String) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val title = when (kind) { "sources" -> R.string.sources_title; "privacy" -> R.string.settings_privacy; "attribution" -> R.string.settings_attribution; else -> R.string.how_title }
    SubScreen(stringResource(title), nav) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp)) {
            when (kind) {
                "how" -> listOf(R.string.how_power, R.string.how_match, R.string.how_price, R.string.how_fps).forEach { item { Text(stringResource(it), Modifier.padding(bottom = 14.dp)) } }
                "privacy" -> item { Text(stringResource(R.string.privacy_text)) }
                "attribution" -> item { Text(stringResource(R.string.attrib_text)) }
                else -> {
                    item { Text("${snap.rates.source ?: "—"} · ${snap.rates.date ?: ""}", style = MaterialTheme.typography.bodySmall) }
                    items(snap.devices.flatMap { d -> d.src.map { d to it } }.distinctBy { it.second.u }) { (d, s) ->
                        ListItem(headlineContent = { Text(s.t) }, supportingContent = { Text(d.title() + " · " + stringResource(R.string.detail_checked, d.chk)) }, modifier = Modifier.clickable { runCatching { uri.openUri(s.u) } })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(vm: AppViewModel, onDone: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val lang = langCode()
    val comp by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.empty))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LottieAnimation(comp, iterations = LottieConstants.IterateForever, modifier = Modifier.size(160.dp).align(Alignment.CenterHorizontally))
        Text(stringResource(R.string.onb_title), style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.onb_subtitle), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.onb_language), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { LANGS.forEach { (tag, label) -> FilterChip(lang == tag.take(2), { AppViewModel.setLanguage(tag) }, { Text(stringResource(label)) }) } }
        Text(stringResource(R.string.onb_country), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { COUNTRIES.forEach { (c, label) -> FilterChip(s.country == c, { vm.updateSettings { it.copy(country = c) } }, { Text(stringResource(label)) }) } }
        Text(stringResource(R.string.onb_currency), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Money.CURRENCIES.forEach { c -> FilterChip(s.currency == c, { vm.updateSettings { it.copy(currency = c) } }, { Text(Money.label(c)) }) } }
        Spacer(Modifier.height(8.dp))
        Button({ vm.updateSettings { it.copy(onboarded = true) }; onDone() }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_start)) }
        TextButton({ vm.updateSettings { it.copy(onboarded = true) }; onDone() }, Modifier.align(Alignment.CenterHorizontally)) { Text(stringResource(R.string.action_skip)) }
    }
}

val LANGS = listOf("ru" to R.string.lang_ru, "en" to R.string.lang_en, "zh-CN" to R.string.lang_zh, "kk" to R.string.lang_kk)
val COUNTRIES = listOf("KZ" to R.string.country_kz, "RU" to R.string.country_ru, "US" to R.string.country_us, "CN" to R.string.country_cn, "DE" to R.string.country_de, "XX" to R.string.country_other)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, nav: NavController) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val ctx = LocalContext.current
    val lang = langCode()
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> vm.updateSettings { it.copy(notifications = ok) } }
    var cleared by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp)) }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { LANGS.forEach { (tag, label) -> FilterChip(lang == tag.take(2), { AppViewModel.setLanguage(tag) }, { Text(stringResource(label)) }) } }
                Text(stringResource(R.string.settings_currency), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Money.CURRENCIES.forEach { c -> FilterChip(s.currency == c, { vm.updateSettings { it.copy(currency = c) } }, { Text(Money.label(c)) }) } }
                Text(stringResource(R.string.settings_country), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { COUNTRIES.forEach { (c, l) -> FilterChip(s.country == c, { vm.updateSettings { it.copy(country = c) } }, { Text(stringResource(l)) }) } }
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("system", "light", "dark").forEach { t -> FilterChip(s.theme == t, { vm.updateSettings { it.copy(theme = t) } }, { Text(str("theme_$t")) }) } }
                Text(stringResource(R.string.settings_refresh), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(6, 12, 24).forEach { h -> FilterChip(s.refreshHours == h, { vm.setRefresh(h, ctx) }, { Text(str("refresh_$h")) }) } }
            }
        }
        item { Toggle(stringResource(R.string.settings_dynamic), null, s.dynamicColor) { v -> vm.updateSettings { it.copy(dynamicColor = v) } } }
        item { Toggle(stringResource(R.string.settings_notifications), null, s.notifications) { v -> if (v && Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.updateSettings { it.copy(notifications = v) } } }
        item { Toggle(stringResource(R.string.settings_affiliate), stringResource(R.string.settings_affiliate_sub), s.affiliate) { v -> vm.updateSettings { it.copy(affiliate = v) } } }
        item { Toggle(stringResource(R.string.settings_analytics), stringResource(R.string.settings_analytics_sub), s.analytics) { v -> vm.updateSettings { it.copy(analytics = v) } } }
        val links = listOf(
            Triple(R.string.settings_compare, Icons.Rounded.CompareArrows, "compare"), Triple(R.string.settings_chart, Icons.Rounded.ScatterPlot, "chart"),
            Triple(R.string.settings_calculator, Icons.Rounded.Calculate, "calc"), Triple(R.string.settings_firmware, Icons.Rounded.Build, "firmware"),
            Triple(R.string.settings_how, Icons.Rounded.Functions, "info/how"), Triple(R.string.settings_sources, Icons.Rounded.Link, "info/sources"),
            Triple(R.string.settings_privacy, Icons.Rounded.Shield, "info/privacy"), Triple(R.string.settings_attribution, Icons.Rounded.Copyright, "info/attribution"),
        )
        items(links) { (label, icon, route) -> ListItem(headlineContent = { Text(stringResource(label)) }, leadingContent = { Icon(icon, null) }, modifier = Modifier.clickable { nav.navigate(route) }) }
        item { ListItem(headlineContent = { Text(stringResource(if (cleared) R.string.settings_cache_done else R.string.settings_cache)) }, leadingContent = { Icon(Icons.Rounded.DeleteSweep, null) }, modifier = Modifier.clickable { vm.clearCache(); cleared = true }) }
    }
}

@Composable
private fun Toggle(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit) =
    ListItem(headlineContent = { Text(title) }, supportingContent = sub?.let { { Text(it) } }, trailingContent = { Switch(value, onChange) }, modifier = Modifier.clickable { onChange(!value) })
