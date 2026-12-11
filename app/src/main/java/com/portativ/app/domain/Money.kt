package com.portativ.app.domain

import com.portativ.app.data.model.RatesResp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

object Money {
    val CURRENCIES = listOf("KZT", "RUB", "USD", "EUR", "CNY", "JPY", "KRW", "TRY", "AED", "INR")
    val SYMBOL = mapOf("KZT" to "₸", "RUB" to "₽", "USD" to "$", "EUR" to "€", "CNY" to "¥", "JPY" to "¥", "KRW" to "₩", "TRY" to "₺", "AED" to "AED", "INR" to "₹", "GBP" to "£")
    fun label(code: String) = when (code) { "CNY" -> "¥ CNY"; "JPY" -> "¥ JPY"; else -> "${SYMBOL[code] ?: code} $code" }

    fun convert(kzt: Double, to: String, r: RatesResp): Double = if (to == "KZT") kzt else kzt / (r.rates[to] ?: return Double.NaN)
    fun toKzt(amount: Double, from: String, r: RatesResp): Double = if (from == "KZT") amount else amount * (r.rates[from] ?: Double.NaN)

    /** Формат по локали интерфейса: группы разрядов, символ валюты. Для оценок префикс «≈». */
    fun format(kzt: Double, currency: String, r: RatesResp, locale: Locale, approx: Boolean = false): String {
        val v = convert(kzt, currency, r)
        if (v.isNaN()) return "—"
        val nf = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = if (abs(v) < 100 && currency != "KZT" && currency != "JPY" && currency != "KRW") 2 else 0 }
        val sym = SYMBOL[currency] ?: currency
        val num = nf.format(roundNice(v, currency))
        val s = when (currency) { "USD", "GBP" -> "$sym$num"; "EUR" -> if (locale.language == "en") "€$num" else "$num $sym"; else -> "$num $sym" }
        return if (approx) "≈ $s" else s
    }

    /** Красивое округление для оценок: тенге до сотен, рубли до десятков. */
    private fun roundNice(v: Double, c: String) = when (c) { "KZT", "KRW" -> Math.round(v / 100) * 100.0; "RUB", "JPY", "INR" -> Math.round(v / 10) * 10.0; else -> v }
}
