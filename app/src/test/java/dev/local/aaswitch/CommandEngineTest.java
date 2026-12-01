package dev.local.aaswitch;

import static dev.local.aaswitch.ServerPlan.Command.RESTART;
import static dev.local.aaswitch.ServerPlan.Command.START;
import static dev.local.aaswitch.ServerPlan.Command.STOP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.function.Supplier;

import org.junit.Test;

public class CommandEngineTest {
    private long now = 1_000;
    private int ticks;

    /** Runs the engine until it finishes, feeding the given screen; fails on runaway loops. */
    private CommandEngine.Step run(CommandEngine e, Supplier<UiNode> screen, Supplier<Boolean> locked) {
        now += CommandEngine.FIRST_TICK_MS;
        for (ticks = 0; ticks < 1_000; ticks++) {
            boolean l = locked.get();
            CommandEngine.Step s = e.tick(now, l, l ? null : screen.get());
            assertNotNull("engine went idle without an outcome", s);
            if (s.done) {
                assertFalse(e.isActive());
                return s;
            }
            assertTrue(s.delayMs > 0);
            now += s.delayMs;
        }
        throw new AssertionError("engine did not terminate");
    }

    private CommandEngine.Step run(ServerPlan.Command c, FakeAndroidAuto aa) {
        CommandEngine e = new CommandEngine();
        assertTrue(e.tryBegin(c, now));
        return run(e, aa::root, () -> false);
    }

    private void assertTimeBounded() {
        assertTrue("took too long", now - 1_000 <= CommandEngine.TOTAL_TIMEOUT_MS + CommandEngine.FIRST_TICK_MS + 1_000);
    }

    // ---- start / stop / restart from both initial states ----

    @Test public void restartWhileRunning() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        CommandEngine.Step s = run(RESTART, aa);
        assertEquals(Outcome.CONFIRMED_RUNNING, s.outcome);
        assertEquals(RESTART, s.command);
        assertEquals(1, aa.stopClicks);
        assertEquals(1, aa.startClicks);
        assertEquals(3, aa.overflowClicks);
        assertTrue(aa.serverRunning);
        assertTimeBounded();
    }

    @Test public void restartWhileStoppedOnlyStarts() {
        FakeAndroidAuto aa = new FakeAndroidAuto(false);
        assertEquals(Outcome.CONFIRMED_RUNNING, run(RESTART, aa).outcome);
        assertEquals(0, aa.stopClicks);
        assertEquals(1, aa.startClicks);
    }

    @Test public void startWhileStopped() {
        FakeAndroidAuto aa = new FakeAndroidAuto(false);
        assertEquals(Outcome.CONFIRMED_RUNNING, run(START, aa).outcome);
        assertEquals(1, aa.startClicks);
    }

    @Test public void startWhileRunningIsIdempotent() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        assertEquals(Outcome.CONFIRMED_RUNNING, run(START, aa).outcome);
        assertEquals(0, aa.startClicks + aa.stopClicks);
    }

    @Test public void stopWhileRunning() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        assertEquals(Outcome.CONFIRMED_STOPPED, run(STOP, aa).outcome);
        assertEquals(1, aa.stopClicks);
        assertFalse(aa.serverRunning);
    }

    @Test public void stopWhileStoppedIsIdempotent() {
        FakeAndroidAuto aa = new FakeAndroidAuto(false);
        assertEquals(Outcome.CONFIRMED_STOPPED, run(STOP, aa).outcome);
        assertEquals(0, aa.startClicks + aa.stopClicks);
    }

    // ---- stale / ambiguous / missing menu ----

    @Test public void staleMenuFailsClosedWithoutReclicking() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        aa.delayedToggle = true; // click accepted, but menu keeps showing the old state
        CommandEngine.Step s = run(RESTART, aa);
        assertEquals(Outcome.MENU_NOT_CONFIRMED, s.outcome);
        assertEquals(1, aa.stopClicks);
        assertEquals(0, aa.startClicks);
        assertTimeBounded();
    }

    @Test public void staleMenuThatCatchesUpSucceeds() {
        FakeAndroidAuto aa = new FakeAndroidAuto(false);
        aa.delayedToggle = true;
        aa.popupDisplaysStateAtOpen = false; // live popup: eventually reflects the change
        CommandEngine e = new CommandEngine();
        assertTrue(e.tryBegin(START, now));
        int[] calls = {0};
        CommandEngine.Step s = run(e, () -> {
            if (++calls[0] == 12) aa.applyPending();
            return aa.root();
        }, () -> false);
        assertEquals(Outcome.CONFIRMED_RUNNING, s.outcome);
        assertEquals(1, aa.startClicks);
    }

    @Test public void ambiguousMenuDoesNothing() {
        FakeNode root = FakeNode.aa().add(FakeNode.aa("Start head unit server").clickable(),
                FakeNode.aa("Stop head unit server").clickable());
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        assertEquals(Outcome.AMBIGUOUS_MENU, run(e, () -> root, () -> false).outcome);
        assertEquals(0, ((FakeNode) root.children.get(0)).clicks + root.children.get(1).clicks);
    }

    @Test public void developerModeMissingFailsWithoutTappingMenuItems() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        aa.developerMode = false;
        assertEquals(Outcome.MENU_NOT_FOUND, run(RESTART, aa).outcome);
        assertEquals(0, aa.startClicks + aa.stopClicks);
        assertEquals(1, aa.overflowClicks);
    }

    @Test public void unsupportedLanguageFailsClosedWithoutAnyTap() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        aa.english = false;
        assertEquals(Outcome.MENU_NOT_FOUND, run(RESTART, aa).outcome);
        assertEquals(0, aa.startClicks + aa.stopClicks + aa.overflowClicks);
        assertTrue("should fail fast, not at the total timeout",
                now - 1_000 < CommandEngine.RECOGNIZE_TIMEOUT_MS + 2_000);
    }

    @Test public void overflowThatNeverOpensIsBounded() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        aa.overflowOpensMenu = false;
        assertEquals(Outcome.MENU_NOT_FOUND, run(RESTART, aa).outcome);
        assertEquals(CommandEngine.MAX_OVERFLOW_CLICKS, aa.overflowClicks);
    }

    @Test public void failedClickIsReportedAndNotRetried() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        aa.itemClickFails = true;
        assertEquals(Outcome.CLICK_FAILED, run(RESTART, aa).outcome);
        assertEquals(0, aa.stopClicks);
        assertTrue(aa.serverRunning);
    }

    @Test public void hugeScreenIsRejected() {
        FakeNode root = FakeNode.aa();
        for (int i = 0; i < MenuReader.MAX_NODES + 1; i++) root.add(FakeNode.aa("x"));
        CommandEngine e = new CommandEngine();
        e.tryBegin(START, now);
        assertEquals(Outcome.UNEXPECTED_SCREEN, run(e, () -> root, () -> false).outcome);
    }

    // ---- timeouts ----

    @Test public void settingsNeverAppearing() {
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        assertEquals(Outcome.SETTINGS_NOT_SHOWN, run(e, () -> null, () -> false).outcome);
        assertTrue(now - 1_000 <= CommandEngine.APPEAR_TIMEOUT_MS + 1_000);
    }

    @Test public void foreignAppBeforeAndroidAutoIsWaitedOutThenTimesOut() {
        FakeNode other = new FakeNode("com.example.launcher");
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        assertEquals(Outcome.SETTINGS_NOT_SHOWN, run(e, () -> other, () -> false).outcome);
        assertEquals(0, other.contentReads + other.childReads);
    }

    @Test public void repeatedStaleItemAfterClickEndsNotConfirmed() {
        FakeNode stop = FakeNode.aa("Stop head unit server").clickable();
        FakeNode stale = FakeNode.aa().add(stop);
        CommandEngine e = new CommandEngine();
        e.tryBegin(STOP, now);
        // First action clicks Stop; afterwards the same stale Stop item keeps appearing forever.
        CommandEngine.Step s = run(e, () -> stale, () -> false);
        assertEquals(Outcome.MENU_NOT_CONFIRMED, s.outcome);
        assertEquals(1, stop.clicks);
        assertTimeBounded();
    }

    // ---- lock / foreground / cancellation / lifecycle ----

    @Test public void lockCancelsImmediatelyWithoutReading() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        int[] reads = {0};
        CommandEngine.Step s = run(e, () -> { reads[0]++; return aa.root(); }, () -> true);
        assertEquals(Outcome.LOCKED, s.outcome);
        assertEquals(0, reads[0]);
    }

    @Test public void lockMidOperationCancels() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        CommandEngine.Step s = run(e, aa::root, () -> aa.stopClicks > 0);
        assertEquals(Outcome.LOCKED, s.outcome);
        assertEquals(0, aa.startClicks);
    }

    @Test public void foregroundChangeAfterAndroidAutoCancels() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        FakeNode other = new FakeNode("com.example.messenger");
        other.text = "Stop head unit server";
        CommandEngine e = new CommandEngine();
        e.tryBegin(RESTART, now);
        CommandEngine.Step s = run(e, () -> aa.stopClicks > 0 ? other : aa.root(), () -> false);
        assertEquals(Outcome.LEFT_ANDROID_AUTO, s.outcome);
        assertEquals(0, other.contentReads);
        assertEquals(0, aa.startClicks);
    }

    @Test public void transientNullRootDoesNotCancel() {
        FakeAndroidAuto aa = new FakeAndroidAuto(false);
        CommandEngine e = new CommandEngine();
        e.tryBegin(START, now);
        int[] i = {0};
        CommandEngine.Step s = run(e, () -> (++i[0] % 3 == 0) ? null : aa.root(), () -> false);
        assertEquals(Outcome.CONFIRMED_RUNNING, s.outcome);
    }

    @Test public void concurrentRequestIsRejectedAndDoesNotDisturbActiveOne() {
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        CommandEngine e = new CommandEngine();
        assertTrue(e.tryBegin(RESTART, now));
        assertFalse(e.tryBegin(STOP, now + 10));
        assertFalse(e.tryBegin(RESTART, now + 20));
        assertEquals(RESTART, e.activeCommand());
        assertEquals(Outcome.CONFIRMED_RUNNING, run(e, aa::root, () -> false).outcome);
    }

    @Test public void nullCommandIsRejected() {
        CommandEngine e = new CommandEngine();
        assertFalse(e.tryBegin(null, now));
        assertFalse(e.isActive());
    }

    @Test public void cancelEndsRequestOnceAndEngineIsReusable() {
        CommandEngine e = new CommandEngine();
        assertNull(e.cancel(Outcome.INTERRUPTED));
        e.tryBegin(STOP, now);
        CommandEngine.Step s = e.cancel(Outcome.INTERRUPTED);
        assertNotNull(s);
        assertTrue(s.done);
        assertEquals(Outcome.INTERRUPTED, s.outcome);
        assertEquals(STOP, s.command);
        assertNull(e.cancel(Outcome.INTERRUPTED));
        assertNull(e.tick(now, false, FakeNode.aa()));
        FakeAndroidAuto aa = new FakeAndroidAuto(true);
        assertTrue(e.tryBegin(STOP, now));
        assertEquals(Outcome.CONFIRMED_STOPPED, run(e, aa::root, () -> false).outcome);
    }

    @Test public void idleEngineDoesNothing() {
        CommandEngine e = new CommandEngine();
        FakeNode root = FakeNode.aa("Start head unit server").clickable();
        assertNull(e.tick(now, false, root));
        assertEquals(0, root.clicks + root.contentReads);
    }

    @Test public void noClickBeforeSettleDelay() {
        FakeNode start = FakeNode.aa("Start head unit server").clickable();
        FakeNode root = FakeNode.aa().add(start);
        CommandEngine e = new CommandEngine();
        e.tryBegin(START, now);
        CommandEngine.Step s = e.tick(now + 1, false, root);
        assertFalse(s.done);
        assertEquals(0, start.clicks);
        e.tick(now + CommandEngine.SETTLE_MS + 2, false, root);
        assertEquals(1, start.clicks);
    }

    @Test public void outcomeFlags() {
        assertTrue(Outcome.CONFIRMED_RUNNING.success);
        assertTrue(Outcome.CONFIRMED_STOPPED.success);
        for (Outcome o : Outcome.values()) {
            if (o != Outcome.CONFIRMED_RUNNING && o != Outcome.CONFIRMED_STOPPED) assertFalse(o.name(), o.success);
        }
        assertFalse(Outcome.BUSY.recordable());
        assertFalse(Outcome.LEFT_ANDROID_AUTO.returnsToApp());
        assertFalse(Outcome.LOCKED.returnsToApp());
        assertTrue(Outcome.CONFIRMED_RUNNING.returnsToApp());
        assertEquals(Outcome.TIMEOUT, Outcome.parse("TIMEOUT"));
        assertNull(Outcome.parse("Android Auto menu confirms server enabled.")); // legacy prototype value
        assertNull(Origin.parse("SHELL"));
        assertEquals(Origin.TILE, Origin.parse("TILE"));
    }
}
