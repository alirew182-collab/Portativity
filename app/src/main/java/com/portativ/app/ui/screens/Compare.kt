package com.portativ.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.data.model.Device
import com.portativ.app.domain.Platforms
import com.portativ.app.domain.Power
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

private data class Row3(val label: String, val values: List<String>, val best: Int?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ds = settings?.compare.orEmpty().mapNotNull { snap.device(it) }
    var onlyDiff by remember { mutableStateOf(false) }
    Scaffold(topBar = { TopAppBar({ Text(stringResource(R.string.compare_title)) }, navigationIcon = { IconButton({ nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back)) } }) }) { pad ->
        if (ds.size < 2) { Box(Modifier.padding(pad)) { EmptyState(stringResource(R.string.compare_pick)) }; return@Scaffold }
        fun <T : Comparable<T>> best(vals: List<T?>, max: Boolean): Int? { val v = vals.withIndex().filter { it.value != null }; if (v.size < 2) return null; return (if (max) v.maxByOrNull { it.value!! } else v.minByOrNull { it.value!! })?.index }
        val rows = buildList {
            add(Row3(str("detail_power"), ds.map { "${Power.of(it)}/10" }, best(ds.map { it.perf }, true)))
            add(Row3(str("sort_price"), ds.map { money(snap.msrpKzt(it), snap, settings, approx = true) }, best(ds.map { it.minUsd }, false)))
            add(Row3(str("spec_screen"), ds.map { "${it.scr.inches}″ ${it.scr.type} ${it.scr.hz ?: ""}" }, best(ds.map { it.scr.inches }, true)))
            add(Row3(str("spec_weight"), ds.map { it.g?.let { g -> "$g g" } ?: "—" }, best(ds.map { it.g }, false)))
            add(Row3(str("spec_battery"), ds.map { it.hrs ?: "—" }, best(ds.map { it.hoursMid }, true)))
            add(Row3(str("spec_tv"), ds.map { str(if (it.tv == "yes") "yes" else if (it.tv == "no") "no" else "unknown") }, null))
            add(Row3(str("spec_os"), ds.map { it.os }, null))
            add(Row3(str("spec_chip"), ds.map { it.chip }, null))
            add(Row3(str("detail_firmware"), ds.map { str("fw_${it.fw.s}") }, null))
            Platforms.KEYS.forEachIndexed { i, k -> add(Row3(str("pf_$k"), ds.map { str("score_${it.score(i)}") }, best(ds.map { it.score(i) }, true).takeIf { ds.map { d -> d.score(i) }.distinct().size > 1 })) }
        }.filter { !onlyDiff || it.values.distinct().size > 1 }
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Switch(onlyDiff, { onlyDiff = it }); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.compare_only_diff))
            }
            val colors = ds.map { it.shellColor() }
            fun norm(xs: List<Double>, invert: Boolean = false): List<Double> { val mx = xs.max().takeIf { it > 0 } ?: 1.0; return xs.map { if (invert) (mx - it) / mx * 0.9 + 0.1 else it / mx } }
            val axes = listOf(str("detail_power"), str("sort_value"), str("sort_battery"), str("spec_screen"), str("sort_weight"), str("detail_runs"))
            val series = listOf(
                norm(ds.map { it.perf.toDouble() }), norm(ds.map { Power.of(it) / Math.max(1.0, it.minUsd) }), norm(ds.map { it.hoursMid ?: 0.0 }),
                norm(ds.map { it.scr.inches }), norm(ds.map { (it.g ?: 600).toDouble() }, invert = true), norm(ds.map { it.p.sumOf { c -> c.digitToInt() }.toDouble() }),
            )
            RadarChart(axes, ds.indices.map { i -> colors[i] to series.map { it[i] } }, Modifier.fillMaxWidth().height(280.dp).padding(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Column(Modifier.width(150.dp)) {
                    Box(Modifier.height(92.dp))
                    rows.forEach { r -> Text(r.label, Modifier.height(44.dp).padding(start = 16.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                ds.forEachIndexed { i, d ->
                    Column(Modifier.width(150.dp)) {
                        Column(Modifier.height(92.dp).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.height(48.dp)) { Silhouette(d, Modifier.fillMaxHeight()) }
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(d.title(), style = MaterialTheme.typography.labelLarge, maxLines = 2, modifier = Modifier.weight(1f)); IconButton({ vm.toggleCompare(d.id) }, Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, null) } }
                        }
                        rows.forEach { r ->
                            val isBest = r.best == i
                            Text(r.values[i], Modifier.height(44.dp).fillMaxWidth().padding(2.dp).then(if (isBest) Modifier.background(colors[i].copy(alpha = 0.18f), MaterialTheme.shapes.small) else Modifier).padding(6.dp),
                                style = MaterialTheme.typography.bodySmall, fontWeight = if (isBest) FontWeight.Bold else FontWeight.Normal, maxLines = 2)
                        }
                    }
                }
            }
            SectionTitle(stringResource(R.string.compare_verdict))
            ds.forEachIndexed { i, d ->
                val wins = rows.filter { it.best == i }.map { it.label }
                if (wins.isNotEmpty()) Text(stringResource(R.string.compare_best_for, d.title(), wins.take(5).joinToString(", ")), Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
