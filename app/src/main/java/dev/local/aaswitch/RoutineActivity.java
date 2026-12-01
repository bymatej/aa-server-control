package dev.local.aaswitch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/**
 * Opt-in launcher entry "AA Restart" for Samsung Modes and Routines > Open an app.
 *
 * <p>Disabled in the manifest and only enabled by the user's opt-in. It is exported (launchers
 * require that), so any app may start it while enabled; it therefore ignores all intent data and
 * can only ever request RESTART.
 */
public final class RoutineActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            if (RoutineOptIn.isEnabled(this)) {
                CommandLauncher.launch(this, ServerPlan.Command.RESTART, Origin.ROUTINE);
            } else {
                startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        }
        finish();
    }
}
