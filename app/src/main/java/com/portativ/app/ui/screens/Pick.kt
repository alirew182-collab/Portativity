package com.portativ.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.data.Snapshot
import com.portativ.app.data.prefs.AppSettings
import com.portativ.app.domain.*
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*
import kotlinx.coroutines.launch

/** Текст заметки движка подбора (коды → ресурсы). */
@Composable
fun noteText(n: Note, snap: Snapshot, settings: AppSettings?): String {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val locale = appLocale()
    fun m(v: Double) = com.portativ.app.domain.Money.format(v, settings?.currency ?: "KZT", snap.rates, locale, true)
    val args = n.args.map { a ->
        when {
            a is List<*> && a.firstOrNull() is Int -> a.joinToString(", ") { ctx.str("pf_${Platforms.KEYS[it as Int]}") }
            a is List<*> -> a.joinToString(", ")
            a is Double && n.code in setOf("reason_budget", "warn_over_budget", "diff_cheaper", "diff_pricier") -> m(a)
            a is Double && n.code == "warn_battery" -> "${a.toInt()} ч"
            a is Double -> a.toString().removeSuffix(".0")
            else -> a
        }
    }
    return if (n.code == "reason_size") ctx.str(n.code, args[0], if ((n.args[1] as Int) > 0) "${n.args[1]} g" else "—") else ctx.str(n.code, *args.toTypedArray())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PickScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val p by vm.pickParams.collectAsStateWithLifecycle()
    val out by vm.pick.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val modes = listOf(R.string.pick_mode_wizard, R.string.pick_mode_platforms, R.string.pick_mode_games, R.string.pick_mode_say)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Text(stringResource(R.string.nav_pick), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp))
            SecondaryScrollableTabRow(mode, edgePadding = 12.dp) { modes.forEachIndexed { i, m -> Tab(mode == i, { mode = i }, text = { Text(stringResource(m)) }) } }
        }
        item {
            when (mode) {
                0 -> Wizard(vm, snap, settings) { mode = 1 }
                1 -> PlatformsPick(p) { vm.setPick(it) }
                2 -> GamesPick(snap, p) { vm.setPick(it) }
                else -> SayPick(vm, snap, settings)
            }
        }
        item { Filters(p, snap, settings) { vm.setPick(it) } }
        val o = out
        if (o == null || o.results.isEmpty()) item { EmptyState(stringResource(R.string.pick_empty)) }
        else {
            item { SectionTitle(stringResource(R.string.pick_results)) }
            itemsIndexed(o.results, key = { _, r -> r.device.id }) { i, r ->
                ResultCard(i, r, if (i == 0) o.results.getOrNull(1) else null, snap, settings, nav, Modifier.animateItem())
            }
            o.moreMoney?.let { m -> item { SectionTitle(stringResource(R.string.pick_more_money, money(o.extraKzt, snap, settings, approx = true))); ResultCard(-1, m, null, snap, settings, nav) } }
            o.pair?.let { pr ->
                item {
                    SectionTitle(stringResource(R.string.pick_pair))
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.pick_pair_sub, pr.coverage, money(pr.priceKzt, snap, settings, approx = true)), style = MaterialTheme.typography.bodyMedium)
                            Row(Modifier.padding(top = 8.dp)) {
                                listOf(pr.a, pr.b).forEach { d -> Column(Modifier.weight(1f).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) { Silhouette(d, Modifier.fillMaxWidth()); TextButton({ nav.navigate("detail/${d.id}") }) { Text(d.title()) } } }
                            }
                        }
                    }
                }
            }
            item { Upgrade(vm, snap, settings, p, nav) }
        }
    }
}

@Composable
private fun ResultCard(i: Int, r: PickResult, second: PickResult?, snap: Snapshot, settings: AppSettings?, nav: NavController, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(i == 0) }
    ElevatedCard(onClick = { open = !open }, modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(110.dp)) { Silhouette(r.device, Modifier.fillMaxWidth().sharedDevice("sil-${r.device.id}")) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                if (i >= 0) Text("#${i + 1}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(r.device.title(), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.pick_match, r.match), style = MaterialTheme.typography.labelLarge)
                LinearProgressIndicator({ r.match / 100f }, Modifier.fillMaxWidth().padding(vertical = 4.dp))
                PriceSticker(money(r.priceKzt, snap, settings, approx = r.approxPrice), angle = -2f)
            }
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                if (r.reasons.isNotEmpty()) { Text(stringResource(R.string.pick_why), style = MaterialTheme.typography.titleSmall); r.reasons.forEach { Text("✓ " + noteText(it, snap, settings), style = MaterialTheme.typography.bodySmall) } }
                if (r.warnings.isNotEmpty()) { Text(stringResource(R.string.pick_warnings), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp)); r.warnings.forEach { Text("! " + noteText(it, snap, settings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) } }
                r.device.cons.take(2).forEach { Text("− " + str("con_$it"), style = MaterialTheme.typography.bodySmall) }
                if (second != null) {
                    val diffs = PickEngine(snap.rates, snap.customs).diff(r, second)
                    if (diffs.isNotEmpty()) { Text(stringResource(R.string.pick_vs_second), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp)); Text(diffs.map { noteText(it, snap, settings) }.joinToString(", "), style = MaterialTheme.typography.bodySmall) }
                }
                TextButton({ nav.navigate("detail/${r.device.id}") }) { Text(stringResource(R.string.action_open)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlatformsPick(p: PickParams, set: ((PickParams) -> PickParams) -> Unit) {
    FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Platforms.KEYS.forEachIndexed { i, k -> FilterChip(i in p.platforms, { set { it.copy(platforms = if (i in it.platforms) it.platforms - i else it.platforms + i) } }, { Text(str("pf_$k")) }) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GamesPick(snap: Snapshot, p: PickParams, set: ((PickParams) -> PickParams) -> Unit) {
    FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        snap.games.forEach { g -> FilterChip(g.id in p.games, { set { it.copy(games = if (g.id in it.games) it.games - g.id else it.games + g.id) } }, { Text(g.n) }) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SayPick(vm: AppViewModel, snap: Snapshot, settings: AppSettings?) {
    var text by rememberSaveable { mutableStateOf("") }
    var parsed by remember { mutableStateOf<SayParser.Parsed?>(null) }
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.pick_say_hint)) }, minLines = 2, shape = MaterialTheme.shapes.large)
        Button({ val r = SayParser.parse(text, snap.games, snap.rates, vm.pickParams.value); parsed = r; vm.setPick { r.params } }, Modifier.padding(top = 8.dp)) { Icon(Icons.Rounded.AutoAwesome, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.pick_say_go)) }
        parsed?.let { r ->
            Text(stringResource(R.string.pick_say_understood), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                r.understoodBudget?.let { b -> InputChip(true, { vm.setPick { it.copy(budgetKzt = 1_000_000.0) }; parsed = r.copy(understoodBudget = null) }, { Text(stringResource(R.string.pick_budget_value, money(b, snap, settings))) }, trailingIcon = { Icon(Icons.Rounded.Close, stringResource(R.string.action_clear)) }) }
                vm.pickParams.collectAsStateWithLifecycle().value.platforms.forEach { i -> InputChip(true, { vm.setPick { it.copy(platforms = it.platforms - i) } }, { Text(str("pf_${Platforms.KEYS[i]}")) }, trailingIcon = { Icon(Icons.Rounded.Close, null) }) }
                r.games.forEach { g -> InputChip(true, { vm.setPick { it.copy(games = it.games - g.id) } }, { Text(g.n) }, trailingIcon = { Icon(Icons.Rounded.Close, null) }) }
                if (r.params.place != Place.ANY) AssistChip({}, { Text(str(when (r.params.place) { Place.COMMUTE -> "wiz_where_commute"; Place.BED -> "wiz_where_bed"; else -> "wiz_where_home" })) })
                if (r.params.kid) AssistChip({}, { Text(stringResource(R.string.pick_kid)) })
                if (r.params.buyMode == BuyMode.USED) AssistChip({}, { Text(stringResource(R.string.buy_used)) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filters(p: PickParams, snap: Snapshot, settings: AppSettings?, set: ((PickParams) -> PickParams) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.pick_budget) + ": " + stringResource(R.string.pick_budget_value, money(p.budgetKzt, snap, settings)), style = MaterialTheme.typography.titleSmall)
        Slider(p.budgetKzt.toFloat(), { v -> set { it.copy(budgetKzt = v.toDouble()) } }, valueRange = 30_000f..1_000_000f)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Priority.entries.forEach { pr -> FilterChip(p.priority == pr, { set { it.copy(priority = pr) } }, { Text(str("priority_${pr.name.lowercase()}")) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(p.size == null, { set { it.copy(size = null) } }, { Text(stringResource(R.string.size_any)) })
            SizeClass.entries.forEach { sc -> FilterChip(p.size == sc, { set { it.copy(size = sc) } }, { Text(str("size_${sc.name.lowercase()}")) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(p.needTv, { set { it.copy(needTv = !it.needTv) } }, { Text(stringResource(R.string.pick_tv)) })
            FilterChip(p.kid, { set { it.copy(kid = !it.kid) } }, { Text(stringResource(R.string.pick_kid)) })
            FilterChip(p.allowFlash, { set { it.copy(allowFlash = !it.allowFlash) } }, { Text(stringResource(R.string.pick_flash)) })
            FilterChip(p.allowUsed, { set { it.copy(allowUsed = !it.allowUsed) } }, { Text(stringResource(R.string.pick_used)) })
        }
        Text(stringResource(R.string.pick_buy_mode), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BuyMode.entries.forEach { b -> FilterChip(p.buyMode == b, { set { it.copy(buyMode = b) } }, { Text(str("buy_${b.name.lowercase()}")) }) }
        }
    }
}

@Composable
private fun Upgrade(vm: AppViewModel, snap: Snapshot, settings: AppSettings?, p: PickParams, nav: NavController) {
    var owned by rememberSaveable { mutableStateOf<String?>(settings?.owned?.firstOrNull()) }
    var menu by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.pick_upgrade))
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.pick_upgrade_sub), style = MaterialTheme.typography.bodySmall)
        Box {
            OutlinedButton({ menu = true }) { Text(owned?.let { snap.device(it)?.title() } ?: stringResource(R.string.pick_owned_none)) }
            DropdownMenu(menu, { menu = false }) {
                snap.devices.forEach { d -> DropdownMenuItem({ Text(d.title()) }, { owned = d.id; menu = false; vm.updateSettings { it.copy(owned = listOf(d.id)) } }) }
            }
        }
        val own = owned?.let { snap.device(it) }
        if (own != null) {
            val pr = PickEngine(snap.rates, snap.customs).bestPair(snap.devices, p, snap.games, owned = own)
            pr?.let { Card(onClick = { nav.navigate("detail/${it.b.id}") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(100.dp)) { Silhouette(it.b, Modifier.fillMaxWidth()) }
                    Column(Modifier.padding(start = 12.dp)) { Text("+ " + it.b.title(), style = MaterialTheme.typography.titleMedium); Text(stringResource(R.string.pick_pair_sub, it.coverage, money(it.priceKzt, snap, settings, approx = true)), style = MaterialTheme.typography.bodySmall) }
                }
            } }
        }
    }
}

/** Мастер: 8 карточек-вопросов со свайпом. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Wizard(vm: AppViewModel, snap: Snapshot, settings: AppSettings?, onDone: () -> Unit) {
    val pager = rememberPagerState { 8 }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val p by vm.pickParams.collectAsStateWithLifecycle()
    fun next() { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); scope.launch { if (pager.currentPage < 7) pager.animateScrollToPage(pager.currentPage + 1) else onDone() } }
    Column {
        Text(stringResource(R.string.wiz_step, pager.currentPage + 1, 8) + " · " + stringResource(R.string.wiz_swipe), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 24.dp), pageSpacing = 12.dp, modifier = Modifier.height(330.dp)) { page ->
            Card(Modifier.fillMaxSize(), shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    @Composable fun opt(label: Int, sel: Boolean, act: () -> Unit) = FilledTonalButton({ act(); next() }, Modifier.fillMaxWidth(), colors = if (sel) ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) else ButtonDefaults.filledTonalButtonColors()) { Text(stringResource(label)) }
                    when (page) {
                        0 -> { Text(stringResource(R.string.wiz_q_play), style = MaterialTheme.typography.titleLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Platforms.KEYS.forEachIndexed { i, k -> FilterChip(i in p.platforms, { vm.setPick { it.copy(platforms = if (i in it.platforms) it.platforms - i else it.platforms + i) } }, { Text(str("pf_$k")) }) } }
                            Button({ next() }) { Text(stringResource(R.string.action_next)) } }
                        1 -> { Text(stringResource(R.string.wiz_q_where), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_where_home, p.place == Place.HOME) { vm.setPick { it.copy(place = Place.HOME) } }
                            opt(R.string.wiz_where_commute, p.place == Place.COMMUTE) { vm.setPick { it.copy(place = Place.COMMUTE) } }
                            opt(R.string.wiz_where_bed, p.place == Place.BED) { vm.setPick { it.copy(place = Place.BED) } } }
                        2 -> { Text(stringResource(R.string.wiz_q_hours), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_hours_2, p.hours == 2.0) { vm.setPick { it.copy(hours = 2.0) } }
                            opt(R.string.wiz_hours_4, p.hours == 4.0) { vm.setPick { it.copy(hours = 4.0) } }
                            opt(R.string.wiz_hours_8, p.hours == 6.0) { vm.setPick { it.copy(hours = 6.0) } } }
                        3 -> { Text(stringResource(R.string.wiz_q_hands), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_hands_small, p.size == SizeClass.POCKET) { vm.setPick { it.copy(size = SizeClass.POCKET) } }
                            opt(R.string.wiz_hands_normal, p.size == SizeClass.MEDIUM) { vm.setPick { it.copy(size = SizeClass.MEDIUM) } }
                            opt(R.string.wiz_hands_big, p.size == SizeClass.LARGE) { vm.setPick { it.copy(size = SizeClass.LARGE) } } }
                        4 -> { Text(stringResource(R.string.wiz_q_quiet), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_quiet_yes, p.quiet) { vm.setPick { it.copy(quiet = true) } }
                            opt(R.string.wiz_quiet_no, !p.quiet) { vm.setPick { it.copy(quiet = false) } } }
                        5 -> { Text(stringResource(R.string.wiz_q_who), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_who_me, !p.kid) { vm.setPick { it.copy(kid = false) } }
                            opt(R.string.wiz_who_kid, p.kid) { vm.setPick { it.copy(kid = true, allowFlash = false) } } }
                        6 -> { Text(stringResource(R.string.wiz_q_budget), style = MaterialTheme.typography.titleLarge)
                            Text(money(p.budgetKzt, snap, settings), style = MaterialTheme.typography.headlineMedium)
                            Slider(p.budgetKzt.toFloat(), { v -> vm.setPick { it.copy(budgetKzt = v.toDouble()) } }, valueRange = 30_000f..1_000_000f)
                            Button({ next() }) { Text(stringResource(R.string.action_next)) } }
                        else -> { Text(stringResource(R.string.wiz_q_setup), style = MaterialTheme.typography.titleLarge)
                            opt(R.string.wiz_setup_yes, p.setupOk) { vm.setPick { it.copy(setupOk = true, allowFlash = true) } }
                            opt(R.string.wiz_setup_no, !p.setupOk) { vm.setPick { it.copy(setupOk = false, allowFlash = false) } } }
                    }
                }
            }
        }
    }
}
