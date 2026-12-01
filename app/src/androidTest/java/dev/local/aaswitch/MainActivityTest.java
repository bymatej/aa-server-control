package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class MainActivityTest {
    @Before public void setUp() {
        assumeTrue("emulator keyguard could not be dismissed", Device.wakeAndUnlock());
        Device.clearState();
    }

    @Test public void showsCommandsAndSetupState() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> {
                for (int id : new int[] {R.id.button_restart, R.id.button_start, R.id.button_stop,
                        R.id.button_widget, R.id.button_tile, R.id.button_aa_settings,
                        R.id.button_accessibility, R.id.button_app_info, R.id.button_help}) {
                    Button b = a.findViewById(id);
                    assertEquals(View.VISIBLE, b.getVisibility());
                    assertTrue(b.isEnabled());
                    assertTrue("touch target too small", b.getHeight() >= Math.round(48 * a.getResources().getDisplayMetrics().density) - 1);
                }
                // The service is never enabled on CI emulators.
                assertNull(ServerAccessibility.connected());
                TextView status = a.findViewById(R.id.accessibility_status);
                assertEquals(a.getString(R.string.accessibility_setup_required), status.getText().toString());
                TextView last = a.findViewById(R.id.last_result);
                assertEquals(a.getString(R.string.last_result_none), last.getText().toString());
            });
        }
    }

    @Test public void restartWithoutAndroidAutoReportsActionableFailure() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> a.findViewById(R.id.button_restart).performClick());
            ResultStore.Last last = ResultStore.read(Device.context());
            // Android Auto is not installed on CI emulators; with it installed, manual mode opens its settings.
            assertTrue(String.valueOf(last == null ? null : last.outcome), last != null
                    && (last.outcome == Outcome.SETTINGS_UNAVAILABLE || last.outcome == Outcome.MANUAL_MODE));
            assertEquals(ServerPlan.Command.RESTART, last.command);
            assertEquals(Origin.APP, last.origin);
            s.onActivity(a -> {
                TextView text = a.findViewById(R.id.last_result);
                assertTrue(text.getText().toString().contains(Messages.outcome(a, last.outcome)));
            });
        }
    }

    @Test public void routineSwitchReallyTogglesComponent() {
        try (ActivityScenario<MainActivity> s = ActivityScenario.launch(MainActivity.class)) {
            s.onActivity(a -> a.findViewById(R.id.switch_routine).performClick());
            assertTrue(RoutineOptIn.isComponentEnabled(Device.context()));
            s.onActivity(a -> a.findViewById(R.id.switch_routine).performClick());
            assertTrue(!RoutineOptIn.isComponentEnabled(Device.context()));
        }
    }
}
