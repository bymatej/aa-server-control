package dev.local.aaswitch;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** Opt-in for the AA Restart launcher: preference plus real component enable/disable. */
final class RoutineOptIn {
    private RoutineOptIn() { }

    static ComponentName component(Context c) { return new ComponentName(c, RoutineActivity.class); }

    static boolean isComponentEnabled(Context c) {
        return c.getPackageManager().getComponentEnabledSetting(component(c))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static boolean isEnabled(Context c) {
        return ResultStore.routineOptedIn(c) && isComponentEnabled(c);
    }

    static void set(Context c, boolean enabled) {
        // Component first, preference second: the preference write notifies listeners (the main
        // screen re-reads isEnabled()), so both must already agree at that moment.
        c.getPackageManager().setComponentEnabledSetting(component(c),
                enabled ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                        : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, // manifest default: disabled
                PackageManager.DONT_KILL_APP);
        ResultStore.setRoutineOptedIn(c, enabled);
    }
}
