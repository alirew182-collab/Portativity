package com.portativ.app

import com.portativ.app.data.model.*
import com.portativ.app.domain.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.Locale

class DomainTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun data(name: String) = (listOf(File("../data/$name"), File("data/$name")).first { it.exists() }).readText()
    private val devices = json.decodeFromString(DevicesFile.serializer(), data("devices.json")).devices
    private val games = json.decodeFromString(GamesFile.serializer(), data("games.json")).games
    private val stores = json.decodeFromString(StoresFile.serializer(), data("stores.json")).stores
    private val rates = RatesResp(rates = mapOf("KZT" to 1.0, "USD" to 470.0, "EUR" to 510.0, "RUB" to 5.6, "CNY" to 65.0, "JPY" to 3.0))
    private val engine = PickEngine(rates)
    private fun dev(id: String) = devices.first { it.id == id }

    @Test fun `данные валидны`() {
        assertTrue(devices.size >= 50)
        devices.forEach { d ->
            assertEquals(d.id, 14, d.p.length)
            assertTrue(d.id, d.p.all { it in "012" })
            assertTrue(d.id, d.variants.isNotEmpty() && d.src.isNotEmpty())
            assertTrue(d.id, d.ease in 1..3)
        }
        assertEquals(devices.size, devices.map { it.id }.toSet().size)
        assertTrue(stores.size >= 70)
        games.forEach { g -> assertTrue(g.pf.all { it in 0..13 }) }
    }

    @Test fun `мощность по формуле`() {
        assertEquals(6, Power.of(100))   // Steam Deck
        assertEquals(10, Power.of(300))
        assertEquals(1, Power.of(0))
        assertEquals(1, Power.of(2))
        assertTrue(Power.of(dev("msi-claw-8-ex-ai-plus")) > Power.of(dev("steam-deck-oled")))
    }

    @Test fun `подбор ретро дёшево — карманная ретро-консоль`() {
        val out = engine.run(devices, games, PickParams(platforms = setOf(Platforms.RETRO, 6), budgetKzt = 60_000.0, priority = Priority.CHEAP))
        val top = out.results.first()
        assertTrue(top.device.id, top.device.cat in setOf("linux", "android"))
        assertTrue(top.priceKzt <= 60_000.0 * 1.05)
    }

    @Test fun `подбор AAA с бюджетом — ПК-портативка`() {
        val out = engine.run(devices, games, PickParams(platforms = setOf(Platforms.PC_AAA, Platforms.GAMEPASS), budgetKzt = 700_000.0))
        assertEquals("pc", out.results.first().device.cat)
    }

    @Test fun `Switch 2 + PC не закрывается одной — есть пара`() {
        val p = PickParams(platforms = setOf(Platforms.SWITCH2, Platforms.PC_AAA), budgetKzt = 600_000.0)
        val out = engine.run(devices, games, p)
        assertNotNull(out.pair)
        val ids = setOf(out.pair!!.a.id, out.pair!!.b.id)
        assertTrue(ids.toString(), "switch-2" in ids)
        assertEquals(100, out.pair!!.coverage)
    }

    @Test fun `апгрейд — у меня Switch 2, нужен ПК`() {
        val pr = engine.bestPair(devices, PickParams(platforms = setOf(Platforms.SWITCH2, Platforms.PC_INDIE), budgetKzt = 400_000.0), games, owned = dev("switch-2"))
        assertNotNull(pr); assertEquals("switch-2", pr!!.a.id); assertTrue(pr.b.score(Platforms.PC_INDIE) == 2)
    }

    @Test fun `граничные случаи подбора`() {
        assertTrue(engine.run(devices, games, PickParams()).results.isEmpty())
        val tiny = engine.run(devices, games, PickParams(platforms = setOf(Platforms.PC_AAA), budgetKzt = 1.0))
        assertTrue(tiny.results.isNotEmpty()) // показывает лучшее, даже если бюджет мал
        assertTrue(tiny.results.first().warnings.any { it.code == "warn_over_budget" })
        val kid = engine.score(dev("steam-deck-oled"), PickParams(platforms = setOf(5), kid = true), games)
        assertTrue(kid.warnings.any { it.code == "warn_kid" })
        // б/у-модели не попадают без разрешения
        assertTrue(engine.run(devices, games, PickParams(platforms = setOf(10))).results.none { it.device.usedOnly })
    }

    @Test fun `FPS оценка`() {
        val totk = games.first { it.id == "totk" }
        assertEquals(Fps.Native, FpsEstimator.estimate(dev("switch-2"), totk))
        val gowr = games.first { it.id == "gowr" }
        assertEquals(Fps.Stream, FpsEstimator.estimate(dev("ps-portal"), gowr))
        val cp = games.first { it.id == "cyberpunk2077" }
        assertTrue(FpsEstimator.estimate(dev("msi-claw-8-ex-ai-plus"), cp) is Fps.Value)
        assertEquals(Fps.No, FpsEstimator.estimate(dev("miyoo-mini-plus"), cp))
    }

    @Test fun `итоговая цена совпадает с бэкендом`() {
        assertEquals(250_000.0, LandedCalc.kz(250_000.0, "KZ", false, 0.6, 560.0, 517.0).total, 0.1)
        val cn = LandedCalc.kz(100_000.0, "CN", true, 0.4, 560.0, 517.0)
        assertEquals(0.0, cn.duty, 0.1); assertEquals(8 * 517.0, cn.shipping, 0.1); assertEquals(8000 + 3 * 517.0, cn.proxy, 0.1)
        val us = LandedCalc.kz(560.0 * 700, "US", false, 0.7, 560.0, 517.0)
        assertEquals(500 * 0.15 * 560, us.duty, 1.0)
        assertEquals(110_000.0, LandedCalc.kz(100_000.0, "CN", true, 0.4, 560.0, 517.0, shippingKzt = 5000.0, proxyPct = 5.0, proxyFixedUsd = 0.0).total, 0.1)
    }

    @Test fun `валюты и формат по локали`() {
        assertEquals(100.0, Money.convert(47_000.0, "USD", rates), 0.001)
        assertEquals(47_000.0, Money.toKzt(100.0, "USD", rates), 0.001)
        val ru = Money.format(123_456.0, "KZT", rates, Locale.forLanguageTag("ru"))
        assertTrue(ru, ru.endsWith("₸") && ru.contains("123"))
        assertEquals("$100", Money.format(47_000.0, "USD", rates, Locale.US))
        assertTrue(Money.format(1.0, "KZT", rates, Locale.US, approx = true).startsWith("≈"))
        assertEquals("—", Money.format(1.0, "XYZ", rates, Locale.US))
    }

    @Test fun `скажи словами — русский`() {
        val r = SayParser.parse("хочу Zelda и GTA 5 в метро до 200 тысяч тенге", games, rates)
        assertEquals(200_000.0, r.understoodBudget!!, 0.1)
        assertEquals(Place.COMMUTE, r.params.place)
        assertTrue(r.games.map { it.id }.containsAll(listOf("totk", "gta5")))
    }

    @Test fun `скажи словами — английский и китайский`() {
        val en = SayParser.parse("cheap retro handheld for my kid under \$150", games, rates)
        assertEquals(150 * 470.0, en.understoodBudget!!, 0.1); assertTrue(en.params.kid); assertTrue(Platforms.RETRO in en.params.platforms); assertEquals(Priority.CHEAP, en.params.priority)
        val zh = SayParser.parse("想在床上玩原神和塞尔达，预算3000元", games, rates)
        assertEquals(3000 * 65.0, zh.understoodBudget!!, 0.1); assertEquals(Place.BED, zh.params.place)
        assertTrue(zh.games.map { it.id }.containsAll(listOf("genshin", "totk")))
        val wan = SayParser.parse("预算1.5万 二手 PS2", games, rates)
        assertEquals(15_000 * 65.0, wan.understoodBudget!!, 0.1); assertTrue(wan.params.allowUsed); assertTrue(Platforms.PS2 in wan.params.platforms)
    }

    @Test fun `ссылки на поиск в магазинах`() {
        val s = stores.associateBy { it.id }
        val d = dev("retroid-pocket-6")
        assertEquals("https://kaspi.kz/shop/search/?text=Retroid%20Pocket%206", StoreLinks.searchUrl(s["kaspi"]!!, StoreLinks.query(d, s["kaspi"]!!)))
        assertEquals("https://www.aliexpress.com/w/wholesale-Retroid-Pocket-6.html", StoreLinks.searchUrl(s["aliexpress"]!!, StoreLinks.query(d, s["aliexpress"]!!)))
        assertTrue(StoreLinks.searchUrl(s["taobao"]!!, StoreLinks.query(d, s["taobao"]!!)).startsWith("https://s.taobao.com/search?q=Retroid%20Pocket%206%20%E6%8E%8C%E6%9C%BA"))
        // 1688 — GBK: «掌机» = D5 C6 BB FA
        assertTrue(StoreLinks.searchUrl(s["1688"]!!, "掌机").endsWith("keywords=%D5%C6%BB%FA"))
        stores.forEach { st -> val u = StoreLinks.searchUrl(st, "Steam Deck OLED"); assertTrue(st.id, u.startsWith("https://") && !u.contains("{")) }
    }
}
