package com.portativ.app.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.portativ.app.data.Snapshot
import com.portativ.app.data.model.Device
import com.portativ.app.data.prefs.AppSettings
import com.portativ.app.domain.Money
import com.portativ.app.ui.theme.LocalReduceMotion
import androidx.compose.runtime.CompositionLocalProvider
import java.util.Locale

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalShared = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Общий shared element: силуэт из списка «перелетает» в карточку. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedDevice(key: String): Modifier {
    val s = LocalShared.current ?: return this
    val a = LocalNavScope.current ?: return this
    if (LocalReduceMotion.current) return this
    return with(s) { this@sharedDevice.sharedElement(rememberSharedContentState(key), a) }
}

@Composable fun appLocale(): Locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
@Composable fun langCode(): String = appLocale().language.let { if (it == "zh") "zh" else it }

/** Форматирование цены в валюте пользователя. */
@Composable
fun money(kzt: Double, snap: Snapshot, settings: AppSettings?, approx: Boolean = false): String =
    Money.format(kzt, settings?.currency ?: "KZT", snap.rates, appLocale(), approx)

@Composable fun Device.title(): String = n.forLang(langCode())

/** Оценка цены в тенге по MSRP (≈), когда нет живых предложений. */
fun Snapshot.msrpKzt(d: Device): Double = d.minUsd * (rates.rates["USD"] ?: 470.0)
fun Snapshot.device(id: String): Device? = devices.find { it.id == id }
