package com.jannike.searchthis

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * Implementation of App Widget functionality.
 */
class SearchthisWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // There may be multiple widgets active, so update all of them
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onEnabled(context: Context) {
        // Enter relevant functionality for when the first widget is created
    }

    override fun onDisabled(context: Context) {
        // Enter relevant functionality for when the last widget is disabled
    }
}

internal fun updateAppWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int
) {
    // 1. Intent erstellen, der die Hauptaktivität Ihrer App startet
    val intent = Intent(context, MainActivity::class.java).apply {
        // Setzen Sie eine Aktion, um zu signalisieren, dass der Intent vom Widget kam
        action = "com.jannike.searchthis.WIDGET_SEARCH"
    }

    // 2. PendingIntent erstellen, der den Intent ausführt, wenn das Widget angeklickt wird
    val pendingIntent = PendingIntent.getActivity(
        context,
        0,
        intent,
        PendingIntent.FLAG_IMMUTABLE // Wichtig für Android 12+
    )

    // 3. RemoteViews-Objekt, das die Ansicht des Widgets darstellt
    val views = RemoteViews(context.packageName, R.layout.searchthis_widget)

    // 4. Den Klick-Listener auf die Suchleiste (das gesamte LinearLayout) setzen
    views.setOnClickPendingIntent(R.id.widget_search_bar, pendingIntent)

    // 5. Das Widget-Update an den AppWidgetManager senden
    appWidgetManager.updateAppWidget(appWidgetId, views)
}