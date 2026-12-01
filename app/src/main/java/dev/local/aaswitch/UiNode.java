package dev.local.aaswitch;

/**
 * Minimal view of one accessibility node. Lets the menu logic be unit-tested on the JVM with
 * fake trees; the Android implementation lives in {@link AndroidUiTree}.
 */
interface UiNode {
    CharSequence packageName();

    CharSequence text();

    CharSequence contentDescription();

    boolean isVisible();

    boolean isEnabled();

    boolean isClickable();

    int childCount();

    /** May return {@code null}. */
    UiNode child(int index);

    /** May return {@code null}. */
    UiNode parent();

    /** Performs ACTION_CLICK on this exact node; returns the framework's result. */
    boolean click();
}
