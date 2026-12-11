package com.portativ.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/** Открыть магазин: приложение магазина (если установлено) → иначе Chrome Custom Tabs. */
object StoreOpener {
    fun open(ctx: Context, url: String, appPackage: String?) {
        val uri = Uri.parse(url)
        if (appPackage != null) {
            try {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage(appPackage).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) { /* приложения нет — откроем вкладку */ }
        }
        try { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(ctx, uri) }
        catch (_: ActivityNotFoundException) { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
