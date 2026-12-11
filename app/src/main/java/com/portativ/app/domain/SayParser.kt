package com.portativ.app.domain

import com.portativ.app.data.model.Game
import com.portativ.app.data.model.RatesResp

/** «Скажи словами» офлайн: разбор фразы на ru/en/zh в параметры подбора. Бэкенд (/parse) может уточнить через открытую LLM. */
object SayParser {
    private val PLATFORM_WORDS: List<Pair<Regex, Int>> = listOf(
        "aaa|новые игры|новинк|cyberpunk|киберпанк|3a大作" to 0, "инди|indie|独立游戏|старые пк" to 1, "game ?pass|геймпасс|xbox" to 2,
        "switch ?2|свитч ?2" to 3, "switch|свитч|нинтендо|nintendo|zelda|зельд|mario|марио|塞尔达|马力欧|任天堂" to 4,
        "nes|snes|денди|dendy|sega|сега|gba|game ?boy|ретро|retro|复古|怀旧|街机" to 5, "ps1|пс1|playstation 1|psx" to 6,
        "n64|dreamcast|дримкаст|psp|псп" to 7, "\\bds\\b|3ds|nds" to 8, "ps2|пс2|gamecube|wii|геймкуб" to 9, "vita|вита" to 10,
        "ps3|пс3|xbox 360|x360" to 11, "ps5|пс5|remote play|ремоут|стрим" to 12, "android|андроид|安卓|手游|мобильн" to 13,
    ).map { Regex(it.first, RegexOption.IGNORE_CASE) to it.second }

    data class Parsed(val params: PickParams, val understoodBudget: Double?, val currency: String?, val games: List<Game>)

    fun parse(text: String, games: List<Game>, rates: RatesResp, base: PickParams = PickParams()): Parsed {
        val t = text.lowercase()
        // Бюджет: «до 200 тысяч тенге», «200k», «$500», «3000元», «1.5万»
        var budget: Double? = null; var cur: String? = null
        val m = Regex("([\\$€¥₽₸])?\\s*(\\d+(?:[.,]\\d+)?)\\s*(тыс\\w*|k|к|т\\b|万|千|млн|m\\b)?\\s*(тенге|тг|₸|kzt|руб\\w*|₽|rub|\\$|usd|долл\\w*|dollars?|юан\\w*|元|块|cny|rmb|евро|€|eur)?").findAll(t)
            .filter { it.groupValues[2].isNotEmpty() && (it.groupValues[1].isNotEmpty() || it.groupValues[3].isNotEmpty() || it.groupValues[4].isNotEmpty()) }
            .firstOrNull { !Regex("(gb|гб|tb|тб|fps|час|hour|小时)").containsMatchIn(t.substring(it.range.last + 1).take(4)) }
        if (m != null) {
            var v = m.groupValues[2].replace(',', '.').toDouble()
            when (m.groupValues[3]) { "тыс", "тысяч", "тысячи", "тыс.", "k", "к", "т", "千" -> v *= 1000; "万" -> v *= 10_000; "млн", "m" -> v *= 1_000_000 }
            if (m.groupValues[3].startsWith("тыс")) v = m.groupValues[2].replace(',', '.').toDouble() * 1000
            val sym = m.groupValues[1].ifEmpty { m.groupValues[4] }
            cur = when {
                sym.isEmpty() -> null
                Regex("тенге|тг|₸|kzt").matches(sym) -> "KZT"
                Regex("руб\\w*|₽|rub").matches(sym) -> "RUB"
                Regex("\\$|usd|долл\\w*|dollars?").matches(sym) -> "USD"
                Regex("юан\\w*|元|块|cny|rmb|¥").matches(sym) -> "CNY"
                Regex("евро|€|eur").matches(sym) -> "EUR"
                else -> null
            } ?: if (t.contains(Regex("[\\u4e00-\\u9fff]"))) "CNY" else if (v >= 20_000) "KZT" else "USD"
            budget = Money.toKzt(v, cur, rates).takeIf { !it.isNaN() }
        }
        val foundGames = games.filter { g -> (g.a + g.n.lowercase()).any { a -> (a.length >= 3 || (a.length >= 2 && a.any { c -> c.code >= 0x3000 })) && t.contains(a.lowercase()) } }
        val plats = PLATFORM_WORDS.filter { it.first.containsMatchIn(t) }.map { it.second }.toMutableSet()
        if (3 in plats) plats.remove(4)
        val place = when {
            Regex("метро|дорог|в пути|автобус|commute|subway|travel|metro|地铁|路上|通勤").containsMatchIn(t) -> Place.COMMUTE
            Regex("кроват|диван|лёжа|лежа|bed|couch|床|沙发").containsMatchIn(t) -> Place.BED
            Regex("телевиз|\\bтв\\b|\\btv\\b|дома|home|电视|家里").containsMatchIn(t) -> Place.HOME
            else -> base.place
        }
        val kid = Regex("ребен|ребён|сын|доч|детск|kid|child|son|daughter|孩子|儿童").containsMatchIn(t)
        val used = Regex("б/у|\\bбу\\b|used|second.?hand|二手").containsMatchIn(t)
        val cheap = Regex("дешев|бюджет|cheap|budget|便宜|性价比").containsMatchIn(t)
        val max = Regex("мощн|максим|powerful|max|最强|性能").containsMatchIn(t)
        val params = base.copy(
            platforms = plats, games = foundGames.map { it.id }.toSet(), budgetKzt = budget ?: base.budgetKzt,
            place = place, kid = kid || base.kid, allowUsed = used || base.allowUsed, buyMode = if (used) BuyMode.USED else base.buyMode,
            priority = when { cheap -> Priority.CHEAP; max -> Priority.MAX; else -> base.priority },
            needTv = place == Place.HOME || base.needTv,
        )
        return Parsed(params, budget, cur, foundGames)
    }
}
