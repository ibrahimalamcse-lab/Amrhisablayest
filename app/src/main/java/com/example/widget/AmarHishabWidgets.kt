package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R

object WidgetIntents {
    const val EXTRA_LAUNCH_ACTION = "amar_hishab_launch_action"
    const val ACTION_VOICE = "VOICE"
    const val ACTION_ADD_EXPENSE = "ADD_EXPENSE"
    const val ACTION_ADD_INCOME = "ADD_INCOME"
    const val ACTION_LEDGER = "LEDGER"

    fun launchPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_LAUNCH_ACTION, action)
        }
        return PendingIntent.getActivity(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun refreshAllWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val summaryIds = mgr.getAppWidgetIds(ComponentName(context, WidgetSummaryVoiceProvider::class.java))
        if (summaryIds.isNotEmpty()) {
            WidgetSummaryVoiceProvider.updateWidgets(context, mgr, summaryIds)
        }
        val quickIds = mgr.getAppWidgetIds(ComponentName(context, WidgetQuickActionsProvider::class.java))
        if (quickIds.isNotEmpty()) {
            WidgetQuickActionsProvider.updateWidgets(context, mgr, quickIds)
        }
    }
}

class WidgetSummaryVoiceProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val sp = context.getSharedPreferences("amar_hishab_widget", Context.MODE_PRIVATE)
            val income = sp.getString("income", "৳ 0") ?: "৳ 0"
            val expense = sp.getString("expense", "৳ 0") ?: "৳ 0"
            val savings = sp.getString("savings", "৳ 0") ?: "৳ 0"
            val isBn = sp.getString("lang", "EN") == "BN"

            ids.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_summary_voice)
                views.setTextViewText(R.id.widget_title, if (isBn) "আমার হিসাব" else "Amar Hishab")
                views.setTextViewText(R.id.widget_btn_voice, if (isBn) "ভয়েস" else "Voice")
                views.setTextViewText(R.id.widget_btn_add, if (isBn) "+ যোগ" else "+ Add")
                views.setTextViewText(R.id.widget_income, income)
                views.setTextViewText(R.id.widget_expense, expense)
                views.setTextViewText(R.id.widget_savings, savings)

                views.setOnClickPendingIntent(
                    R.id.widget_btn_voice,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_VOICE, 201)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_add,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_ADD_EXPENSE, 202)
                )
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}

class WidgetQuickActionsProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val sp = context.getSharedPreferences("amar_hishab_widget", Context.MODE_PRIVATE)
            val isBn = sp.getString("lang", "EN") == "BN"

            ids.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_quick_actions)
                views.setTextViewText(R.id.quick_voice, if (isBn) "ভয়েস" else "Voice")
                views.setTextViewText(R.id.quick_expense, if (isBn) "- খরচ" else "- Expense")
                views.setTextViewText(R.id.quick_income, if (isBn) "+ আয়" else "+ Income")
                views.setTextViewText(R.id.quick_due, if (isBn) "বাকি/দোকান" else "Due/Shop")

                views.setOnClickPendingIntent(
                    R.id.quick_voice,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_VOICE, 301)
                )
                views.setOnClickPendingIntent(
                    R.id.quick_expense,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_ADD_EXPENSE, 302)
                )
                views.setOnClickPendingIntent(
                    R.id.quick_income,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_ADD_INCOME, 303)
                )
                views.setOnClickPendingIntent(
                    R.id.quick_due,
                    WidgetIntents.launchPendingIntent(context, WidgetIntents.ACTION_LEDGER, 304)
                )
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
