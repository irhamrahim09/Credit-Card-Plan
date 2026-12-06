package com.example

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import java.util.Locale

internal data class WidgetSummary(
    val utilPct: Float,
    val capPct: Float,
    val payoffNeeded: String,
    val cutoffText: String,
    val headlineText: String,
    val subText: String,
    val profileName: String,
    val isOverCap: Boolean,
    val isLocked: Boolean
)

/**
 * Lightweight, zero-background storage for native One UI Home Screen Widgets.
 * Updated strictly on-demand while the user actively uses FoldCredit in the foreground.
 */
internal object WidgetSummaryStore {
    private const val PREFS_NAME = "foldcredit_widget_prefs"
    private const val KEY_UTIL_PCT = "util_pct"
    private const val KEY_CAP_PCT = "cap_pct"
    private const val KEY_PAYOFF = "payoff_needed"
    private const val KEY_CUTOFF = "cutoff_text"
    private const val KEY_HEADLINE = "headline_text"
    private const val KEY_SUB = "sub_text"
    private const val KEY_PROFILE = "profile_name"
    private const val KEY_OVER_CAP = "is_over_cap"
    private const val KEY_LOCKED = "is_locked"

    fun saveAndRefresh(context: Context, summary: WidgetSummary) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putFloat(KEY_UTIL_PCT, summary.utilPct)
            .putFloat(KEY_CAP_PCT, summary.capPct)
            .putString(KEY_PAYOFF, summary.payoffNeeded)
            .putString(KEY_CUTOFF, summary.cutoffText)
            .putString(KEY_HEADLINE, summary.headlineText)
            .putString(KEY_SUB, summary.subText)
            .putString(KEY_PROFILE, summary.profileName)
            .putBoolean(KEY_OVER_CAP, summary.isOverCap)
            .putBoolean(KEY_LOCKED, summary.isLocked)
            .apply()

        refreshAllWidgets(context)
    }

    fun read(context: Context): WidgetSummary {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetSummary(
            utilPct = prefs.getFloat(KEY_UTIL_PCT, 0f),
            capPct = prefs.getFloat(KEY_CAP_PCT, 25f),
            payoffNeeded = prefs.getString(KEY_PAYOFF, "$0").orEmpty(),
            cutoffText = prefs.getString(KEY_CUTOFF, context.getString(R.string.widget_default_cutoff)).orEmpty(),
            headlineText = prefs.getString(KEY_HEADLINE, context.getString(R.string.widget_default_action)).orEmpty(),
            subText = prefs.getString(KEY_SUB, context.getString(R.string.widget_default_sub)).orEmpty(),
            profileName = prefs.getString(KEY_PROFILE, context.getString(R.string.app_name)).orEmpty(),
            isOverCap = prefs.getBoolean(KEY_OVER_CAP, false),
            isLocked = prefs.getBoolean(KEY_LOCKED, true)
        )
    }

    fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ledgerIds = manager.getAppWidgetIds(
            ComponentName(context, FoldCreditLedgerWidgetProvider::class.java)
        )
        if (ledgerIds.isNotEmpty()) {
            FoldCreditLedgerWidgetProvider.updateWidgets(context, manager, ledgerIds)
        }

        val guardIds = manager.getAppWidgetIds(
            ComponentName(context, FoldCreditGuardWidgetProvider::class.java)
        )
        if (guardIds.isNotEmpty()) {
            FoldCreditGuardWidgetProvider.updateWidgets(context, manager, guardIds)
        }
    }

    internal fun launchAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * 4x2 One UI Home Screen Widget: Revolving Utilization, Next Cutoff & Priority Action.
 * Uses updatePeriodMillis="0" so it never wakes or runs in the background.
 */
class FoldCreditLedgerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val summary = WidgetSummaryStore.read(context)
            val launchIntent = WidgetSummaryStore.launchAppPendingIntent(context, 1001)
            val emerald = ContextCompat.getColor(context, R.color.widget_emerald)
            val rose = ContextCompat.getColor(context, R.color.widget_rose)
            val amber = ContextCompat.getColor(context, R.color.widget_amber)
            val secondary = ContextCompat.getColor(context, R.color.widget_text_secondary)

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_foldcredit_ledger)
                views.setOnClickPendingIntent(R.id.widget_ledger_root, launchIntent)
                views.setOnClickPendingIntent(R.id.widget_ledger_cta, launchIntent)

                val title = if (summary.profileName.isNotBlank() &&
                    summary.profileName != context.getString(R.string.app_name)
                ) {
                    "FoldCredit • ${summary.profileName}"
                } else {
                    context.getString(R.string.app_name)
                }
                views.setTextViewText(R.id.widget_ledger_title, title)
                views.setTextViewText(R.id.widget_ledger_cutoff, summary.cutoffText)
                views.setTextColor(
                    R.id.widget_ledger_cutoff,
                    if (summary.isLocked) secondary else if (summary.isOverCap) amber else emerald
                )

                val utilDisplay = if (summary.isLocked) {
                    "LOCKED"
                } else {
                    String.format(Locale.US, "%.1f%%", summary.utilPct)
                }
                views.setTextViewText(R.id.widget_ledger_util, utilDisplay)
                views.setTextColor(
                    R.id.widget_ledger_util,
                    if (summary.isLocked) secondary else if (summary.isOverCap) rose else emerald
                )

                views.setTextViewText(R.id.widget_ledger_headline, summary.headlineText)
                views.setTextViewText(R.id.widget_ledger_sub, summary.subText)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}

/**
 * 2x2 One UI Cover / Home Screen Widget: Cap Guard & Payoff Needed Meter.
 * Uses updatePeriodMillis="0" so it never wakes or runs in the background.
 */
class FoldCreditGuardWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val summary = WidgetSummaryStore.read(context)
            val launchIntent = WidgetSummaryStore.launchAppPendingIntent(context, 1002)
            val emerald = ContextCompat.getColor(context, R.color.widget_emerald)
            val rose = ContextCompat.getColor(context, R.color.widget_rose)

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_foldcredit_guard)
                views.setOnClickPendingIntent(R.id.widget_guard_root, launchIntent)

                val capLabel = String.format(Locale.US, "%.1f%% CAP GUARD", summary.capPct)
                views.setTextViewText(R.id.widget_guard_cap, capLabel)
                views.setTextColor(
                    R.id.widget_guard_cap,
                    if (summary.isOverCap && !summary.isLocked) rose else emerald
                )

                views.setTextViewText(
                    R.id.widget_guard_payoff,
                    if (summary.isLocked) "Locked" else summary.payoffNeeded
                )
                views.setTextViewText(R.id.widget_guard_status, summary.cutoffText)

                val progress = if (summary.isLocked) 0 else summary.utilPct.toInt().coerceIn(0, 100)
                if (summary.isOverCap && !summary.isLocked) {
                    views.setViewVisibility(R.id.widget_guard_bar_safe, View.GONE)
                    views.setViewVisibility(R.id.widget_guard_bar_danger, View.VISIBLE)
                    views.setProgressBar(R.id.widget_guard_bar_danger, 100, progress, false)
                } else {
                    views.setViewVisibility(R.id.widget_guard_bar_danger, View.GONE)
                    views.setViewVisibility(R.id.widget_guard_bar_safe, View.VISIBLE)
                    views.setProgressBar(R.id.widget_guard_bar_safe, 100, progress, false)
                }

                val utilLabel = if (summary.isLocked) {
                    "Tap to unlock"
                } else {
                    String.format(Locale.US, "%.1f%% Util", summary.utilPct)
                }
                views.setTextViewText(R.id.widget_guard_util, utilLabel)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
