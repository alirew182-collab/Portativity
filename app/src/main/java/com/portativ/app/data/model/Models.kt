package com.portativ.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable @Immutable
data class Names(val ru: String? = null, val en: String, val zh: String? = null) {
    fun forLang(lang: String) = when (lang) { "ru", "kk" -> ru ?: en; "zh" -> zh ?: en; else -> en }
    /** Поисковые запросы на языке магазина. */
    fun query(lang: String) = when (lang) { "zh" -> (zh ?: en) + " 掌机"; "ru" -> ru ?: en; else -> en }.replace(Regex("\\(.*?\\)"), "").trim()
    fun all() = listOfNotNull(ru, en, zh)
}

@Serializable @Immutable
data class Screen(@SerialName("in") val inches: Double, val res: String, val type: String, val hz: Int? = null, val nits: Int? = null)

@Serializable @Immutable
data class Firmware(val s: String, val m: String)

@Serializable @Immutable
data class Variant(val n: String, val usd: Double, val used: Boolean = false)

@Serializable @Immutable
data class Source(val t: String, val u: String)

@Serializable @Immutable
data class Device(
    val id: String,
    val n: Names,
    val brand: String,
    val cat: String,
    val year: Int,
    val status: String,
    val os: String,
    val chip: String,
    val ram: Double? = null,
    val rom: String,
    val scr: Screen,
    val g: Int? = null,
    val wh: Double? = null,
    val mah: Int? = null,
    val hrs: String? = null,
    val tv: String,
    val perf: Int,
    val p: String,
    val ease: Int,
    val fw: Firmware,
    val pros: List<String> = emptyList(),
    val cons: List<String> = emptyList(),
    @SerialName("var") val variants: List<Variant> = emptyList(),
    val src: List<Source> = emptyList(),
    val chk: String,
    val est: Boolean = false,
) {
    fun score(platform: Int): Int = p.getOrNull(platform)?.digitToIntOrNull() ?: 0
    val minUsd: Double get() = variants.minOfOrNull { it.usd } ?: 0.0
    val usedOnly: Boolean get() = status == "used"
    /** Часы автономности: середина диапазона «3–12». */
    val hoursMid: Double? get() = hrs?.let { h -> Regex("[\\d.]+").findAll(h).map { it.value.toDouble() }.toList().takeIf { it.isNotEmpty() }?.average() }
}

@Serializable
data class DevicesFile(val version: Int = 1, val platforms: List<String> = emptyList(), val devices: List<Device>)

@Serializable @Immutable
data class Store(
    val id: String, val name: String, val group: String, val country: String, val lang: String, val cur: String,
    val kz: String, val proxy: Boolean, val days: String, val warranty: String, val returns: String,
    val search: String, val app: String? = null, val method: String,
)

@Serializable
data class StoresFile(val stores: List<Store>)

@Serializable @Immutable
data class Game(val id: String, val n: String, val a: List<String> = emptyList(), val pf: List<Int>, val req: Int)

@Serializable
data class GamesFile(val games: List<Game>)

@Serializable @Immutable
data class Offer(
    val storeId: String, val title: String? = null, val url: String, val price: Double, val currency: String,
    val priceKzt: Double, val condition: String = "new", val inStock: Boolean = true, val seller: String? = null,
    val rating: Double? = null, val confidence: Double = 1.0, val seenAt: String,
)

@Serializable
data class PricesResp(val deviceId: String, val offers: List<Offer> = emptyList(), val updatedAt: String? = null)

@Serializable @Immutable
data class PricePoint(val day: String, val minKzt: Double, val medianKzt: Double)

@Serializable
data class HistoryResp(val deviceId: String, val points: List<PricePoint> = emptyList(), val median30: Double = 0.0, val median90: Double = 0.0)

@Serializable @Immutable
data class Deal(val deviceId: String, val storeId: String, val priceKzt: Double, val url: String, val median90: Double? = null, val dropPct: Int = 0)

@Serializable
data class DealsResp(val deals: List<Deal> = emptyList())

@Serializable @Immutable
data class NewsItem(val id: String, val title: String, val url: String, val source: String, val lang: String, val publishedAt: String, val deviceIds: List<String> = emptyList())

@Serializable
data class NewsResp(val items: List<NewsItem> = emptyList())

@Serializable
data class RatesResp(val base: String = "KZT", val date: String? = null, val source: String? = null, val rates: Map<String, Double> = emptyMap())

@Serializable
data class DevicesResp(val devices: List<Device>, val updatedAt: String? = null)

@Serializable
data class Customs(val dutyFreeEur: Double = 200.0, val dutyFreeKg: Double = 31.0, val dutyRate: Double = 0.15, val dutyMinEurPerKg: Double = 2.0, val vatRate: Double = 0.0, val source: String = "", val checked: String = "2026-12-11")

@Serializable
data class MetaResp(val updatedAt: Map<String, String?> = emptyMap(), val customs: Customs = Customs())
