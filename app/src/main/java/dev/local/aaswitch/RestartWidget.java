package dev.local.aaswitch;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

/** Compact one-button Restart AA widget. */
public final class RestartWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, build(c));
    }

    static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.restart_widget);
        v.setOnClickPendingIntent(R.id.widget_restart, CommandLauncher.pending(c, ServerPlan.Command.RESTART, Origin.WIDGET));
        v.setTextViewText(R.id.widget_status, Messages.widgetStatus(c, ResultStore.read(c)));
        return v;
    }
}
