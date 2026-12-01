package dev.local.aaswitch;

import android.content.Context;
import android.text.format.DateFormat;

import java.util.Date;

/** Maps codes to user-facing, actionable English strings. */
final class Messages {
    private Messages() { }

    static String outcome(Context c, Outcome o) {
        int id = switch (o) {
            case CONFIRMED_RUNNING -> R.string.outcome_confirmed_running;
            case CONFIRMED_STOPPED -> R.string.outcome_confirmed_stopped;
            case BUSY -> R.string.outcome_busy;
            case INVALID_REQUEST -> R.string.outcome_invalid_request;
            case MANUAL_MODE -> R.string.outcome_manual_mode;
            case LOCKED -> R.string.outcome_locked;
            case SETTINGS_UNAVAILABLE -> R.string.outcome_settings_unavailable;
            case SETTINGS_NOT_SHOWN -> R.string.outcome_settings_not_shown;
            case LEFT_ANDROID_AUTO -> R.string.outcome_left_android_auto;
            case MENU_NOT_FOUND -> R.string.outcome_menu_not_found;
            case AMBIGUOUS_MENU -> R.string.outcome_ambiguous_menu;
            case CLICK_FAILED -> R.string.outcome_click_failed;
            case MENU_NOT_CONFIRMED -> R.string.outcome_menu_not_confirmed;
            case TIMEOUT -> R.string.outcome_timeout;
            case UNEXPECTED_SCREEN -> R.string.outcome_unexpected_screen;
            case INTERRUPTED -> R.string.outcome_interrupted;
        };
        return c.getString(id);
    }

    /** What the user must tap in manual mode (accessibility off). */
    static String manualHint(Context c, ServerPlan.Command command) {
        if (command == null) return c.getString(R.string.outcome_manual_mode);
        return switch (command) {
            case START -> c.getString(R.string.manual_hint_start);
            case STOP -> c.getString(R.string.manual_hint_stop);
            case RESTART -> c.getString(R.string.manual_hint_restart);
        };
    }

    static String shortOutcome(Context c, Outcome o) {
        return switch (o) {
            case CONFIRMED_RUNNING -> c.getString(R.string.short_running);
            case CONFIRMED_STOPPED -> c.getString(R.string.short_stopped);
            case MANUAL_MODE -> c.getString(R.string.short_manual);
            default -> c.getString(R.string.short_failed);
        };
    }

    static String command(Context c, ServerPlan.Command command) {
        if (command == null) return c.getString(R.string.command_unknown);
        return switch (command) {
            case START -> c.getString(R.string.command_start);
            case STOP -> c.getString(R.string.command_stop);
            case RESTART -> c.getString(R.string.command_restart);
        };
    }

    static String origin(Context c, Origin origin) {
        if (origin == null) return c.getString(R.string.origin_unknown);
        return switch (origin) {
            case APP -> c.getString(R.string.origin_app);
            case WIDGET -> c.getString(R.string.origin_widget);
            case TILE -> c.getString(R.string.origin_tile);
            case ROUTINE -> c.getString(R.string.origin_routine);
        };
    }

    static String time(Context c, long timeMs) {
        if (timeMs <= 0) return "";
        Date d = new Date(timeMs);
        return DateFormat.getDateFormat(c).format(d) + " " + DateFormat.getTimeFormat(c).format(d);
    }

    /** One-line summary for the widget. */
    static String widgetStatus(Context c, ResultStore.Last last) {
        if (last == null) return c.getString(R.string.widget_status_none);
        return c.getString(R.string.widget_status, shortOutcome(c, last.outcome),
                DateFormat.getTimeFormat(c).format(new Date(last.timeMs)));
    }
}
