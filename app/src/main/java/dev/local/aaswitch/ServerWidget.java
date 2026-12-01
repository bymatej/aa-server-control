package dev.local.aaswitch;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/**
 * Resizable widget with Restart, Start and Stop. No periodic updates: it is redrawn when placed
 * and when a command finishes. The status line is the last menu result, not server health.
 */
public final class ServerWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(c));
    }

    static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.server_widget);
        v.setOnClickPendingIntent(R.id.widget_title, PendingIntent.getActivity(c, 200,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        v.setOnClickPendingIntent(R.id.widget_restart, CommandLauncher.pending(c, ServerPlan.Command.RESTART, Origin.WIDGET));
        v.setOnClickPendingIntent(R.id.widget_start, CommandLauncher.pending(c, ServerPlan.Command.START, Origin.WIDGET));
        v.setOnClickPendingIntent(R.id.widget_stop, CommandLauncher.pending(c, ServerPlan.Command.STOP, Origin.WIDGET));
        v.setTextViewText(R.id.widget_status, Messages.widgetStatus(c, ResultStore.read(c)));
        return v;
    }

    /** Redraws all placed widgets of both providers. Cheap; called only after explicit events. */
    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] full = m.getAppWidgetIds(new ComponentName(c, ServerWidget.class));
        if (full != null && full.length > 0) m.updateAppWidget(full, build(c));
        int[] compact = m.getAppWidgetIds(new ComponentName(c, RestartWidget.class));
        if (compact != null && compact.length > 0) m.updateAppWidget(compact, RestartWidget.build(c));
    }
}
