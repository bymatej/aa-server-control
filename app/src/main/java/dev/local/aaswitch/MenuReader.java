package dev.local.aaswitch;

import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Bounded, package-checked reader for the Android Auto settings screen.
 *
 * <p>Invariants: nothing is read from a node (text, description or children) until that node's
 * package has been checked against {@link #TARGET_PACKAGE}; foreign or hidden subtrees are never
 * entered; traversal is bounded by {@link #MAX_NODES} and {@link #MAX_DEPTH}; clicks only walk up
 * at most {@link #MAX_CLICK_HOPS} verified ancestors.
 */
final class MenuReader {
    static final String TARGET_PACKAGE = "com.google.android.projection.gearhead";
    static final int MAX_NODES = 400;
    static final int MAX_DEPTH = 32;
    static final int MAX_CLICK_HOPS = 5;

    // English labels. Android Auto's developer overflow menu shows "Start head unit server" /
    // "Stop head unit server" (see developer.android.com/training/cars/testing/dhu); the overflow
    // button uses the standard "More options" description. Other languages are NOT supported.
    static final String[] START_LABELS = {"start head unit server", "start headunit server"};
    static final String[] STOP_LABELS = {"stop head unit server", "stop headunit server"};
    static final String[] OVERFLOW_LABELS = {"more options"};

    enum Kind { NO_WINDOW, OTHER_APP, START_ITEM, STOP_ITEM, OVERFLOW_BUTTON, AMBIGUOUS, UNRECOGNIZED, TOO_LARGE }

    static final class Scan {
        final Kind kind;
        final UiNode target;

        Scan(Kind kind, UiNode target) {
            this.kind = kind;
            this.target = target;
        }
    }

    private MenuReader() { }

    static boolean isTarget(UiNode node) {
        if (node == null) return false;
        CharSequence pkg = node.packageName();
        return pkg != null && TARGET_PACKAGE.contentEquals(pkg);
    }

    static String normalize(CharSequence s) {
        return s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private static boolean matches(UiNode node, String[] labels) {
        String text = normalize(node.text());
        String desc = normalize(node.contentDescription());
        for (String label : labels) if (label.equals(text) || label.equals(desc)) return true;
        return false;
    }

    static Scan scan(UiNode root) {
        if (root == null) return new Scan(Kind.NO_WINDOW, null);
        if (!isTarget(root)) return new Scan(Kind.OTHER_APP, null);

        ArrayDeque<UiNode> nodes = new ArrayDeque<>();
        ArrayDeque<Integer> depths = new ArrayDeque<>();
        nodes.add(root);
        depths.add(0);
        int enqueued = 1;
        UiNode start = null, stop = null, overflow = null;
        int starts = 0, stops = 0;

        while (!nodes.isEmpty()) {
            UiNode n = nodes.poll();
            int depth = depths.poll();
            // Package and visibility first: never read anything from foreign or hidden nodes.
            if (!isTarget(n) || !n.isVisible()) continue;
            if (matches(n, START_LABELS)) { starts++; start = n; continue; }
            if (matches(n, STOP_LABELS)) { stops++; stop = n; continue; }
            if (overflow == null && matches(n, OVERFLOW_LABELS)) { overflow = n; continue; }
            if (depth >= MAX_DEPTH) continue;
            int count = n.childCount();
            for (int i = 0; i < count; i++) {
                if (++enqueued > MAX_NODES) return new Scan(Kind.TOO_LARGE, null);
                UiNode child = n.child(i);
                if (child != null) {
                    nodes.add(child);
                    depths.add(depth + 1);
                }
            }
        }

        if ((starts > 0 && stops > 0) || starts > 1 || stops > 1) return new Scan(Kind.AMBIGUOUS, null);
        if (starts == 1) return new Scan(Kind.START_ITEM, start);
        if (stops == 1) return new Scan(Kind.STOP_ITEM, stop);
        if (overflow != null) return new Scan(Kind.OVERFLOW_BUTTON, overflow);
        return new Scan(Kind.UNRECOGNIZED, null);
    }

    /**
     * Clicks the node or its nearest clickable ancestor. Every node on the way must belong to
     * Android Auto, be visible and enabled; otherwise nothing is clicked.
     */
    static boolean clickNearest(UiNode node) {
        UiNode n = node;
        for (int hop = 0; n != null && hop <= MAX_CLICK_HOPS; hop++) {
            if (!isTarget(n) || !n.isVisible() || !n.isEnabled()) return false;
            if (n.isClickable()) return n.click();
            n = n.parent();
        }
        return false;
    }
}
