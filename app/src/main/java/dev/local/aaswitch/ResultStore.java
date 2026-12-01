package dev.local.aaswitch;

import android.content.Context;
import android.content.SharedPreferences;

/** The only persisted data: last outcome (code, command, origin, time) and the routine opt-in. */
final class ResultStore {
    static final String PREFS = "control";
    static final String KEY_OUTCOME = "last_outcome";
    static final String KEY_COMMAND = "last_command";
    static final String KEY_ORIGIN = "last_origin";
    static final String KEY_TIME = "last_time_ms";
    static final String KEY_ROUTINE = "routine_enabled";

    static final class Last {
        final Outcome outcome;
        final ServerPlan.Command command;
        final Origin origin;
        final long timeMs;

        Last(Outcome outcome, ServerPlan.Command command, Origin origin, long timeMs) {
            this.outcome = outcome;
            this.command = command;
            this.origin = origin;
            this.timeMs = timeMs;
        }
    }

    private ResultStore() { }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static void record(Context c, ServerPlan.Command command, Outcome outcome, Origin origin) {
        prefs(c).edit()
                .putString(KEY_OUTCOME, outcome.name())
                .putString(KEY_COMMAND, command == null ? null : command.name())
                .putString(KEY_ORIGIN, origin == null ? null : origin.name())
                .putLong(KEY_TIME, System.currentTimeMillis())
                .apply();
    }

    /** Returns null when nothing valid was recorded (unknown or legacy values are ignored). */
    static Last read(Context c) {
        SharedPreferences p = prefs(c);
        Outcome outcome = Outcome.parse(p.getString(KEY_OUTCOME, null));
        if (outcome == null) return null;
        return new Last(outcome, ServerPlan.Command.parse(p.getString(KEY_COMMAND, null)),
                Origin.parse(p.getString(KEY_ORIGIN, null)), p.getLong(KEY_TIME, 0));
    }

    static boolean routineOptedIn(Context c) { return prefs(c).getBoolean(KEY_ROUTINE, false); }

    static void setRoutineOptedIn(Context c, boolean enabled) { prefs(c).edit().putBoolean(KEY_ROUTINE, enabled).apply(); }
}
