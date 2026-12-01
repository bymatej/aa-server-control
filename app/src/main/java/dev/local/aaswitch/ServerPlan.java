package dev.local.aaswitch;

import java.util.Locale;

/**
 * Pure state machine for one Start/Stop/Restart request.
 *
 * <p>It only reasons about which developer-menu item Android Auto shows. "Stop head unit server"
 * visible means Android Auto reports the server as enabled; it says nothing about whether the
 * server's socket actually answers.
 */
public final class ServerPlan {
    public enum Command {
        START, STOP, RESTART;

        /** Strict parser for intent extras: returns {@code null} for anything unexpected. */
        public static Command parse(String value) {
            if (value == null) return null;
            for (Command c : values()) if (c.name().equals(value)) return c;
            return null;
        }

        String lowerName() { return name().toLowerCase(Locale.ROOT); }
    }

    /** Which server item the Android Auto overflow menu currently offers. */
    public enum Menu { START_AVAILABLE, STOP_AVAILABLE }

    public enum Next { CLICK_START, CLICK_STOP, SUCCESS, WAIT }

    private enum Phase { INITIAL, STOPPING, STARTING, DONE }

    private final Command command;
    private Phase phase = Phase.INITIAL;

    public ServerPlan(Command command) {
        if (command == null) throw new IllegalArgumentException("command");
        this.command = command;
    }

    public Command command() { return command; }

    public Next observe(Menu menu) {
        if (menu == null) return Next.WAIT;
        return switch (phase) {
            case INITIAL -> {
                if (menu == Menu.START_AVAILABLE) yield command == Command.STOP ? Next.SUCCESS : Next.CLICK_START;
                yield command == Command.START ? Next.SUCCESS : Next.CLICK_STOP;
            }
            // After clicking Stop we wait until the menu offers Start again (stale menus => WAIT).
            case STOPPING -> menu == Menu.START_AVAILABLE
                    ? (command == Command.RESTART ? Next.CLICK_START : Next.SUCCESS)
                    : Next.WAIT;
            case STARTING -> menu == Menu.STOP_AVAILABLE ? Next.SUCCESS : Next.WAIT;
            case DONE -> Next.WAIT;
        };
    }

    public void accepted(Next action) {
        switch (action) {
            case CLICK_START -> phase = Phase.STARTING;
            case CLICK_STOP -> phase = Phase.STOPPING;
            case SUCCESS -> phase = Phase.DONE;
            default -> { }
        }
    }

    public boolean isDone() { return phase == Phase.DONE; }
}
