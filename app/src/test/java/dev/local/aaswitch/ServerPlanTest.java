package dev.local.aaswitch;

import static dev.local.aaswitch.ServerPlan.Command.RESTART;
import static dev.local.aaswitch.ServerPlan.Command.START;
import static dev.local.aaswitch.ServerPlan.Command.STOP;
import static dev.local.aaswitch.ServerPlan.Menu.START_AVAILABLE;
import static dev.local.aaswitch.ServerPlan.Menu.STOP_AVAILABLE;
import static dev.local.aaswitch.ServerPlan.Next.CLICK_START;
import static dev.local.aaswitch.ServerPlan.Next.CLICK_STOP;
import static dev.local.aaswitch.ServerPlan.Next.SUCCESS;
import static dev.local.aaswitch.ServerPlan.Next.WAIT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Ported from the prototype's tests/ServerPlanTest.java and extended. */
public class ServerPlanTest {
    private static void step(ServerPlan p, ServerPlan.Menu menu, ServerPlan.Next expected) {
        ServerPlan.Next actual = p.observe(menu);
        assertEquals(expected, actual);
        p.accepted(actual);
    }

    @Test public void restartWhileRunningStopsThenStartsWithStaleWaits() {
        ServerPlan p = new ServerPlan(RESTART);
        step(p, STOP_AVAILABLE, CLICK_STOP);
        step(p, STOP_AVAILABLE, WAIT);
        step(p, START_AVAILABLE, CLICK_START);
        step(p, START_AVAILABLE, WAIT);
        step(p, STOP_AVAILABLE, SUCCESS);
        assertTrue(p.isDone());
        step(p, STOP_AVAILABLE, WAIT);
    }

    @Test public void restartWhileStoppedOnlyStarts() {
        ServerPlan p = new ServerPlan(RESTART);
        step(p, START_AVAILABLE, CLICK_START);
        step(p, STOP_AVAILABLE, SUCCESS);
    }

    @Test public void startWhenRunningIsNoop() { step(new ServerPlan(START), STOP_AVAILABLE, SUCCESS); }

    @Test public void startWhenStopped() {
        ServerPlan p = new ServerPlan(START);
        step(p, START_AVAILABLE, CLICK_START);
        step(p, START_AVAILABLE, WAIT);
        step(p, STOP_AVAILABLE, SUCCESS);
    }

    @Test public void stopWhenStoppedIsNoop() { step(new ServerPlan(STOP), START_AVAILABLE, SUCCESS); }

    @Test public void stopWhenRunning() {
        ServerPlan p = new ServerPlan(STOP);
        step(p, STOP_AVAILABLE, CLICK_STOP);
        step(p, STOP_AVAILABLE, WAIT);
        step(p, START_AVAILABLE, SUCCESS);
    }

    @Test public void nullMenuWaits() { assertEquals(WAIT, new ServerPlan(START).observe(null)); }

    @Test(expected = IllegalArgumentException.class)
    public void nullCommandRejected() { new ServerPlan(null); }

    @Test public void parseIsStrict() {
        assertEquals(RESTART, ServerPlan.Command.parse("RESTART"));
        assertNull(ServerPlan.Command.parse("restart"));
        assertNull(ServerPlan.Command.parse(" START"));
        assertNull(ServerPlan.Command.parse(""));
        assertNull(ServerPlan.Command.parse(null));
        assertNull(ServerPlan.Command.parse("FORMAT_PHONE"));
    }
}
