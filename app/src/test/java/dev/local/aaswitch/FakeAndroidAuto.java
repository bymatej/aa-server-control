package dev.local.aaswitch;

/**
 * Behavioural model of the Android Auto settings screen: a main screen with a "More options"
 * button and a popup whose server item is computed when the popup opens (so it can be stale).
 */
final class FakeAndroidAuto {
    boolean serverRunning;
    boolean developerMode = true;
    boolean english = true;
    /** When true, a server click is accepted but the state only changes on {@link #applyPending()}. */
    boolean delayedToggle;
    /** When true, the popup re-renders from the current state while open (no staleness). */
    boolean popupDisplaysStateAtOpen = true;
    boolean itemClickFails;
    boolean overflowOpensMenu = true;

    boolean menuOpen;
    private boolean shownRunning;
    private Boolean pending;
    int startClicks, stopClicks, overflowClicks;

    FakeAndroidAuto(boolean running) { serverRunning = running; }

    void applyPending() {
        if (pending != null) { serverRunning = pending; pending = null; }
    }

    UiNode root() {
        if (menuOpen) {
            FakeNode popup = FakeNode.aa();
            popup.add(row(english ? "Developer settings" : "Entwickler-Einstellungen", null));
            if (developerMode) {
                boolean running = popupDisplaysStateAtOpen ? shownRunning : serverRunning;
                String label = english
                        ? (running ? "Stop head unit server" : "Start head unit server")
                        : (running ? "Head-Unit-Server beenden" : "Head-Unit-Server starten");
                popup.add(row(label, () -> clickItem(!running)));
            }
            popup.add(row(english ? "Help & feedback" : "Hilfe", null));
            return popup;
        }
        FakeNode main = FakeNode.aa();
        FakeNode toolbar = FakeNode.aa();
        FakeNode more = FakeNode.aa().clickable();
        more.description = english ? "More options" : "Weitere Optionen";
        more.onClick = () -> {
            overflowClicks++;
            if (overflowOpensMenu) { menuOpen = true; shownRunning = serverRunning; }
        };
        toolbar.add(FakeNode.aa("Android Auto"), more);
        main.add(toolbar, FakeNode.aa("Connected cars"), FakeNode.aa("Version"));
        return main;
    }

    private FakeNode row(String title, Runnable action) {
        FakeNode row = FakeNode.aa().clickable();
        row.clickResult = !(action != null && itemClickFails);
        row.onClick = () -> {
            menuOpen = false;
            if (action != null) action.run();
        };
        row.add(FakeNode.aa(title));
        return row;
    }

    private void clickItem(boolean start) {
        if (start) startClicks++; else stopClicks++;
        if (delayedToggle) pending = start;
        else serverRunning = start;
    }
}
