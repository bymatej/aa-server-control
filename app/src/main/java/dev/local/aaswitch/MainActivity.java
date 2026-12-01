package dev.local.aaswitch;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.StatusBarManager;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Insets;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

/** Main screen: commands, last menu result, quick access and setup/help. */
public final class MainActivity extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    private TextView accessibilityStatus;
    private TextView lastResult;
    private TextView languageWarning;
    private ProgressBar progress;
    private Button restart;
    private Button start;
    private Button stop;
    private CompoundButton routineSwitch;
    private int basePaddingLeft, basePaddingTop, basePaddingRight, basePaddingBottom;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        applyInsets(findViewById(R.id.scroll));

        accessibilityStatus = findViewById(R.id.accessibility_status);
        lastResult = findViewById(R.id.last_result);
        languageWarning = findViewById(R.id.language_warning);
        progress = findViewById(R.id.progress);
        restart = findViewById(R.id.button_restart);
        start = findViewById(R.id.button_start);
        stop = findViewById(R.id.button_stop);
        routineSwitch = findViewById(R.id.switch_routine);

        restart.setOnClickListener(v -> command(ServerPlan.Command.RESTART));
        start.setOnClickListener(v -> command(ServerPlan.Command.START));
        stop.setOnClickListener(v -> command(ServerPlan.Command.STOP));
        findViewById(R.id.button_widget).setOnClickListener(v -> requestWidget());
        findViewById(R.id.button_tile).setOnClickListener(v -> requestTile());
        findViewById(R.id.button_aa_settings).setOnClickListener(v -> openAndroidAutoSettings());
        findViewById(R.id.button_accessibility).setOnClickListener(v ->
                safeStart(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        findViewById(R.id.button_app_info).setOnClickListener(v ->
                safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null))));
        findViewById(R.id.button_help).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.help_title)
                .setMessage(R.string.help_body)
                .setPositiveButton(android.R.string.ok, null)
                .show());
        routineSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (checked != RoutineOptIn.isEnabled(this)) RoutineOptIn.set(this, checked);
        });
    }

    @SuppressWarnings("deprecation") // setDecorFitsSystemWindows: only called below API 35
    private void applyInsets(View scroll) {
        basePaddingLeft = scroll.getPaddingLeft();
        basePaddingTop = scroll.getPaddingTop();
        basePaddingRight = scroll.getPaddingRight();
        basePaddingBottom = scroll.getPaddingBottom();
        if (Build.VERSION.SDK_INT >= 30) {
            // Edge-to-edge on API 30+ (enforced by the system from API 35): pad for bars,
            // cutouts and foldable hinges.
            if (Build.VERSION.SDK_INT < 35) getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(basePaddingLeft + bars.left, basePaddingTop + bars.top,
                        basePaddingRight + bars.right, basePaddingBottom + bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ResultStore.prefs(this).registerOnSharedPreferenceChangeListener(this);
        refresh();
    }

    @Override
    protected void onPause() {
        ResultStore.prefs(this).unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        refresh();
    }

    private void refresh() {
        ServerAccessibility service = ServerAccessibility.connected();
        boolean busy = service != null && service.isBusy();
        accessibilityStatus.setText(service != null ? R.string.accessibility_ready : R.string.accessibility_setup_required);
        progress.setVisibility(busy ? View.VISIBLE : View.GONE);
        restart.setEnabled(!busy);
        start.setEnabled(!busy);
        stop.setEnabled(!busy);

        ResultStore.Last last = ResultStore.read(this);
        if (last == null) {
            lastResult.setText(R.string.last_result_none);
        } else {
            lastResult.setText(getString(R.string.last_result_format,
                    Messages.outcome(this, last.outcome), Messages.command(this, last.command),
                    Messages.origin(this, last.origin), Messages.time(this, last.timeMs)));
        }
        boolean english = "en".equals(Locale.getDefault().getLanguage());
        languageWarning.setVisibility(english ? View.GONE : View.VISIBLE);
        routineSwitch.setChecked(RoutineOptIn.isEnabled(this));
    }

    private void command(ServerPlan.Command c) {
        CommandLauncher.launch(this, c, Origin.APP);
        refresh();
    }

    private void openAndroidAutoSettings() {
        // Manual shortcut: works without the accessibility service and performs no automation.
        try {
            android.content.Intent settings = CommandLauncher.androidAutoSettings(this);
            if (settings == null) throw new ActivityNotFoundException();
            startActivity(settings);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.outcome_settings_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void safeStart(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.settings_screen_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private void requestWidget() {
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            m.requestPinAppWidget(new ComponentName(this, ServerWidget.class), null, null);
        } else {
            Toast.makeText(this, R.string.widget_manual, Toast.LENGTH_LONG).show();
        }
    }

    private void requestTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            StatusBarManager sbm = getSystemService(StatusBarManager.class);
            if (sbm != null) {
                sbm.requestAddTileService(new ComponentName(this, RestartTile.class), getString(R.string.tile_label),
                        Icon.createWithResource(this, R.drawable.ic_tile), getMainExecutor(), result ->
                                Toast.makeText(this, tileResultMessage(result), Toast.LENGTH_LONG).show());
                return;
            }
        }
        Toast.makeText(this, R.string.tile_manual, Toast.LENGTH_LONG).show();
    }

    private int tileResultMessage(int result) {
        if (Build.VERSION.SDK_INT >= 33) {
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) return R.string.tile_added;
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) return R.string.tile_already_added;
            if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED) return R.string.tile_not_added;
        }
        return R.string.tile_manual;
    }
}
