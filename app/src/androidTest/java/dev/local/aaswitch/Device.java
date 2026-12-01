package dev.local.aaswitch;

import android.app.KeyguardManager;
import android.app.UiAutomation;
import android.content.Context;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

import androidx.test.platform.app.InstrumentationRegistry;

import java.io.FileInputStream;
import java.io.IOException;

/** Test-only helpers for emulator state. Never used by the app itself. */
final class Device {
    private Device() { }

    static Context context() { return InstrumentationRegistry.getInstrumentation().getTargetContext(); }

    static void shell(String command) {
        UiAutomation ui = InstrumentationRegistry.getInstrumentation().getUiAutomation();
        try (ParcelFileDescriptor pfd = ui.executeShellCommand(command);
             FileInputStream in = new FileInputStream(pfd.getFileDescriptor())) {
            byte[] buf = new byte[1024];
            while (in.read(buf) != -1) { /* drain */ }
        } catch (IOException ignored) {
            // Best effort.
        }
    }

    /** Wakes the emulator and dismisses an insecure (swipe) keyguard. */
    static boolean wakeAndUnlock() {
        shell("input keyevent KEYCODE_WAKEUP");
        shell("wm dismiss-keyguard");
        KeyguardManager km = context().getSystemService(KeyguardManager.class);
        long end = SystemClock.uptimeMillis() + 5_000;
        while (km.isKeyguardLocked() && SystemClock.uptimeMillis() < end) SystemClock.sleep(200);
        return !km.isKeyguardLocked();
    }

    static void clearState() {
        ResultStore.prefs(context()).edit().clear().commit();
        RoutineOptIn.set(context(), false);
    }
}
