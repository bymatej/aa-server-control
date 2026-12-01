package dev.local.aaswitch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MenuReaderTest {
    @Test public void nullRootIsNoWindow() {
        assertEquals(MenuReader.Kind.NO_WINDOW, MenuReader.scan(null).kind);
    }

    @Test public void foreignRootIsNeverRead() {
        FakeNode foreign = new FakeNode("com.example.bank");
        foreign.text = "Start head unit server";
        foreign.add(FakeNode.aa("Stop head unit server"));
        assertEquals(MenuReader.Kind.OTHER_APP, MenuReader.scan(foreign).kind);
        assertEquals(0, foreign.contentReads);
        assertEquals(0, foreign.childReads);
    }

    @Test public void foreignSubtreeInsideAaWindowIsSkippedUnread() {
        FakeNode foreign = new FakeNode("com.example.other");
        foreign.text = "Stop head unit server";
        FakeNode hiddenInside = FakeNode.aa("Stop head unit server");
        foreign.add(hiddenInside);
        FakeNode start = FakeNode.aa("Start head unit server");
        FakeNode root = FakeNode.aa().add(foreign, start);
        MenuReader.Scan s = MenuReader.scan(root);
        assertEquals(MenuReader.Kind.START_ITEM, s.kind);
        assertSame(start, s.target);
        assertEquals(0, foreign.contentReads);
        assertEquals(0, foreign.childReads);
        assertEquals(0, hiddenInside.contentReads);
    }

    @Test public void invisibleNodesAreIgnored() {
        FakeNode stop = FakeNode.aa("Stop head unit server");
        stop.visible = false;
        FakeNode root = FakeNode.aa().add(stop, FakeNode.aa("Start head unit server"));
        assertEquals(MenuReader.Kind.START_ITEM, MenuReader.scan(root).kind);
        assertEquals(0, stop.contentReads);
    }

    @Test public void labelsAreCaseAndWhitespaceInsensitiveButExact() {
        assertEquals(MenuReader.Kind.STOP_ITEM, MenuReader.scan(FakeNode.aa().add(FakeNode.aa("  STOP   head unit\nserver "))).kind);
        assertEquals(MenuReader.Kind.UNRECOGNIZED, MenuReader.scan(FakeNode.aa().add(FakeNode.aa("Don't stop head unit server"))).kind);
        assertEquals(MenuReader.Kind.UNRECOGNIZED, MenuReader.scan(FakeNode.aa().add(FakeNode.aa("Server-Start"))).kind);
    }

    @Test public void contentDescriptionMatches() {
        FakeNode more = FakeNode.aa();
        more.description = "More options";
        MenuReader.Scan s = MenuReader.scan(FakeNode.aa().add(more));
        assertEquals(MenuReader.Kind.OVERFLOW_BUTTON, s.kind);
        assertSame(more, s.target);
    }

    @Test public void serverItemWinsOverOverflow() {
        FakeNode more = FakeNode.aa();
        more.description = "More options";
        assertEquals(MenuReader.Kind.START_ITEM,
                MenuReader.scan(FakeNode.aa().add(more, FakeNode.aa("Start head unit server"))).kind);
    }

    @Test public void bothItemsAreAmbiguous() {
        FakeNode root = FakeNode.aa().add(FakeNode.aa("Start head unit server"), FakeNode.aa("Stop head unit server"));
        assertEquals(MenuReader.Kind.AMBIGUOUS, MenuReader.scan(root).kind);
    }

    @Test public void duplicateItemsAreAmbiguous() {
        FakeNode root = FakeNode.aa().add(FakeNode.aa("Stop head unit server"), FakeNode.aa("Stop head unit server"));
        assertEquals(MenuReader.Kind.AMBIGUOUS, MenuReader.scan(root).kind);
    }

    @Test public void labelRepeatedInsideMatchedItemCountsOnce() {
        FakeNode item = FakeNode.aa();
        item.description = "Stop head unit server";
        item.add(FakeNode.aa("Stop head unit server"));
        assertEquals(MenuReader.Kind.STOP_ITEM, MenuReader.scan(FakeNode.aa().add(item)).kind);
    }

    @Test public void traversalIsBounded() {
        FakeNode root = FakeNode.aa();
        for (int i = 0; i < MenuReader.MAX_NODES + 5; i++) root.add(FakeNode.aa("filler"));
        assertEquals(MenuReader.Kind.TOO_LARGE, MenuReader.scan(root).kind);
    }

    @Test public void depthIsBounded() {
        FakeNode root = FakeNode.aa();
        FakeNode n = root;
        for (int i = 0; i < MenuReader.MAX_DEPTH + 3; i++) { FakeNode c = FakeNode.aa(); n.add(c); n = c; }
        n.text = "Start head unit server";
        assertEquals(MenuReader.Kind.UNRECOGNIZED, MenuReader.scan(root).kind);
        assertEquals(0, n.contentReads);
    }

    @Test public void clickUsesNearestClickableAaAncestor() {
        FakeNode row = FakeNode.aa().clickable();
        FakeNode label = FakeNode.aa("Start head unit server");
        row.add(label);
        assertTrue(MenuReader.clickNearest(label));
        assertEquals(1, row.clicks);
        assertEquals(0, label.clicks);
    }

    @Test public void clickRefusesForeignAncestor() {
        FakeNode foreign = new FakeNode("com.example.other").clickable();
        FakeNode label = FakeNode.aa("Start head unit server");
        foreign.add(label);
        assertFalse(MenuReader.clickNearest(label));
        assertEquals(0, foreign.clicks);
    }

    @Test public void clickRefusesDisabledOrHidden() {
        FakeNode disabled = FakeNode.aa("x").clickable();
        disabled.enabled = false;
        assertFalse(MenuReader.clickNearest(disabled));
        FakeNode hidden = FakeNode.aa("x").clickable();
        hidden.visible = false;
        assertFalse(MenuReader.clickNearest(hidden));
        assertEquals(0, disabled.clicks + hidden.clicks);
    }

    @Test public void clickHopsAreBounded() {
        FakeNode top = FakeNode.aa().clickable();
        FakeNode n = top;
        for (int i = 0; i < MenuReader.MAX_CLICK_HOPS + 1; i++) { FakeNode c = FakeNode.aa(); n.add(c); n = c; }
        assertFalse(MenuReader.clickNearest(n));
        assertEquals(0, top.clicks);
    }

    @Test public void clickReportsFrameworkFailure() {
        FakeNode n = FakeNode.aa("x").clickable();
        n.clickResult = false;
        assertFalse(MenuReader.clickNearest(n));
        assertFalse(MenuReader.clickNearest(null));
    }
}
