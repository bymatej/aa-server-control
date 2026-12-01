package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.SystemClock;
import android.service.quicksettings.TileService;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/** Widget/tile trampoline, routine opt-in and tile registration, without Android Auto installed. */
@RunWith(AndroidJUnit4.class)
public class EntryPointTest {
    private final Context c = Device.context();

    @Before public void setUp() {
        assumeTrue("emulator keyguard could not be dismissed", Device.wakeAndUnlock());
        Device.clearState();
    }

    @After public void tearDown() { Device.clearState(); }

    private ResultStore.Last waitForResult() {
        long end = SystemClock.uptimeMillis() + 5_000;
        ResultStore.Last last;
        while ((last = ResultStore.read(c)) == null && SystemClock.uptimeMillis() < end) SystemClock.sleep(100);
        return last;
    }

    private boolean androidAutoInstalled() {
        try {
            c.getPackageManager().getPackageInfo(MenuReader.TARGET_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    @Test public void widgetIntentWithoutAndroidAutoFailsClosed() {
        assumeTrue("test expects Android Auto to be absent", !androidAutoInstalled());
        c.startActivity(CommandLauncher.controlIntent(c, ServerPlan.Command.RESTART, Origin.WIDGET)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        ResultStore.Last last = waitForResult();
        assertNotNull(last);
        assertEquals(Outcome.SETTINGS_UNAVAILABLE, last.outcome);
        assertEquals(ServerPlan.Command.RESTART, last.command);
        assertEquals(Origin.WIDGET, last.origin);
    }

    @Test public void forgedExtrasAreRejected() {
        Intent forged = new Intent(c, ControlActivity.class)
                .putExtra(CommandLauncher.EXTRA_COMMAND, "UNINSTALL")
                .putExtra(CommandLauncher.EXTRA_ORIGIN, "WIDGET")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(forged);
        ResultStore.Last last = waitForResult();
        assertNotNull(last);
        assertEquals(Outcome.INVALID_REQUEST, last.outcome);
        assertNull(last.command);
    }

    @Test public void appOriginIsNotAcceptedThroughTrampoline() {
        c.startActivity(CommandLauncher.controlIntent(c, ServerPlan.Command.STOP, Origin.APP)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        ResultStore.Last last = waitForResult();
        assertNotNull(last);
        assertEquals(Outcome.INVALID_REQUEST, last.outcome);
    }

    @Test public void prechecks() {
        assertEquals(Outcome.INVALID_REQUEST, CommandLauncher.precheck(c, null, Origin.APP));
        assertEquals(Outcome.INVALID_REQUEST, CommandLauncher.precheck(c, ServerPlan.Command.START, null));
        if (!androidAutoInstalled()) {
            assertEquals(Outcome.SETTINGS_UNAVAILABLE, CommandLauncher.precheck(c, ServerPlan.Command.START, Origin.APP));
            assertFalse(CommandLauncher.androidAutoSettingsAvailable(c));
        }
    }

    @Test public void routineLauncherHiddenUntilOptIn() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(c.getPackageName());
        assertFalse(contains(c.getPackageManager().queryIntentActivities(launcher, 0), RoutineActivity.class));
        assertFalse(RoutineOptIn.isEnabled(c));
        RoutineOptIn.set(c, true);
        assertTrue(RoutineOptIn.isEnabled(c));
        assertTrue(contains(c.getPackageManager().queryIntentActivities(launcher, 0), RoutineActivity.class));
        RoutineOptIn.set(c, false);
        assertFalse(contains(c.getPackageManager().queryIntentActivities(launcher, 0), RoutineActivity.class));
    }

    @Test public void routineLaunchWithoutAndroidAutoRecordsRestartAttempt() {
        assumeTrue(!androidAutoInstalled());
        RoutineOptIn.set(c, true);
        Intent i = new Intent(c, RoutineActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(CommandLauncher.EXTRA_COMMAND, "STOP"); // must be ignored
        c.startActivity(i);
        ResultStore.Last last = waitForResult();
        assertNotNull(last);
        assertEquals(ServerPlan.Command.RESTART, last.command);
        assertEquals(Origin.ROUTINE, last.origin);
        assertEquals(Outcome.SETTINGS_UNAVAILABLE, last.outcome);
    }

    @Test public void tileServiceIsRegisteredAndProtected() {
        List<ResolveInfo> tiles = c.getPackageManager().queryIntentServices(
                new Intent(TileService.ACTION_QS_TILE).setPackage(c.getPackageName()), 0);
        assertEquals(1, tiles.size());
        assertEquals(RestartTile.class.getName(), tiles.get(0).serviceInfo.name);
        assertEquals("android.permission.BIND_QUICK_SETTINGS_TILE", tiles.get(0).serviceInfo.permission);
    }

    @Test public void pendingIntentsAreImmutableAndDistinct() {
        PendingIntent widgetRestart = CommandLauncher.pending(c, ServerPlan.Command.RESTART, Origin.WIDGET);
        PendingIntent tileRestart = CommandLauncher.pending(c, ServerPlan.Command.RESTART, Origin.TILE);
        PendingIntent widgetStop = CommandLauncher.pending(c, ServerPlan.Command.STOP, Origin.WIDGET);
        assertTrue(widgetRestart.isActivity() || Build.VERSION.SDK_INT < 31);
        if (Build.VERSION.SDK_INT >= 31) {
            assertTrue(widgetRestart.isImmutable());
            assertTrue(tileRestart.isImmutable());
            assertTrue(widgetStop.isImmutable());
        }
        assertFalse(widgetRestart.equals(tileRestart));
        assertFalse(widgetRestart.equals(widgetStop));
        assertEquals(c.getPackageName(), widgetRestart.getCreatorPackage());
    }

    private static boolean contains(List<ResolveInfo> list, Class<?> cls) {
        for (ResolveInfo r : list) if (r.activityInfo.name.equals(cls.getName())) return true;
        return false;
    }
}
