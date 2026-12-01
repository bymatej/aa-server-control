package dev.local.aaswitch;

/**
 * Single bounded state machine shared by every entry point (app, widget, tile, routine).
 *
 * <p>Pure Java: time and the UI tree are passed in, so every path is unit-tested. At most one
 * request is active; a second request is rejected (never queued or retried). Each request ends
 * with exactly one {@link Outcome}, at the latest after {@link #TOTAL_TIMEOUT_MS}.
 */
final class CommandEngine {
    static final long FIRST_TICK_MS = 400;
    static final long POLL_MS = 250;
    static final long SETTLE_MS = 600;
    static final long AFTER_ITEM_CLICK_MS = 1200;
    static final long AFTER_OVERFLOW_CLICK_MS = 700;
    static final long APPEAR_TIMEOUT_MS = 8_000;
    static final long RECOGNIZE_TIMEOUT_MS = 6_000;
    static final long STALE_TIMEOUT_MS = 3_000;
    static final long TOTAL_TIMEOUT_MS = 20_000;
    /** Restart needs three overflow opens (initial, after stop, after start); one spare. */
    static final int MAX_OVERFLOW_CLICKS = 4;

    static final class Step {
        final boolean done;
        final Outcome outcome;
        final ServerPlan.Command command;
        final long delayMs;

        private Step(boolean done, Outcome outcome, ServerPlan.Command command, long delayMs) {
            this.done = done;
            this.outcome = outcome;
            this.command = command;
            this.delayMs = delayMs;
        }

        static Step poll(long delayMs) { return new Step(false, null, null, delayMs); }

        static Step finished(Outcome outcome, ServerPlan.Command command) {
            return new Step(true, outcome, command, 0);
        }
    }

    private ServerPlan plan;
    private long startedAt;
    private long firstSeenAt;
    private long lastRecognizedAt;
    private long nextActionAt;
    private long staleSince;
    private int overflowClicks;
    private boolean clickedItem;

    boolean isActive() { return plan != null; }

    ServerPlan.Command activeCommand() { return plan == null ? null : plan.command(); }

    /** Returns false (and changes nothing) if a request is already active or the command is null. */
    boolean tryBegin(ServerPlan.Command command, long now) {
        if (plan != null || command == null) return false;
        plan = new ServerPlan(command);
        startedAt = now;
        firstSeenAt = -1;
        lastRecognizedAt = -1;
        nextActionAt = now;
        staleSince = -1;
        overflowClicks = 0;
        clickedItem = false;
        return true;
    }

    /** Ends the active request with {@code why}; returns null if nothing was active. */
    Step cancel(Outcome why) {
        if (plan == null) return null;
        return finish(why);
    }

    /**
     * Advances the request by one observation. {@code locked} must be checked by the caller
     * before obtaining {@code root}; when locked, pass {@code null} and nothing is read.
     * Returns null when idle.
     */
    Step tick(long now, boolean locked, UiNode root) {
        if (plan == null) return null;
        if (locked) return finish(Outcome.LOCKED);
        if (now - startedAt > TOTAL_TIMEOUT_MS) {
            if (clickedItem) return finish(Outcome.MENU_NOT_CONFIRMED);
            return finish(firstSeenAt < 0 ? Outcome.SETTINGS_NOT_SHOWN : Outcome.TIMEOUT);
        }

        MenuReader.Scan scan = MenuReader.scan(root);
        switch (scan.kind) {
            case NO_WINDOW:
                return waitForWindow(now);
            case OTHER_APP:
                // Once Android Auto was in front, any other foreground app cancels the request.
                if (firstSeenAt >= 0) return finish(Outcome.LEFT_ANDROID_AUTO);
                return waitForWindow(now);
            default:
                break;
        }

        if (firstSeenAt < 0) {
            firstSeenAt = now;
            lastRecognizedAt = now;
            nextActionAt = Math.max(nextActionAt, now + SETTLE_MS);
        }
        if (scan.kind == MenuReader.Kind.TOO_LARGE) return finish(Outcome.UNEXPECTED_SCREEN);
        if (scan.kind == MenuReader.Kind.AMBIGUOUS) return finish(Outcome.AMBIGUOUS_MENU);
        if (scan.kind != MenuReader.Kind.UNRECOGNIZED) lastRecognizedAt = now;
        if (now < nextActionAt) return Step.poll(POLL_MS);

        switch (scan.kind) {
            case START_ITEM:
            case STOP_ITEM: {
                ServerPlan.Menu menu = scan.kind == MenuReader.Kind.START_ITEM
                        ? ServerPlan.Menu.START_AVAILABLE : ServerPlan.Menu.STOP_AVAILABLE;
                ServerPlan.Next next = plan.observe(menu);
                if (next == ServerPlan.Next.SUCCESS) {
                    plan.accepted(next);
                    return finish(menu == ServerPlan.Menu.STOP_AVAILABLE
                            ? Outcome.CONFIRMED_RUNNING : Outcome.CONFIRMED_STOPPED);
                }
                if (next == ServerPlan.Next.WAIT) {
                    // Menu still shows the old state: wait briefly, then fail closed. Never re-click.
                    if (staleSince < 0) staleSince = now;
                    else if (now - staleSince > STALE_TIMEOUT_MS) return finish(Outcome.MENU_NOT_CONFIRMED);
                    return Step.poll(POLL_MS);
                }
                staleSince = -1;
                if (!MenuReader.clickNearest(scan.target)) return finish(Outcome.CLICK_FAILED);
                plan.accepted(next);
                clickedItem = true;
                nextActionAt = now + AFTER_ITEM_CLICK_MS;
                return Step.poll(POLL_MS);
            }
            case OVERFLOW_BUTTON: {
                staleSince = -1;
                if (overflowClicks >= MAX_OVERFLOW_CLICKS) {
                    return finish(clickedItem ? Outcome.MENU_NOT_CONFIRMED : Outcome.MENU_NOT_FOUND);
                }
                if (!MenuReader.clickNearest(scan.target)) return finish(Outcome.CLICK_FAILED);
                overflowClicks++;
                nextActionAt = now + AFTER_OVERFLOW_CLICK_MS;
                return Step.poll(POLL_MS);
            }
            default: // UNRECOGNIZED
                if (now - lastRecognizedAt > RECOGNIZE_TIMEOUT_MS) {
                    return finish(clickedItem ? Outcome.MENU_NOT_CONFIRMED : Outcome.MENU_NOT_FOUND);
                }
                return Step.poll(POLL_MS);
        }
    }

    private Step waitForWindow(long now) {
        if (firstSeenAt < 0 && now - startedAt > APPEAR_TIMEOUT_MS) return finish(Outcome.SETTINGS_NOT_SHOWN);
        return Step.poll(POLL_MS);
    }

    private Step finish(Outcome outcome) {
        ServerPlan.Command command = plan.command();
        plan = null;
        return Step.finished(outcome, command);
    }
}
