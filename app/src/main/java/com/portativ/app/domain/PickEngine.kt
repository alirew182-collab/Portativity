package com.portativ.app.domain

import com.portativ.app.data.model.Customs
import com.portativ.app.data.model.Device
import com.portativ.app.data.model.Game
import com.portativ.app.data.model.RatesResp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class Priority { CHEAP, BALANCE, MAX }
enum class BuyMode { KZ, CHINA, USED, ABROAD }
enum class Place { ANY, HOME, COMMUTE, BED }

data class PickParams(
    val platforms: Set<Int> = emptySet(),
    val games: Set<String> = emptySet(),
    val budgetKzt: Double = 300_000.0,
    val priority: Priority = Priority.BALANCE,
    val size: SizeClass? = null,
    val needTv: Boolean = false,
    val kid: Boolean = false,
    val allowFlash: Boolean = true,
    val allowUsed: Boolean = false,
    val buyMode: BuyMode = BuyMode.KZ,
    val place: Place = Place.ANY,
    val hours: Double? = null,
    val quiet: Boolean = false,
    val setupOk: Boolean = true,
)

/** Код причины/предупреждения + аргументы; текст подставляет UI из ресурсов (никаких строк в домене). */
data class Note(val code: String, val args: List<Any> = emptyList())

data class PickResult(
    val device: Device,
    val match: Int,
    val priceKzt: Double,
    val approxPrice: Boolean,
    val coverage: Double,
    val reasons: List<Note>,
    val warnings: List<Note>,
)

data class Pair2(val a: Device, val b: Device, val coverage: Int, val priceKzt: Double)

data class PickOutput(val results: List<PickResult>, val moreMoney: PickResult?, val extraKzt: Double, val pair: Pair2?)

class PickEngine(private val rates: RatesResp, private val customs: Customs = Customs()) {
    private val usd get() = rates.rates["USD"] ?: 470.0
    private val eur get() = rates.rates["EUR"] ?: 510.0

    /** Цена по режиму покупки (≈ по MSRP, если нет живой цены). */
    fun price(d: Device, mode: BuyMode, live: Map<String, Double> = emptyMap()): Pair<Double, Boolean> {
        live[d.id]?.let { if (mode == BuyMode.KZ) return it to false }
        val base = d.minUsd * usd
        val w = (d.g ?: 500) / 1000.0
        val importBrand = d.cat in setOf("android", "linux") || d.brand in setOf("AYANEO", "GPD", "OneXPlayer")
        val v = when {
            d.usedOnly || mode == BuyMode.USED -> if (d.variants.any { it.used }) base else base * 0.7
            mode == BuyMode.CHINA && importBrand -> LandedCalc.kz(base, "CN", false, w, eur, usd, customs).total
            mode == BuyMode.CHINA -> LandedCalc.kz(base * 1.05, "CN", true, w, eur, usd, customs).total
            mode == BuyMode.ABROAD -> LandedCalc.kz(base, "US", false, w, eur, usd, customs).total
            importBrand -> LandedCalc.kz(base, "CN", false, w, eur, usd, customs).total
            else -> base
        }
        return v to true
    }

    private fun platformsFor(p: PickParams, games: List<Game>): Map<Int, Double> {
        val m = mutableMapOf<Int, Double>()
        p.platforms.forEach { m[it] = 1.0 }
        return m
    }

    /** Покрытие 0..1: платформы (среднее score/2) + игры (лучшая платформа игры). */
    fun coverage(d: Device, p: PickParams, games: List<Game>): Double {
        val parts = mutableListOf<Double>()
        p.platforms.forEach { parts += d.score(it) / 2.0 }
        games.filter { it.id in p.games }.forEach { g ->
            parts += when (val f = FpsEstimator.estimate(d, g)) { Fps.Native -> 1.0; Fps.Stream -> 0.6; is Fps.Value -> if (f.fps >= 30) 1.0 else 0.6; Fps.No -> 0.0 }
        }
        return if (parts.isEmpty()) 0.0 else parts.average()
    }

    fun run(devices: List<Device>, games: List<Game>, p: PickParams, live: Map<String, Double> = emptyMap()): PickOutput {
        if (p.platforms.isEmpty() && p.games.isEmpty()) return PickOutput(emptyList(), null, 0.0, null)
        val pool = devices.filter { (p.allowUsed || p.buyMode == BuyMode.USED || !it.usedOnly) }
        val scored = pool.map { score(it, p, games, live) }.sortedWith(compareByDescending<PickResult> { it.match }.thenBy { it.priceKzt })
        val within = scored.filter { it.priceKzt <= p.budgetKzt * 1.05 }
        val results = (within.ifEmpty { scored }).take(10)
        val top = results.firstOrNull()
        val more = scored.filter { top != null && it.priceKzt > p.budgetKzt && it.priceKzt <= p.budgetKzt * 1.6 && it.coverage > top.coverage + 0.05 }
            .maxByOrNull { it.match }
        val pair = if (top != null && top.coverage < 0.99) bestPair(pool, p, games, live) else null
        return PickOutput(results, more, more?.let { it.priceKzt - p.budgetKzt } ?: 0.0, pair)
    }

    fun score(d: Device, p: PickParams, games: List<Game>, live: Map<String, Double> = emptyMap()): PickResult {
        val (price, approx) = price(d, p.buyMode, live)
        val cov = coverage(d, p, games)
        val reasons = mutableListOf<Note>()
        val warns = mutableListOf<Note>()
        val good = p.platforms.filter { d.score(it) == 2 }
        val part = p.platforms.filter { d.score(it) == 1 }
        val none = p.platforms.filter { d.score(it) == 0 }
        if (good.isNotEmpty()) reasons += Note("reason_covers", listOf(good))
        if (part.isNotEmpty()) warns += Note("warn_partial", listOf(part))
        if (none.isNotEmpty()) warns += Note("warn_missing", listOf(none))
        val gamesOk = games.filter { it.id in p.games && FpsEstimator.estimate(d, it) != Fps.No }
        if (gamesOk.isNotEmpty()) reasons += Note("reason_games", listOf(gamesOk.map { it.n }))

        // Цена: 1 в бюджете, линейно падает до 0 при +50 %. Приоритет меняет вес.
        val priceScore = if (price <= p.budgetKzt) 1.0 - 0.3 * (price / p.budgetKzt) else clamp01(1 - (price - p.budgetKzt) / (p.budgetKzt * 0.5)) * 0.5
        if (price <= p.budgetKzt) reasons += Note("reason_budget", listOf(price)) else warns += Note("warn_over_budget", listOf(price - p.budgetKzt))

        val sizeWanted = p.size ?: when (p.place) { Place.COMMUTE -> SizeClass.POCKET; Place.BED -> SizeClass.MEDIUM; else -> null }
        val sizeScore = when {
            sizeWanted == null -> 1.0
            d.sizeClass() == sizeWanted -> 1.0
            abs(d.sizeClass().ordinal - sizeWanted.ordinal) == 1 -> 0.5
            else -> 0.0
        }
        if (sizeWanted != null && sizeScore == 1.0) reasons += Note("reason_size", listOf(d.scr.inches, d.g ?: 0))
        val heavy = (d.g ?: 0) > 700
        if (heavy && (p.place == Place.BED || p.place == Place.COMMUTE)) warns += Note("warn_heavy")

        var extra = 0.0; var extraN = 0
        val needTv = p.needTv || p.place == Place.HOME
        if (needTv) { extraN++; if (d.tv == "yes") { extra += 1.0; reasons += Note("reason_tv") } else if (d.tv == "no") warns += Note("warn_no_tv") else extra += 0.5 }
        p.hours?.let { h -> extraN++; val m = d.hoursMid; if (m != null && m >= h) { extra += 1.0; reasons += Note("reason_battery", listOf(d.hrs ?: "")) } else if (m != null) { extra += m / h; warns += Note("warn_battery", listOf(h)) } else extra += 0.5 }
        if (p.kid || !p.setupOk) { extraN++; extra += (d.ease - 1) / 2.0; if (d.ease == 3) reasons += Note("reason_easy") else if (p.kid) warns += Note("warn_kid") }
        if (p.quiet) { extraN++; val noisy = d.cat == "pc" && d.perf > 120; extra += if (noisy) 0.2 else 1.0; if (noisy) warns += Note("warn_noisy") }
        val extraScore = if (extraN == 0) 1.0 else extra / extraN

        val needsFlash = d.fw.m in setOf("rcm", "modchip", "exploit") && p.platforms.any { d.score(it) > 0 && it != Platforms.SWITCH1 && it != Platforms.SWITCH2 && d.cat in setOf("nintendo", "sony") }
        var penalty = 0.0
        if (needsFlash && !p.allowFlash) { penalty += 0.15; warns += Note("warn_needs_flash") }
        if (p.kid && d.fw.s != "no" && needsFlash) penalty += 0.05
        if (d.usedOnly || p.buyMode == BuyMode.USED) warns += Note("warn_used")
        if (p.buyMode != BuyMode.KZ && p.buyMode != BuyMode.USED) warns += Note("warn_import")

        val powerScore = Power.of(d) / 10.0
        val w = when (p.priority) { Priority.CHEAP -> doubleArrayOf(0.55, 0.25, 0.08, 0.12, 0.0); Priority.BALANCE -> doubleArrayOf(0.6, 0.15, 0.1, 0.15, 0.0); Priority.MAX -> doubleArrayOf(0.5, 0.08, 0.07, 0.1, 0.25) }
        val total = w[0] * cov + w[1] * priceScore + w[2] * sizeScore + w[3] * extraScore + w[4] * powerScore - penalty
        if (p.priority == Priority.MAX) reasons += Note("reason_power", listOf(Power.of(d)))
        return PickResult(d, (clamp01(total) * 100).roundToInt(), price, approx, cov, reasons, warns)
    }

    /** Лучшая пара: максимум покрытия по max(score) двух консолей при сумме ≤ бюджет×1.3. */
    fun bestPair(devices: List<Device>, p: PickParams, games: List<Game>, live: Map<String, Double> = emptyMap(), owned: Device? = null): Pair2? {
        val plats = (p.platforms + games.filter { it.id in p.games }.flatMap { it.pf }).toSet()
        if (plats.isEmpty()) return null
        val cand = devices.filter { !it.usedOnly || p.allowUsed }
        val prices = cand.associate { it.id to price(it, p.buyMode, live).first }
        var best: Pair2? = null
        val firsts = if (owned != null) listOf(owned) else cand
        for (a in firsts) for (b in cand) {
            if (a.id >= b.id && owned == null || a.id == b.id) continue
            val cov = plats.sumOf { max(a.score(it), b.score(it)) / 2.0 } / plats.size
            val cost = (if (owned != null) 0.0 else prices[a.id]!!) + prices[b.id]!!
            if (cost > p.budgetKzt * 1.3) continue
            val c = (cov * 100).roundToInt()
            if (best == null || c > best.coverage || (c == best.coverage && cost < best.priceKzt)) best = Pair2(a, b, c, cost)
        }
        return best
    }

    /** «Чем отличается от №2». */
    fun diff(a: PickResult, b: PickResult): List<Note> = buildList {
        val dp = a.priceKzt - b.priceKzt
        if (abs(dp) > 1000) add(Note(if (dp < 0) "diff_cheaper" else "diff_pricier", listOf(abs(dp))))
        val pw = Power.of(a.device) - Power.of(b.device)
        if (pw != 0) add(Note(if (pw > 0) "diff_stronger" else "diff_weaker", listOf(abs(pw))))
        val ga = a.device.g; val gb = b.device.g
        if (ga != null && gb != null && abs(ga - gb) >= 30) add(Note(if (ga < gb) "diff_lighter" else "diff_heavier", listOf(abs(ga - gb))))
        val sc = a.device.scr.inches - b.device.scr.inches
        if (abs(sc) >= 0.3) add(Note(if (sc > 0) "diff_bigger" else "diff_smaller", listOf("%.1f".format(abs(sc)))))
    }
}
