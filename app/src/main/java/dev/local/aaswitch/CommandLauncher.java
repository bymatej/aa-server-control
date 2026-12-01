package dev.local.aaswitch;

import android.app.Activity;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.widget.Toast;

/** Shared entry logic for every way of requesting a command. */
final class CommandLauncher {
    static final String EXTRA_COMMAND = "dev.local.aaswitch.extra.COMMAND";
    static final String EXTRA_ORIGIN = "dev.local.aaswitch.extra.ORIGIN";
    /** Settings action Android uses for its "Android Auto" entry (AOSP AdvancedConnectedDeviceController). */
    static final String AA_SETTINGS_ACTION = "com.android.settings.action.IA_SETTINGS";

    private CommandLauncher() { }

    static Intent androidAutoSettings() {
        return new Intent(AA_SETTINGS_ACTION).setPackage(MenuReader.TARGET_PACKAGE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static boolean androidAutoSettingsAvailable(Context c) {
        return c.getPackageManager().resolveActivity(androidAutoSettings(), PackageManager.MATCH_DEFAULT_ONLY) != null;
    }

    /** Explicit, immutable intent to the private {@link ControlActivity}. */
    static Intent controlIntent(Context c, ServerPlan.Command command, Origin origin) {
        return new Intent(c, ControlActivity.class)
                .putExtra(EXTRA_COMMAND, command.name())
                .putExtra(EXTRA_ORIGIN, origin.name());
    }

    static PendingIntent pending(Context c, ServerPlan.Command command, Origin origin) {
        int requestCode = 100 + origin.ordinal() * 10 + command.ordinal();
        return PendingIntent.getActivity(c, requestCode, controlIntent(c, command, origin),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /**
     * Validates preconditions, arms the service and opens Android Auto settings. Must be called
     * from a foreground activity. Returns the early failure, or null if the request is running.
     */
    static Outcome launch(Activity activity, ServerPlan.Command command, Origin origin) {
        Outcome early = precheck(activity, command, origin);
        if (early != null) {
            report(activity, command, early, origin);
            return early;
        }
        ServerAccessibility service = ServerAccessibility.connected();
        if (service == null) {
            report(activity, command, Outcome.SERVICE_OFF, origin);
            return Outcome.SERVICE_OFF;
        }
        if (!service.begin(command, origin)) {
            report(activity, command, Outcome.BUSY, origin);
            return Outcome.BUSY;
        }
        try {
            activity.startActivity(androidAutoSettings());
        } catch (ActivityNotFoundException | SecurityException e) {
            service.abort(Outcome.SETTINGS_UNAVAILABLE);
            return Outcome.SETTINGS_UNAVAILABLE;
        }
        return null;
    }

    static Outcome precheck(Context c, ServerPlan.Command command, Origin origin) {
        if (command == null || origin == null) return Outcome.INVALID_REQUEST;
        KeyguardManager keyguard = c.getSystemService(KeyguardManager.class);
        if (keyguard != null && keyguard.isKeyguardLocked()) return Outcome.LOCKED;
        if (!androidAutoSettingsAvailable(c)) return Outcome.SETTINGS_UNAVAILABLE;
        return null;
    }

    /** Records (unless BUSY), notifies the user and refreshes widgets. Main thread. */
    static void report(Context c, ServerPlan.Command command, Outcome outcome, Origin origin) {
        Context app = c.getApplicationContext();
        if (outcome.recordable()) ResultStore.record(app, command, outcome, origin);
        Toast.makeText(app, Messages.outcome(app, outcome), Toast.LENGTH_LONG).show();
        ServerWidget.refreshAll(app);
    }
}
