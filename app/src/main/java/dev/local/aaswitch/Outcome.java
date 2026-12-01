package dev.local.aaswitch;

/** Every way a request can end. Messages live in {@code Messages}; codes are persisted by name. */
enum Outcome {
    CONFIRMED_RUNNING(true),
    CONFIRMED_STOPPED(true),
    BUSY(false),
    INVALID_REQUEST(false),
    /** Accessibility off: Android Auto settings were opened for the user to tap the menu. */
    MANUAL_MODE(false),
    LOCKED(false),
    SETTINGS_UNAVAILABLE(false),
    SETTINGS_NOT_SHOWN(false),
    LEFT_ANDROID_AUTO(false),
    MENU_NOT_FOUND(false),
    AMBIGUOUS_MENU(false),
    CLICK_FAILED(false),
    MENU_NOT_CONFIRMED(false),
    TIMEOUT(false),
    UNEXPECTED_SCREEN(false),
    INTERRUPTED(false);

    final boolean success;

    Outcome(boolean success) { this.success = success; }

    /** BUSY must not overwrite the result of the request that is still running. */
    boolean recordable() { return this != BUSY; }

    /**
     * Whether a request started from the main app may bring the app back afterwards. Never after
     * the user switched away, locked the phone, or the service was interrupted.
     */
    boolean returnsToApp() {
        return switch (this) {
            case LOCKED, LEFT_ANDROID_AUTO, INTERRUPTED, BUSY, MANUAL_MODE -> false;
            default -> true;
        };
    }

    static Outcome parse(String value) {
        if (value == null) return null;
        for (Outcome o : values()) if (o.name().equals(value)) return o;
        return null;
    }
}
