package com.portativ.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.portativ.app.MainActivity
import com.portativ.app.R
import com.portativ.app.data.Repository
import com.portativ.app.domain.Money
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.Locale

@EntryPoint @InstallIn(SingletonComponent::class)
interface WidgetEntry { fun repo(): Repository }

/** Виджет: избранные модели с последней ценой (офлайн-кэш). */
class PriceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repo = EntryPointAccessors.fromApplication(context, WidgetEntry::class.java).repo()
        repo.load()
        val snap = repo.snapshot.value
        val rows = repo.favoritesNow().take(4).mapNotNull { f ->
            val d = snap.devices.find { it.id == f.deviceId } ?: return@mapNotNull null
            val price = f.lastKzt ?: d.minUsd * (snap.rates.rates["USD"] ?: 470.0)
            d.n.en to Money.format(price, "KZT", snap.rates, Locale.getDefault(), approx = f.lastKzt == null)
        }
        provideContent {
            GlanceTheme {
                Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.surface).cornerRadius(20.dp).padding(12.dp).clickable(actionStartActivity<MainActivity>())) {
                    Text(context.getString(R.string.widget_best), style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GlanceTheme.colors.primary))
                    if (rows.isEmpty()) Text(context.getString(R.string.widget_empty), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp))
                    rows.forEach { (n, p) ->
                        Row(GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(n, GlanceModifier.defaultWeight(), style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 12.sp), maxLines = 1)
                            Text(p, style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 12.sp))
                        }
                    }
                }
            }
        }
    }
}

class PriceWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = PriceWidget() }
