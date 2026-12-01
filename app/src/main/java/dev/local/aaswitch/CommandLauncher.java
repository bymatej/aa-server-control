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
    /** Android Auto's own exported settings action; fallback (same screen on Android Auto 18.x). */
    static final String AA_SETTINGS_ACTION_FALLBACK = "com.google.android.projection.gearhead.SETTINGS";

    private CommandLauncher() { }

    private static Intent settingsIntent(String action) {
        return new Intent(action).setPackage(MenuReader.TARGET_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** First resolvable Android Auto settings intent, or null if Android Auto is missing/disabled. */
    static Intent androidAutoSettings(Context c) {
        for (String action : new String[] {AA_SETTINGS_ACTION, AA_SETTINGS_ACTION_FALLBACK}) {
            Intent i = settingsIntent(action);
            if (c.getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY) != null) return i;
        }
        return null;
    }

    static boolean androidAutoSettingsAvailable(Context c) { return androidAutoSettings(c) != null; }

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
     * Validates preconditions, then either arms the accessibility service (automatic mode) or, if
     * it is off, opens Android Auto settings for manual tapping (manual mode). Must be called from
     * a foreground activity. Returns the early outcome, or null if an automatic request is running.
     */
    static Outcome launch(Activity activity, ServerPlan.Command command, Origin origin) {
        Outcome early = precheck(activity, command, origin);
        if (early != null) {
            report(activity, command, early, origin);
            return early;
        }
        Intent settings = androidAutoSettings(activity);
        ServerAccessibility service = ServerAccessibility.connected();
        if (service == null) {
            // Manual mode: no accessibility, so just open Android Auto settings and say what to tap.
            try {
                activity.startActivity(settings);
            } catch (ActivityNotFoundException | SecurityException e) {
                report(activity, command, Outcome.SETTINGS_UNAVAILABLE, origin);
                return Outcome.SETTINGS_UNAVAILABLE;
            }
            ResultStore.record(activity.getApplicationContext(), command, Outcome.MANUAL_MODE, origin);
            Toast.makeText(activity.getApplicationContext(), Messages.manualHint(activity, command), Toast.LENGTH_LONG).show();
            ServerWidget.refreshAll(activity.getApplicationContext());
            return Outcome.MANUAL_MODE;
        }
        if (!service.begin(command, origin)) {
            report(activity, command, Outcome.BUSY, origin);
            return Outcome.BUSY;
        }
        try {
            activity.startActivity(settings);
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
