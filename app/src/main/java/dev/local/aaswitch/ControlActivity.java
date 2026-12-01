package dev.local.aaswitch;

import android.app.Activity;
import android.os.Bundle;

/**
 * Private, invisible trampoline for widget and tile PendingIntents. Not exported: only this app's
 * immutable PendingIntents can reach it. Extras are strictly validated.
 */
public final class ControlActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState == null) {
            ServerPlan.Command command = ServerPlan.Command.parse(getIntent().getStringExtra(CommandLauncher.EXTRA_COMMAND));
            Origin origin = Origin.parse(getIntent().getStringExtra(CommandLauncher.EXTRA_ORIGIN));
            if (origin == Origin.APP || origin == Origin.ROUTINE) origin = null; // not valid via this entry
            CommandLauncher.launch(this, command, origin);
        }
        finish();
    }
}
