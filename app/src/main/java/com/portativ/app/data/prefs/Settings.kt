package com.portativ.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.store by preferencesDataStore("settings")

data class AppSettings(
    val onboarded: Boolean = false,
    val country: String = "KZ",
    val currency: String = "KZT",
    val theme: String = "system",
    val dynamicColor: Boolean = false,
    val refreshHours: Int = 6,
    val notifications: Boolean = true,
    val affiliate: Boolean = false,
    val analytics: Boolean = false,
    val proxyPct: Double = 8.0,
    val proxyFixedUsd: Double = 3.0,
    val ownShippingKzt: Double? = null,
    val compare: List<String> = emptyList(),
    val owned: List<String> = emptyList(),
)

@Singleton
class SettingsRepo @Inject constructor(@ApplicationContext private val ctx: Context) {
    private object K {
        val onboarded = booleanPreferencesKey("onboarded"); val country = stringPreferencesKey("country"); val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme"); val dynamic = booleanPreferencesKey("dynamic"); val refresh = intPreferencesKey("refresh")
        val notif = booleanPreferencesKey("notif"); val affiliate = booleanPreferencesKey("affiliate"); val analytics = booleanPreferencesKey("analytics")
        val proxyPct = doublePreferencesKey("proxyPct"); val proxyFixed = doublePreferencesKey("proxyFixed"); val ownShip = doublePreferencesKey("ownShip")
        val compare = stringPreferencesKey("compare"); val owned = stringPreferencesKey("owned")
    }
    val flow: Flow<AppSettings> = ctx.store.data.map { p ->
        AppSettings(
            onboarded = p[K.onboarded] ?: false, country = p[K.country] ?: "KZ", currency = p[K.currency] ?: "KZT",
            theme = p[K.theme] ?: "system", dynamicColor = p[K.dynamic] ?: false, refreshHours = p[K.refresh] ?: 6,
            notifications = p[K.notif] ?: true, affiliate = p[K.affiliate] ?: false, analytics = p[K.analytics] ?: false,
            proxyPct = p[K.proxyPct] ?: 8.0, proxyFixedUsd = p[K.proxyFixed] ?: 3.0, ownShippingKzt = p[K.ownShip],
            compare = p[K.compare]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
            owned = p[K.owned]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }
    suspend fun update(block: (AppSettings) -> AppSettings) {
        ctx.store.edit { p ->
            val cur = AppSettings(
                p[K.onboarded] ?: false, p[K.country] ?: "KZ", p[K.currency] ?: "KZT", p[K.theme] ?: "system", p[K.dynamic] ?: false,
                p[K.refresh] ?: 6, p[K.notif] ?: true, p[K.affiliate] ?: false, p[K.analytics] ?: false, p[K.proxyPct] ?: 8.0, p[K.proxyFixed] ?: 3.0,
                p[K.ownShip], p[K.compare]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(), p[K.owned]?.split(',')?.filter { it.isNotBlank() } ?: emptyList(),
            )
            val n = block(cur)
            p[K.onboarded] = n.onboarded; p[K.country] = n.country; p[K.currency] = n.currency; p[K.theme] = n.theme; p[K.dynamic] = n.dynamicColor
            p[K.refresh] = n.refreshHours; p[K.notif] = n.notifications; p[K.affiliate] = n.affiliate; p[K.analytics] = n.analytics
            p[K.proxyPct] = n.proxyPct; p[K.proxyFixed] = n.proxyFixedUsd
            if (n.ownShippingKzt != null) p[K.ownShip] = n.ownShippingKzt else p.remove(K.ownShip)
            p[K.compare] = n.compare.joinToString(","); p[K.owned] = n.owned.joinToString(",")
        }
    }
}
