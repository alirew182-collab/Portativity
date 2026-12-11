package com.portativ.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.portativ.app.MainActivity
import com.portativ.app.R
import com.portativ.app.data.Repository
import com.portativ.app.data.prefs.SettingsRepo
import com.portativ.app.domain.Money
import com.portativ.app.widget.PriceWidget
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Фоновое обновление: данные, цены избранного, уведомление о падении цены, виджет. */
@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted ctx: Context, @Assisted params: WorkerParameters,
    private val repo: Repository, private val settings: SettingsRepo,
) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ok = repo.refresh()
        val s = settings.flow.first()
        val snap = repo.snapshot.value
        for (f in repo.favoritesNow()) {
            val (p, _) = repo.prices(f.deviceId)
            val best = p?.offers?.filter { it.inStock && it.condition == "new" }?.minByOrNull { it.priceKzt } ?: continue
            val prev = f.lastKzt
            repo.saveLast(f.deviceId, best.priceKzt)
            val target = f.targetKzt ?: prev?.times(0.97)
            if (s.notifications && target != null && best.priceKzt <= target) {
                val name = snap.devices.find { it.id == f.deviceId }?.n?.en ?: f.deviceId
                val store = snap.stores.find { it.id == best.storeId }?.name ?: best.storeId
                notify(applicationContext, f.deviceId.hashCode(), applicationContext.getString(R.string.notif_drop_title, name),
                    applicationContext.getString(R.string.notif_drop_text, Money.format(best.priceKzt, s.currency, snap.rates, Locale.getDefault()), store))
            }
        }
        runCatching { PriceWidget().updateAll(applicationContext) }
        return if (ok) Result.success() else Result.retry()
    }

    companion object {
        private const val CHANNEL = "prices"
        fun schedule(ctx: Context, hours: Int, replace: Boolean = true) {
            val req = PeriodicWorkRequestBuilder<RefreshWorker>(hours.toLong(), TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("refresh", if (replace) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP, req)
        }
        fun notify(ctx: Context, id: Int, title: String, text: String) {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, ctx.getString(R.string.notif_channel), NotificationManager.IMPORTANCE_DEFAULT))
            val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            NotificationManagerCompat.from(ctx).notify(id, NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text).setContentIntent(pi).setAutoCancel(true).build())
        }
    }
}
