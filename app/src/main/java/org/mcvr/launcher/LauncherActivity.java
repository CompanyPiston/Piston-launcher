package org.mcvr.launcher;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.io.File;

import pojlib.API;
import pojlib.GameActivity;
import pojlib.install.ForgeProcessors;
import pojlib.util.Constants;
import pojlib.util.json.MinecraftInstances;

/**
 * Plain-Android launcher screen (no Unity): login, loader + Minecraft version, Play.
 * Shown as a 2D panel on Quest; Vivecraft takes the headset into immersive mode once the game starts.
 */
public class LauncherActivity extends GameActivity {
    private static final String[] LOADERS = {"Fabric", "Quilt", "Forge", "NeoForge"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView accountView, statusView;
    private Spinner loaderSpinner, versionSpinner;
    private EditText nameEdit;
    private Button loginButton, playButton;
    private ProgressBar progress;
    private volatile boolean busy = false;
    private volatile String lastLoader = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        loadVersions(LOADERS[0]);
        autoLogin();
        ui.post(poller);
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView label(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        t.setPadding(0, dp(12), 0, dp(4));
        return t;
    }

    private void buildUi() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(32), dp(24), dp(32), dp(24));

        TextView title = new TextView(this);
        title.setText("McVR Launcher");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        col.addView(title);

        accountView = label("Not logged in");
        col.addView(accountView);
        loginButton = new Button(this);
        loginButton.setText("Log in with Microsoft");
        loginButton.setOnClickListener(v -> {
            accountView.setText("Contacting Microsoft...");
            API.login(this, null);
        });
        col.addView(loginButton);

        col.addView(label("Mod loader"));
        loaderSpinner = new Spinner(this);
        loaderSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, LOADERS));
        loaderSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { loadVersions(LOADERS[pos]); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        col.addView(loaderSpinner);

        col.addView(label("Minecraft version"));
        versionSpinner = new Spinner(this);
        versionSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { suggestName(); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        col.addView(versionSpinner);

        col.addView(label("Instance name"));
        nameEdit = new EditText(this);
        nameEdit.setSingleLine(true);
        col.addView(nameEdit);

        playButton = new Button(this);
        playButton.setText("Install / Play");
        playButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        playButton.setOnClickListener(v -> onPlay());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(20);
        col.addView(playButton, lp);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        col.addView(progress);

        statusView = label("");
        statusView.setGravity(Gravity.START);
        col.addView(statusView);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(col);
        setContentView(scroll);
    }

    private void suggestName() {
        Object v = versionSpinner.getSelectedItem();
        if (v != null) nameEdit.setText(LOADERS[loaderSpinner.getSelectedItemPosition()] + "-" + v);
    }

    private void loadVersions(String loader) {
        lastLoader = loader;
        status("Loading " + loader + " versions...");
        new Thread(() -> {
            String[] versions = API.getSupportedVersions(this, loader);
            ui.post(() -> {
                if (!loader.equals(lastLoader)) return; // user already picked another loader
                versionSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, versions));
                status(versions.length == 0 ? "No versions listed for " + loader : "");
                suggestName();
            });
        }).start();
    }

    private void autoLogin() {
        File[] accounts = new File(getFilesDir(), "accounts").listFiles((d, n) -> n.endsWith(".json"));
        if (accounts == null || accounts.length == 0) return;
        String uuid = accounts[0].getName().replace(".json", "");
        new Thread(() -> API.login(this, uuid)).start();
    }

    private final Runnable poller = new Runnable() {
        @Override public void run() {
            if (API.currentAcc != null) {
                accountView.setText("Logged in as " + API.currentAcc.username);
            } else if (API.msaMessage != null && !API.msaMessage.isEmpty()) {
                accountView.setText(API.msaMessage); // contains the device code and microsoft.com/link
            }
            if (busy) progress.setProgress((int) API.getDownloadPercentage());
            ui.postDelayed(this, 500);
        }
    };

    private void status(String s) { ui.post(() -> statusView.setText(s)); }

    private void setBusy(boolean b) {
        busy = b;
        ui.post(() -> {
            playButton.setEnabled(!b);
            loaderSpinner.setEnabled(!b);
            versionSpinner.setEnabled(!b);
            loginButton.setEnabled(!b);
        });
    }

    private void onPlay() {
        if (API.currentAcc == null) { status("Log in first."); return; }
        Object ver = versionSpinner.getSelectedItem();
        if (ver == null) { status("Pick a Minecraft version."); return; }
        final String loader = LOADERS[loaderSpinner.getSelectedItemPosition()];
        final String version = ver.toString();
        final String name = nameEdit.getText().toString().trim();
        if (name.isEmpty() || name.contains("/") || name.contains("!")) { status("Invalid instance name."); return; }

        setBusy(true);
        new Thread(() -> {
            try {
                MinecraftInstances instances = API.loadAll();
                MinecraftInstances.Instance inst = API.load(instances, name);
                if (inst == null) {
                    status("Installing Minecraft " + version + " + " + loader + " (first run can take several minutes)...");
                    inst = API.createNewInstance(this, instances, name, true, version, loader, null);
                    if (inst == null) { status("Could not create the instance (no " + loader + " build for " + version + "?)."); setBusy(false); return; }
                    API.waitForInstall();
                }

                if (inst.modLoader != null && (inst.modLoader.equals("Forge") || inst.modLoader.equals("NeoForge"))) {
                    String key = ForgeProcessors.key(inst.modLoader, inst.versionName, inst.loaderVersion);
                    if (!ForgeProcessors.isDone(Constants.USER_HOME, key)) {
                        status(inst.modLoader + " files are downloaded, but its installer step is not implemented in this build yet. Use Fabric/Quilt for now.");
                        setBusy(false);
                        return;
                    }
                }

                status("Checking game files and mods...");
                API.prelaunch(this, instances, inst);

                status("Starting Minecraft... put the headset on, the game switches to VR.");
                setBusy(false);
                API.launchInstance(this, API.currentAcc, inst); // blocks until the game exits
                restartApp();
            } catch (Throwable t) {
                status("Failed: " + t);
                setBusy(false);
            }
        }, "mcvr-launch").start();
    }
}
