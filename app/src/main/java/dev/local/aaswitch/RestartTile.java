package dev.local.aaswitch;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Momentary "Restart AA" Quick Settings tile. Not a status toggle. When the device is locked it
 * asks the system for the normal unlock first ({@link #unlockAndRun}); it never bypasses keyguard.
 */
public final class RestartTile extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setLabel(getString(R.string.tile_label));
        tile.setContentDescription(getString(R.string.tile_description));
        tile.setState(Tile.STATE_INACTIVE);
        tile.updateTile();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (isLocked()) unlockAndRun(this::launch);
        else launch();
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("StartActivityAndCollapseDeprecated") // Intent overload only below API 34
    private void launch() {
        if (Build.VERSION.SDK_INT >= 34) {
            // API 34+: the Intent overload throws for apps targeting 34+; PendingIntent is required.
            startActivityAndCollapse(CommandLauncher.pending(this, ServerPlan.Command.RESTART, Origin.TILE));
        } else {
            startActivityAndCollapse(CommandLauncher.controlIntent(this, ServerPlan.Command.RESTART, Origin.TILE)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }
}
