package dev.local.aaswitch;

import java.util.ArrayList;
import java.util.List;

/** Test double for {@link UiNode}; counts every read so tests can prove what was never read. */
final class FakeNode implements UiNode {
    static final String AA = MenuReader.TARGET_PACKAGE;

    final String pkg;
    String text;
    String description;
    boolean visible = true;
    boolean enabled = true;
    boolean clickable;
    boolean clickResult = true;
    int clicks;
    int contentReads;
    int childReads;
    FakeNode parent;
    final List<FakeNode> children = new ArrayList<>();
    Runnable onClick;

    FakeNode(String pkg) { this.pkg = pkg; }

    static FakeNode aa() { return new FakeNode(AA); }

    static FakeNode aa(String text) { FakeNode n = aa(); n.text = text; return n; }

    FakeNode clickable() { clickable = true; return this; }

    FakeNode add(FakeNode... kids) {
        for (FakeNode k : kids) { k.parent = this; children.add(k); }
        return this;
    }

    @Override public CharSequence packageName() { return pkg; }
    @Override public CharSequence text() { contentReads++; return text; }
    @Override public CharSequence contentDescription() { contentReads++; return description; }
    @Override public boolean isVisible() { return visible; }
    @Override public boolean isEnabled() { return enabled; }
    @Override public boolean isClickable() { return clickable; }
    @Override public int childCount() { childReads++; return children.size(); }
    @Override public UiNode child(int index) { childReads++; return children.get(index); }
    @Override public UiNode parent() { return parent; }

    @Override
    public boolean click() {
        clicks++;
        if (clickResult && onClick != null) onClick.run();
        return clickResult;
    }
}
