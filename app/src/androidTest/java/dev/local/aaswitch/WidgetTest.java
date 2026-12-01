package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.List;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class WidgetTest {
    private final Context c = Device.context();

    @Before public void setUp() { Device.clearState(); }

    private View inflate(RemoteViews views) {
        View[] out = new View[1];
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> out[0] = views.apply(c, new FrameLayout(c)));
        return out[0];
    }

    @Test public void fullWidgetRendersAllActions() {
        View v = inflate(ServerWidget.build(c));
        for (int id : new int[] {R.id.widget_restart, R.id.widget_start, R.id.widget_stop}) {
            View b = v.findViewById(id);
            assertNotNull(b);
            assertTrue("action " + id + " has no click handler", b.hasOnClickListeners());
            assertFalse(String.valueOf(b.getContentDescription()).isEmpty());
        }
        assertEquals(c.getString(R.string.widget_status_none), ((TextView) v.findViewById(R.id.widget_status)).getText().toString());
    }

    @Test public void widgetShowsLastResultAfterACommand() {
        ResultStore.record(c, ServerPlan.Command.RESTART, Outcome.CONFIRMED_RUNNING, Origin.WIDGET);
        View v = inflate(ServerWidget.build(c));
        String status = ((TextView) v.findViewById(R.id.widget_status)).getText().toString();
        assertTrue(status, status.contains(c.getString(R.string.short_running)));
        View compact = inflate(RestartWidget.build(c));
        assertTrue(compact.findViewById(R.id.widget_restart).hasOnClickListeners());
    }

    @Test public void providersAreRegisteredWithoutPolling() {
        List<AppWidgetProviderInfo> providers = AppWidgetManager.getInstance(c).getInstalledProvidersForPackage(c.getPackageName(), null);
        assertEquals(2, providers.size());
        for (AppWidgetProviderInfo p : providers) {
            assertEquals(0, p.updatePeriodMillis);
            assertEquals(AppWidgetProviderInfo.RESIZE_BOTH, p.resizeMode);
        }
    }

    @Test public void everyOutcomeHasAMessage() {
        for (Outcome o : Outcome.values()) {
            assertFalse(o.name(), Messages.outcome(c, o).trim().isEmpty());
            assertFalse(o.name(), Messages.shortOutcome(c, o).trim().isEmpty());
        }
        for (Origin o : Origin.values()) assertFalse(Messages.origin(c, o).isEmpty());
        for (ServerPlan.Command cmd : ServerPlan.Command.values()) {
            assertFalse(Messages.command(c, cmd).isEmpty());
            assertTrue(Messages.manualHint(c, cmd).contains("head unit server"));
        }
    }
}
