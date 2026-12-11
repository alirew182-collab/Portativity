package com.portativ.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.data.model.Device
import com.portativ.app.domain.FpsEstimator
import com.portativ.app.domain.Fps
import com.portativ.app.domain.Platforms
import com.portativ.app.domain.Power
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

/** Как работает платформа на устройстве — код строки пояснения. */
fun platformNote(d: Device, pf: Int): String {
    val s = d.score(pf)
    if (s == 0) return "note_none"
    val method = when {
        pf == Platforms.PS5 -> "note_stream"
        pf == Platforms.GAMEPASS && !d.os.startsWith("Windows") -> "note_cloud"
        (pf == Platforms.SWITCH1 || pf == Platforms.SWITCH2) && d.cat == "nintendo" -> "note_native"
        pf == Platforms.RETRO && d.cat == "nintendo" && d.id.startsWith("switch") -> "note_official"
        pf == Platforms.ANDROID && d.os.startsWith("Android") -> "note_native"
        (pf == Platforms.PC_AAA || pf == Platforms.PC_INDIE || pf == Platforms.GAMEPASS) && d.cat == "pc" -> "note_native"
        pf == 8 && d.cat == "nintendo" -> "note_native"
        pf == 10 && d.id == "ps-vita" -> "note_native"
        else -> "note_emulator"
    }
    return method
}

@Composable
fun DetailScreen(vm: AppViewModel, nav: NavController, dvm: DetailViewModel, overrideId: String? = null) {
    LaunchedEffect(overrideId) { overrideId?.let { dvm.load(it) } }
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val st by dvm.state.collectAsStateWithLifecycle()
    val d = snap.device(overrideId ?: dvm.id) ?: return
    val uri = LocalUriHandler.current
    val fav = favs.any { it.deviceId == d.id }
    val power = Power.of(d)
    val live = st.prices?.offers?.filter { it.inStock && it.condition == "new" }?.minByOrNull { it.priceKzt }
    val priceText = live?.let { money(it.priceKzt, snap, settings) } ?: money(snap.msrpKzt(d), snap, settings, approx = true)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(d.shellColor().copy(alpha = 0.35f), MaterialTheme.colorScheme.background))).padding(top = 8.dp, bottom = 16.dp)) {
                if (overrideId == null) IconButton({ nav.popBackStack() }, Modifier.align(Alignment.TopStart)) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) }
                Row(Modifier.align(Alignment.TopEnd)) {
                    IconButton({ vm.toggleCompare(d.id) }) { Icon(if (settings?.compare?.contains(d.id) == true) Icons.Rounded.CheckCircle else Icons.Rounded.CompareArrows, stringResource(R.string.cd_compare)) }
                    IconButton({ vm.toggleFavorite(d.id) }) { Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(if (fav) R.string.cd_unfavorite else R.string.cd_favorite), tint = MaterialTheme.colorScheme.primary) }
                }
                Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Silhouette(d, Modifier.fillMaxWidth(0.85f).sharedDevice("sil-${d.id}"))
                    PriceSticker(stringResource(R.string.detail_from, priceText), Modifier.padding(top = 8.dp), angle = -3f)
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(d.title(), style = MaterialTheme.typography.headlineMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    Pill(str("status_${d.status}")); Pill(str("cat_${d.cat}")); if (d.est) Pill(stringResource(R.string.detail_estimate), color = MaterialTheme.colorScheme.tertiaryContainer, onColor = MaterialTheme.colorScheme.onTertiaryContainer)
                }
                // Ключевые цифры
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    KeyNum("${d.scr.inches}″", d.scr.type)
                    KeyNum(d.g?.let { "$it" } ?: "—", stringResource(R.string.spec_weight))
                    KeyNum(d.hrs ?: "—", stringResource(R.string.spec_runtime))
                    KeyNum("$power/10", stringResource(R.string.detail_power))
                }
            }
        }
        item {
            SectionTitle(stringResource(R.string.detail_power))
            Column(Modifier.padding(horizontal = 20.dp)) {
                PowerMeter(power, height = 26)
                Text(when { d.perf == 0 && d.id == "ps-portal" -> stringResource(R.string.detail_power_streaming); d.perf == 0 && d.cat == "fpga" -> stringResource(R.string.detail_power_fpga); else -> stringResource(R.string.detail_power_explain, power, d.perf) },
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp).clickable { nav.navigate("info/how") })
            }
        }
        item { SectionTitle(stringResource(R.string.detail_runs)) }
        items(Platforms.KEYS.indices.toList()) { i ->
            val s = d.score(i)
            ListItem(
                headlineContent = { Text(str("pf_${Platforms.KEYS[i]}")) },
                supportingContent = { Text(str(platformNote(d, i)) + if (s == 1) " · " + str("note_partial") else "") },
                leadingContent = { ScoreDot(s) },
                trailingContent = { Text(str("score_$s"), style = MaterialTheme.typography.labelLarge) },
            )
        }
        item {
            val games = snap.games.map { it to FpsEstimator.estimate(d, it) }.filter { it.second != Fps.No }.take(12)
            if (games.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(games) { (g, f) -> AssistChip({}, { Text("${g.n} · " + when (f) { Fps.Native -> str("fps_native"); Fps.Stream -> str("fps_stream"); is Fps.Value -> str("fps_value", f.fps); Fps.No -> str("fps_no") }) }) }
            }
        }
        item {
            SectionTitle(stringResource(R.string.detail_where_buy)) { TextButton({ nav.navigate("buy/${d.id}") }) { Text(stringResource(R.string.action_all)) } }
            if (st.loading) Skeleton(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp))
            else {
                val offers = st.prices?.offers.orEmpty().take(3)
                if (offers.isEmpty()) Text(stringResource(R.string.buy_no_offers), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                offers.forEach { o ->
                    val store = snap.stores.find { it.id == o.storeId }
                    ListItem(headlineContent = { Text(store?.name ?: o.storeId) }, supportingContent = { Text(o.title ?: "", maxLines = 1) },
                        trailingContent = { PriceSticker(money(o.priceKzt, snap, settings), angle = 0f) }, modifier = Modifier.clickable { nav.navigate("buy/${d.id}") })
                }
                Button({ nav.navigate("buy/${d.id}") }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { Icon(Icons.Rounded.ShoppingBag, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.detail_where_buy)) }
            }
        }
        item {
            SectionTitle(stringResource(R.string.detail_history))
            val h = st.history
            if (h == null || h.points.size < 2) Text(stringResource(R.string.history_empty), Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Column(Modifier.padding(horizontal = 20.dp)) {
                LineChart(h.points.map { it.minKzt }, h.median90.takeIf { it > 0 }, Modifier.fillMaxWidth().height(140.dp), stringResource(R.string.detail_history))
                Text(stringResource(R.string.history_median30) + ": " + money(h.median30, snap, settings) + " · " + stringResource(R.string.history_median90) + ": " + money(h.median90, snap, settings), style = MaterialTheme.typography.bodySmall)
                if (h.points.last().minKzt < h.median90 * 0.95) Pill(stringResource(R.string.history_below), Modifier.padding(top = 6.dp), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
            }
        }
        item {
            SectionTitle(stringResource(R.string.detail_specs))
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spec(R.string.spec_brand, d.brand); Spec(R.string.spec_year, "${d.year}"); Spec(R.string.spec_os, d.os); Spec(R.string.spec_chip, d.chip)
                d.ram?.let { Spec(R.string.spec_ram, stringResource(R.string.unit_gb, if (it < 1) "${(it * 1024).toInt()} MB" else it.toString().removeSuffix(".0"))) }
                Spec(R.string.spec_storage, d.rom)
                Spec(R.string.spec_screen, listOfNotNull(stringResource(R.string.unit_inch, d.scr.inches.toString()), d.scr.res, d.scr.type, d.scr.hz?.let { stringResource(R.string.unit_hz, it) }, d.scr.nits?.let { "$it nits" }).joinToString(" · "))
                d.g?.let { Spec(R.string.spec_weight, stringResource(R.string.unit_g, it)) }
                Spec(R.string.spec_battery, listOfNotNull(d.wh?.let { stringResource(R.string.unit_wh, it.toString().removeSuffix(".0")) }, d.mah?.let { stringResource(R.string.unit_mah, it) }).joinToString(" · ").ifEmpty { "—" })
                d.hrs?.let { Spec(R.string.spec_runtime, stringResource(R.string.unit_hours, it)) }
                Spec(R.string.spec_tv, str(when (d.tv) { "yes" -> "yes"; "no" -> "no"; else -> "unknown" }))
                Spec(R.string.detail_ease, "●".repeat(d.ease) + "○".repeat(3 - d.ease))
                if (d.variants.size > 1) Spec(R.string.detail_variants, d.variants.joinToString("\n") { "${it.n} — $" + it.usd.toString().removeSuffix(".0") })
                else Spec(R.string.detail_msrp, d.variants.joinToString { "$" + it.usd.toString().removeSuffix(".0") + if (it.used) " (б/у)" else "" })
            }
        }
        item {
            SectionTitle(stringResource(R.string.detail_firmware))
            Column(Modifier.padding(horizontal = 20.dp)) {
                Pill(str("fw_${d.fw.s}"), color = MaterialTheme.colorScheme.tertiaryContainer, onColor = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(str("fw_m_${d.fw.m}"), Modifier.padding(top = 6.dp))
                Text(stringResource(R.string.fw_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        item {
            Row(Modifier.padding(horizontal = 12.dp)) {
                TagList(stringResource(R.string.detail_pros), d.pros.map { str("pro_$it") }, Icons.Rounded.AddCircle, Modifier.weight(1f))
                TagList(stringResource(R.string.detail_cons), d.cons.map { str("con_$it") }, Icons.Rounded.RemoveCircle, Modifier.weight(1f))
            }
        }
        item {
            val fits = buildList {
                if (d.score(0) + d.score(1) + d.score(2) >= 4) add("fit_who_pc"); if (d.score(5) == 2 && d.score(9) >= 1) add("fit_who_retro")
                if (d.cat == "nintendo") add("fit_who_nintendo"); if (d.score(12) == 2 && d.perf == 0) add("fit_who_stream")
                if (d.scr.inches < 5 || (d.g ?: 999) < 300) add("fit_who_pocket"); if (d.minUsd < 200) add("fit_who_budget"); if (d.tv == "yes") add("fit_who_tv")
            }
            val notFits = buildList {
                if ((d.g ?: 0) > 700) add("notfit_heavy"); if (d.minUsd > 900) add("notfit_pricey"); if (Power.of(d) < 6 && d.cat != "nintendo") add("notfit_weak")
                if (d.score(0) == 0 && d.score(1) == 0) add("notfit_nopc"); if (d.perf == 0 && d.score(12) == 2) add("notfit_stream"); if (d.ease == 1) add("notfit_setup")
            }
            Row(Modifier.padding(horizontal = 12.dp)) {
                TagList(stringResource(R.string.detail_fits), fits.map { str(it) }, Icons.Rounded.ThumbUp, Modifier.weight(1f))
                TagList(stringResource(R.string.detail_not_fits), notFits.map { str(it) }, Icons.Rounded.ThumbDown, Modifier.weight(1f))
            }
        }
        item {
            val similar = snap.devices.filter { it.id != d.id && it.cat == d.cat }.sortedBy { Math.abs(it.perf - d.perf) + Math.abs(it.minUsd - d.minUsd) / 10 }.take(6)
            SectionTitle(stringResource(R.string.detail_similar))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(similar, key = { "sim-" + it.id }) { s ->
                    DeviceCard(s, money(snap.msrpKzt(s), snap, settings, approx = true), favs.any { it.deviceId == s.id }, { nav.navigate("detail/${s.id}") }, { vm.toggleFavorite(s.id) }, Modifier.width(190.dp), compact = true)
                }
            }
        }
        item { SectionTitle(stringResource(R.string.detail_sources)) }
        items(d.src) { s ->
            ListItem(headlineContent = { Text(s.t) }, supportingContent = { Text(stringResource(R.string.detail_checked, d.chk)) },
                trailingContent = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) }, modifier = Modifier.clickable { runCatching { uri.openUri(s.u) } })
        }
    }
}

@Composable private fun KeyNum(v: String, label: String) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Text(v, style = MaterialTheme.typography.titleLarge); Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable fun Spec(label: Int, value: String) = Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
    Text(stringResource(label), Modifier.weight(0.4f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    Text(value, Modifier.weight(0.6f), style = MaterialTheme.typography.bodyMedium)
}

@Composable fun TagList(title: String, items: List<String>, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Surface(modifier.padding(6.dp), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            items.forEach { t -> Row(Modifier.padding(top = 6.dp)) { Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(6.dp)); Text(t, style = MaterialTheme.typography.bodySmall) } }
        }
    }
}
