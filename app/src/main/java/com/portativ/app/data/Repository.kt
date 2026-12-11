package com.portativ.app.data

import android.content.Context
import com.portativ.app.data.local.AppDatabase
import com.portativ.app.data.local.CacheEntity
import com.portativ.app.data.local.FavoriteEntity
import com.portativ.app.data.model.*
import com.portativ.app.data.remote.PortativApi
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/** Снимок всех данных для UI. source: seed — встроенные данные, cache — сохранённые, live — только что с сервера. */
data class Snapshot(
    val devices: List<Device> = emptyList(),
    val stores: List<Store> = emptyList(),
    val games: List<Game> = emptyList(),
    val rates: RatesResp = RatesResp(),
    val deals: List<Deal> = emptyList(),
    val news: List<NewsItem> = emptyList(),
    val customs: Customs = Customs(),
    val updatedAt: Long = 0,
    val source: String = "seed",
    val offline: Boolean = false,
)

@Singleton
class Repository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val api: PortativApi,
    private val db: AppDatabase,
    val json: Json,
) {
    private val _snap = MutableStateFlow(Snapshot())
    val snapshot: StateFlow<Snapshot> = _snap
    val favorites: Flow<List<FavoriteEntity>> = db.favorites().observe()

    private fun <T> asset(name: String, s: KSerializer<T>): T = ctx.assets.open(name).use { json.decodeFromString(s, it.readBytes().decodeToString()) }

    private suspend fun <T> cached(key: String, s: KSerializer<T>): Pair<T, Long>? =
        db.cache().get(key)?.let { runCatching { json.decodeFromString(s, it.json) to it.updatedAt }.getOrNull() }

    private suspend fun <T> fetch(key: String, s: KSerializer<T>, call: suspend () -> T): T? = runCatching {
        val v = call(); db.cache().put(CacheEntity(key, json.encodeToString(s, v), System.currentTimeMillis())); v
    }.getOrNull()

    /** Первый запуск — встроенные данные; затем кэш Room; затем сеть. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (_snap.value.devices.isEmpty()) {
            val devs = cached("devices", DevicesResp.serializer())
            val rates = cached("rates", RatesResp.serializer())
            _snap.value = Snapshot(
                devices = devs?.first?.devices ?: asset("devices.json", DevicesFile.serializer()).devices,
                stores = cached("stores", StoresFile.serializer())?.first?.stores ?: asset("stores.json", StoresFile.serializer()).stores,
                games = asset("games.json", GamesFile.serializer()).games,
                rates = rates?.first ?: asset("rates_seed.json", RatesResp.serializer()),
                deals = cached("deals", DealsResp.serializer())?.first?.deals ?: emptyList(),
                news = cached("news", NewsResp.serializer())?.first?.items ?: emptyList(),
                customs = cached("meta", MetaResp.serializer())?.first?.customs ?: Customs(),
                updatedAt = devs?.second ?: 0L,
                source = if (devs != null) "cache" else "seed",
            )
        }
    }

    suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        load()
        val devs = fetch("devices", DevicesResp.serializer()) { api.devices() }
        val rates = fetch("rates", RatesResp.serializer()) { api.rates() }
        val stores = fetch("stores", StoresFile.serializer()) { api.stores() }
        val deals = fetch("deals", DealsResp.serializer()) { api.deals() }
        val news = fetch("news", NewsResp.serializer()) { api.news() }
        val meta = fetch("meta", MetaResp.serializer()) { api.meta() }
        val ok = devs != null
        val s = _snap.value
        _snap.value = s.copy(
            devices = devs?.devices?.takeIf { it.isNotEmpty() } ?: s.devices,
            rates = rates?.takeIf { it.rates.isNotEmpty() } ?: s.rates,
            stores = stores?.stores?.takeIf { it.isNotEmpty() } ?: s.stores,
            deals = deals?.deals ?: s.deals, news = news?.items ?: s.news, customs = meta?.customs ?: s.customs,
            updatedAt = if (ok) System.currentTimeMillis() else s.updatedAt, source = if (ok) "live" else s.source, offline = !ok,
        )
        ok
    }

    suspend fun prices(id: String): Pair<PricesResp?, Long> = withContext(Dispatchers.IO) {
        val live = fetch("prices/$id", PricesResp.serializer()) { api.prices(id) }
        if (live != null) live to System.currentTimeMillis() else cached("prices/$id", PricesResp.serializer())?.let { it.first to it.second } ?: (null to 0L)
    }

    suspend fun history(id: String): HistoryResp? = withContext(Dispatchers.IO) {
        fetch("history/$id", HistoryResp.serializer()) { api.history(id) } ?: cached("history/$id", HistoryResp.serializer())?.first
    }

    suspend fun toggleFavorite(id: String) {
        val all = db.favorites().all()
        if (all.any { it.deviceId == id }) db.favorites().delete(id) else db.favorites().put(FavoriteEntity(id))
    }
    suspend fun setTarget(id: String, kzt: Double?) { db.favorites().all().find { it.deviceId == id }?.let { db.favorites().put(it.copy(targetKzt = kzt)) } }
    suspend fun favoritesNow() = db.favorites().all()
    suspend fun saveLast(id: String, kzt: Double) { db.favorites().all().find { it.deviceId == id }?.let { db.favorites().put(it.copy(lastKzt = kzt)) } }
    suspend fun clearCache() { db.cache().clear() }
}
