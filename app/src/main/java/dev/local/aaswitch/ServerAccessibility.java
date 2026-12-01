package dev.local.aaswitch;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

import java.lang.ref.WeakReference;

/**
 * Narrow accessibility service: acts only while a user-requested command is active, only on
 * Android Auto's own window, and never uses gestures, global actions, screenshots or logging.
 * Incoming events are ignored; there is no idle work.
 */
public final class ServerAccessibility extends AccessibilityService {
    private static WeakReference<ServerAccessibility> current = new WeakReference<>(null);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final CommandEngine engine = new CommandEngine();
    private final Runnable tick = this::tick;
    private Origin origin;

    /** The connected service in this process, or null if accessibility is off. Main thread only. */
    static ServerAccessibility connected() { return current.get(); }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        current = new WeakReference<>(this);
        ServerWidget.refreshAll(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Intentionally empty: work happens only in bounded ticks of an explicit request.
    }

    @Override
    public void onInterrupt() {
        abort(Outcome.INTERRUPTED);
    }

    @Override
    public boolean onUnbind(Intent intent) {
        release();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        release();
        super.onDestroy();
    }

    private void release() {
        abort(Outcome.INTERRUPTED);
        handler.removeCallbacksAndMessages(null);
        if (current.get() == this) current = new WeakReference<>(null);
    }

    boolean isBusy() { return engine.isActive(); }

    /** Starts a request. Returns false if another request is active (caller reports BUSY). */
    boolean begin(ServerPlan.Command command, Origin from) {
        if (!engine.tryBegin(command, SystemClock.uptimeMillis())) return false;
        origin = from;
        handler.postDelayed(tick, CommandEngine.FIRST_TICK_MS);
        return true;
    }

    void abort(Outcome why) {
        CommandEngine.Step step = engine.cancel(why);
        if (step != null) deliver(step);
    }

    private boolean lockedOrAsleep() {
        KeyguardManager keyguard = getSystemService(KeyguardManager.class);
        PowerManager power = getSystemService(PowerManager.class);
        return (keyguard != null && keyguard.isKeyguardLocked()) || (power != null && !power.isInteractive());
    }

    private void tick() {
        CommandEngine.Step step;
        try (AndroidUiTree tree = new AndroidUiTree()) {
            boolean locked = lockedOrAsleep();
            UiNode root = locked ? null : tree.wrap(getRootInActiveWindow());
            step = engine.tick(SystemClock.uptimeMillis(), locked, root);
        } catch (RuntimeException e) {
            // Fail closed without logging anything about the screen.
            step = engine.cancel(Outcome.UNEXPECTED_SCREEN);
        }
        if (step == null) return;
        if (step.done) deliver(step);
        else handler.postDelayed(tick, step.delayMs);
    }

    private void deliver(CommandEngine.Step step) {
        handler.removeCallbacks(tick);
        Origin from = origin;
        origin = null;
        CommandLauncher.report(this, step.command, step.outcome, from);
        if (from == Origin.APP && step.outcome.returnsToApp()) {
            // Safe navigation back to our own screen; no global Back/Home actions.
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        }
    }
}
