package com.portativ.app.domain

import com.portativ.app.data.model.Device
import com.portativ.app.data.model.Store
import java.net.URLEncoder

object StoreLinks {
    /** Запрос на языке магазина. */
    fun query(d: Device, s: Store): String = d.n.query(if (s.lang == "zh") "zh" else if (s.lang == "ru") "ru" else "en")

    /** {q} — UTF-8, {qd} — слова через дефис, {qgbk} — GBK (1688). */
    fun searchUrl(s: Store, q: String): String = s.search
        .replace("{qgbk}", URLEncoder.encode(q, "GBK"))
        .replace("{qd}", URLEncoder.encode(q.trim().replace(Regex("\\s+"), "-"), "UTF-8"))
        .replace("{q}", URLEncoder.encode(q, "UTF-8").replace("+", "%20"))

    val GROUP_ORDER = listOf("kz", "cn", "ru", "us", "eu", "jpkr", "other")
}
