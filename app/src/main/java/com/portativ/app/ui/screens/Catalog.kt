package com.portativ.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.portativ.app.R
import com.portativ.app.data.model.Device
import com.portativ.app.domain.Power
import com.portativ.app.ui.*
import com.portativ.app.ui.components.*

val CATEGORIES = listOf("pc", "nintendo", "sony", "android", "linux", "fpga", "other")
val SORTS = listOf("sort_power", "sort_price", "sort_value", "sort_new", "sort_weight", "sort_battery")

fun Device.matchesQuery(q: String): Boolean {
    if (q.isBlank()) return true
    val l = q.lowercase().trim()
    val hay = (n.all() + brand + chip + os).joinToString(" ").lowercase()
    // Простые русские/китайские синонимы для поиска на трёх языках
    val syn = mapOf("свитч" to "switch", "стим" to "steam", "дек" to "deck", "ретроид" to "retroid", "анберник" to "anbernic", "айн" to "ayn", "один" to "odin", "сони" to "sony", "掌机" to "", "任天堂" to "nintendo", "索尼" to "sony")
    val norm = syn.entries.fold(l) { acc, (k, v) -> acc.replace(k, v) }.trim()
    return norm.isEmpty() || norm.split(Regex("\\s+")).all { hay.contains(it) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(vm: AppViewModel, nav: NavController) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var cats by rememberSaveable { mutableStateOf(setOf<String>()) }
    var sort by rememberSaveable { mutableStateOf("sort_power") }
    var tv by rememberSaveable { mutableStateOf(false) }
    var fw by rememberSaveable { mutableStateOf(false) }
    var onSale by rememberSaveable { mutableStateOf(false) }
    var shipsKz by rememberSaveable { mutableStateOf(false) }
    var minPower by rememberSaveable { mutableFloatStateOf(1f) }
    var maxPriceK by rememberSaveable { mutableFloatStateOf(1_000f) }
    var plat by rememberSaveable { mutableIntStateOf(-1) }
    var sheet by remember { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val two = LocalConfiguration.current.screenWidthDp >= 840
    val favIds = favs.map { it.deviceId }.toSet()

    val list = remember(snap.devices, q, cats, sort, tv, fw, onSale, shipsKz, minPower, maxPriceK, plat) {
        snap.devices.asSequence()
            .filter { it.matchesQuery(q) && (cats.isEmpty() || it.cat in cats) }
            .filter { !tv || it.tv == "yes" }.filter { !fw || it.fw.s in setOf("yes", "partial") }
            .filter { !onSale || it.status == "sale" }.filter { !shipsKz || !it.usedOnly }
            .filter { Power.of(it) >= minPower.toInt() && snap.msrpKzt(it) <= maxPriceK * 1000 }
            .filter { plat < 0 || it.score(plat) > 0 }
            .sortedWith(when (sort) {
                "sort_price" -> compareBy { it.minUsd }
                "sort_value" -> compareByDescending { Power.of(it) / Math.max(1.0, it.minUsd) }
                "sort_new" -> compareByDescending { it.year }
                "sort_weight" -> compareBy { it.g ?: 9999 }
                "sort_battery" -> compareByDescending { it.hoursMid ?: 0.0 }
                else -> compareByDescending<Device> { it.perf }
            }).toList()
    }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f)) {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), placeholder = { Text(stringResource(R.string.catalog_search)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true, shape = MaterialTheme.shapes.large,
                trailingIcon = { IconButton({ sheet = true }) { Icon(Icons.Rounded.FilterList, stringResource(R.string.catalog_filters)) } })
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CATEGORIES) { c -> FilterChip(c in cats, { cats = if (c in cats) cats - c else cats + c }, { Text(str("cat_$c")) }) }
            }
            Text(stringResource(R.string.catalog_count, list.size), Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (list.isEmpty()) EmptyState(stringResource(R.string.catalog_empty))
            LazyVerticalGrid(GridCells.Adaptive(170.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.id }) { d ->
                    DeviceCard(d, money(snap.msrpKzt(d), snap, settings, approx = true), d.id in favIds,
                        onClick = { if (two) selected = d.id else nav.navigate("detail/${d.id}") }, onFav = { vm.toggleFavorite(d.id) },
                        modifier = Modifier.animateItem(), compact = true, inCompare = settings?.compare?.contains(d.id) == true, onCompare = { vm.toggleCompare(d.id) })
                }
                if ((settings?.compare?.size ?: 0) >= 2) item(span = { GridItemSpan(maxLineSpan) }) {
                    Button({ nav.navigate("compare") }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.action_compare) + " (${settings?.compare?.size})") }
                }
            }
        }
        if (two) Box(Modifier.weight(1.2f)) {
            val id = selected ?: list.firstOrNull()?.id
            if (id != null) key(id) { DetailPane(vm, nav, id) }
        }
    }

    if (sheet) ModalBottomSheet({ sheet = false }) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.catalog_sort), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SORTS.forEach { s -> FilterChip(sort == s, { sort = s }, { Text(str(s)) }) } }
            Text(stringResource(R.string.catalog_filters), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(tv, { tv = !tv }, { Text(stringResource(R.string.filter_tv)) })
                FilterChip(fw, { fw = !fw }, { Text(stringResource(R.string.filter_firmware)) })
                FilterChip(onSale, { onSale = !onSale }, { Text(stringResource(R.string.filter_in_stock)) })
                FilterChip(shipsKz, { shipsKz = !shipsKz }, { Text(stringResource(R.string.filter_ships_kz)) })
            }
            Text(stringResource(R.string.filter_min_power, minPower.toInt()))
            Slider(minPower, { minPower = it }, valueRange = 1f..10f, steps = 8)
            Text(stringResource(R.string.filter_max_price, money(maxPriceK * 1000.0, snap, settings)))
            Slider(maxPriceK, { maxPriceK = it }, valueRange = 20f..1_000f)
            Text(stringResource(R.string.pick_select_platforms), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.portativ.app.domain.Platforms.KEYS.forEachIndexed { i, k -> FilterChip(plat == i, { plat = if (plat == i) -1 else i }, { Text(str("pf_$k")) }) }
            }
        }
    }
}

@Composable
fun DetailPane(vm: AppViewModel, nav: NavController, id: String) {
    val dvm: com.portativ.app.ui.DetailViewModel = hiltViewModel(key = "detail-$id")
    DetailScreen(vm, nav, dvm, overrideId = id)
}
