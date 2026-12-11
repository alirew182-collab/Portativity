package com.portativ.app.domain

import com.portativ.app.data.model.Customs
import com.portativ.app.data.model.Device
import com.portativ.app.data.model.Game
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

object Platforms {
    val KEYS = listOf("pc_aaa", "pc_indie", "gamepass", "switch2", "switch1", "retro", "ps1", "n64_dc_psp", "ds_3ds", "ps2_gc_wii", "vita", "ps3_x360", "ps5_stream", "android")
    const val PC_AAA = 0; const val PC_INDIE = 1; const val GAMEPASS = 2; const val SWITCH2 = 3; const val SWITCH1 = 4; const val RETRO = 5
    const val PS2 = 9; const val PS3 = 11; const val PS5 = 12; const val ANDROID = 13
}

object Power {
    /** Мощность 1–10 = round(10·√(perf/300)). perf — индекс GPU, Steam Deck = 100. */
    fun of(perf: Int): Int = if (perf <= 0) 1 else (10 * sqrt(perf / 300.0)).roundToInt().coerceIn(1, 10)
    fun of(d: Device) = of(d.perf)
}

sealed interface Fps {
    data object Native : Fps
    data object Stream : Fps
    data class Value(val fps: Int) : Fps
    data object No : Fps
}

object FpsEstimator {
    /** ≈ FPS игры на консоли: 30·perf/req (макс. 120). Nintendo на своём железе — нативно, PS5/облако — стрим. */
    fun estimate(d: Device, g: Game): Fps {
        val best = g.pf.maxOfOrNull { d.score(it) } ?: 0
        if (best == 0) return Fps.No
        if (d.cat == "nintendo" && g.pf.any { (it == Platforms.SWITCH1 || it == Platforms.SWITCH2) && d.score(it) == 2 }) return Fps.Native
        if (g.req == 0) return if (best >= 1) Fps.Native else Fps.No
        val local = g.pf.filter { it != Platforms.PS5 && it != Platforms.GAMEPASS }.maxOfOrNull { d.score(it) } ?: 0
        if (local == 0) return Fps.Stream
        val fps = (30.0 * d.perf / g.req).coerceAtMost(120.0)
        if (fps < 20) return if (best == 2 && (Platforms.PS5 in g.pf && d.score(Platforms.PS5) > 0 || Platforms.GAMEPASS in g.pf && d.score(Platforms.GAMEPASS) > 0)) Fps.Stream else Fps.No
        return Fps.Value((fps / 5).roundToInt() * 5)
    }
}

data class Landed(val item: Double, val shipping: Double, val proxy: Double, val duty: Double, val vat: Double) {
    val total get() = item + shipping + proxy + duty + vat
}

object LandedCalc {
    val SHIPPING_USD_PER_KG = mapOf("KZ" to 0.0, "RU" to 6.0, "CN" to 8.0, "US" to 15.0, "DE" to 14.0, "GB" to 15.0, "FR" to 14.0, "IT" to 14.0, "ES" to 14.0, "AT" to 14.0, "JP" to 16.0, "KR" to 14.0, "SG" to 14.0, "AE" to 12.0, "TR" to 10.0, "IN" to 12.0)

    /** Та же формула, что на бэкенде (backend/src/landed.ts). */
    fun kz(
        priceKzt: Double, storeCountry: String, needsProxy: Boolean, weightKg: Double, eurKzt: Double, usdKzt: Double,
        customs: Customs = Customs(), shippingKzt: Double? = null, proxyPct: Double = 8.0, proxyFixedUsd: Double = 3.0,
    ): Landed {
        if (storeCountry == "KZ") return Landed(priceKzt, 0.0, 0.0, 0.0, 0.0)
        val kg = max(1.0, ceil(weightKg + 0.3))
        val shipping = shippingKzt ?: ((SHIPPING_USD_PER_KG[storeCountry] ?: 15.0) * kg * usdKzt)
        val proxy = if (needsProxy) priceKzt * proxyPct / 100 + proxyFixedUsd * usdKzt else 0.0
        val overEur = max(0.0, priceKzt / eurKzt - customs.dutyFreeEur)
        val overKg = max(0.0, weightKg - customs.dutyFreeKg)
        val duty = max(overEur * customs.dutyRate, overKg * customs.dutyMinEurPerKg) * eurKzt
        val vat = (priceKzt + shipping) * customs.vatRate
        return Landed(priceKzt, shipping, proxy, duty, vat)
    }
}

/** Эвристика размера по диагонали. */
enum class SizeClass { POCKET, MEDIUM, LARGE }
fun Device.sizeClass(): SizeClass = when { scr.inches < 4.6 -> SizeClass.POCKET; scr.inches <= 6.5 -> SizeClass.MEDIUM; else -> SizeClass.LARGE }

fun clamp01(x: Double) = min(1.0, max(0.0, x))
