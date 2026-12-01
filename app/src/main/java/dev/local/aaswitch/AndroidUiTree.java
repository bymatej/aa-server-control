package dev.local.aaswitch;

import android.os.Build;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapts {@link AccessibilityNodeInfo} to {@link UiNode} for exactly one tick and releases every
 * node it obtained when closed. Node count is capped independently of {@link MenuReader}.
 */
final class AndroidUiTree implements AutoCloseable {
    private static final int MAX_WRAPPED = MenuReader.MAX_NODES + 64;
    private final List<AccessibilityNodeInfo> owned = new ArrayList<>();

    UiNode wrap(AccessibilityNodeInfo info) {
        if (info == null) return null;
        owned.add(info);
        if (owned.size() > MAX_WRAPPED) return null;
        return new Node(info);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void close() {
        // recycle() is a no-op from API 33; still required to avoid pool exhaustion below that.
        if (Build.VERSION.SDK_INT < 33) {
            for (AccessibilityNodeInfo info : owned) {
                try {
                    info.recycle();
                } catch (IllegalStateException ignored) {
                    // Already recycled: nothing else to release.
                }
            }
        }
        owned.clear();
    }

    private final class Node implements UiNode {
        private final AccessibilityNodeInfo info;

        Node(AccessibilityNodeInfo info) { this.info = info; }

        @Override public CharSequence packageName() { return info.getPackageName(); }
        @Override public CharSequence text() { return info.getText(); }
        @Override public CharSequence contentDescription() { return info.getContentDescription(); }
        @Override public boolean isVisible() { return info.isVisibleToUser(); }
        @Override public boolean isEnabled() { return info.isEnabled(); }
        @Override public boolean isClickable() { return info.isClickable(); }
        @Override public int childCount() { return info.getChildCount(); }
        @Override public UiNode child(int index) { return wrap(info.getChild(index)); }
        @Override public UiNode parent() { return wrap(info.getParent()); }
        @Override public boolean click() { return info.performAction(AccessibilityNodeInfo.ACTION_CLICK); }
    }
}
