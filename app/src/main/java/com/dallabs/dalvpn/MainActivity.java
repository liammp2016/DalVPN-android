package com.dallabs.dalvpn;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int REQUEST_CONFIG = 4101;
    private static final int REQUEST_VPN_PERMISSION = 4102;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private GoBackend backend;
    private Config config;
    private String configText;
    private TextView statusView;
    private TextView configView;
    private Button connectButton;
    private boolean connected = false;
    private boolean permissionPending = false;

    private final Tunnel tunnel = new Tunnel() {
        @Override
        public String getName() {
            return "DalVPN";
        }

        @Override
        public void onStateChange(State state) {
            runOnUiThread(() -> {
                connected = state == State.UP;
                showStatus(connected ? "CONNECTED" : "DISCONNECTED",
                        connected ? Color.rgb(92, 220, 155) : Color.rgb(180, 190, 210));
                connectButton.setText(connected ? "DISCONNECT" : "CONNECT");
            });
        }
    };

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        return b;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        backend = new GoBackend(this);
        buildScreen();
        loadSavedConfig();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(44), dp(24), dp(24));
        root.setBackgroundColor(Color.rgb(9, 12, 22));

        TextView brand = text("DALVPN", 15, Color.rgb(185, 155, 255), true);
        brand.setLetterSpacing(0.22f);
        root.addView(brand);

        TextView title = text("Private connection.", 28, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = dp(38);
        root.addView(title, titleParams);

        statusView = text("DISCONNECTED", 13, Color.rgb(180, 190, 210), true);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(18), dp(10), dp(18), dp(10));
        statusView.setBackgroundColor(Color.rgb(30, 25, 48));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(28);
        root.addView(statusView, statusParams);

        configView = text("No WireGuard configuration loaded", 14,
                Color.rgb(185, 192, 207), false);
        configView.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams configParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        configParams.topMargin = dp(28);
        root.addView(configView, configParams);

        Button importButton = button("Import WireGuard config");
        LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        importParams.topMargin = dp(24);
        root.addView(importButton, importParams);
        importButton.setOnClickListener(v -> openConfigPicker());

        connectButton = button("CONNECT");
        LinearLayout.LayoutParams connectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        connectParams.topMargin = dp(12);
        root.addView(connectButton, connectParams);
        connectButton.setOnClickListener(v -> toggleConnection());

        TextView note = text(
                "DalVPN uses the WireGuard tunnel engine. Import a valid .conf file from your VPN server first. "
                + "The configuration is stored privately on this device. Never share it: it contains private keys.",
                12, Color.rgb(135, 145, 165), false);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(dp(4), 1.0f);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = dp(28);
        root.addView(note, noteParams);

        TextView footer = text("DAL LABS  •  WIREGUARD", 11,
                Color.rgb(105, 115, 137), true);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerParams.topMargin = dp(36);
        root.addView(footer, footerParams);

        setContentView(root);
    }

    private void showStatus(String label, int color) {
        statusView.setText(label);
        statusView.setTextColor(color);
    }

    private void openConfigPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/plain", "application/octet-stream"});
        startActivityForResult(intent, REQUEST_CONFIG);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CONFIG && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) return;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new IllegalStateException("Could not open selected file");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                String candidate = out.toString(StandardCharsets.UTF_8.name());

                Config parsed = parseConfig(candidate);
                saveConfig(candidate);
                configText = candidate;
                config = parsed;
                configView.setText("WireGuard configuration loaded");
                Toast.makeText(this, "Configuration imported", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "Invalid config: " + safeMessage(e), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == REQUEST_VPN_PERMISSION) {
            if (resultCode == RESULT_OK && permissionPending) {
                permissionPending = false;
                connectNow();
            } else {
                permissionPending = false;
                Toast.makeText(this, "VPN permission was not granted", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Config parseConfig(String raw) throws Exception {
        byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
        return Config.parse(new ByteArrayInputStream(bytes));
    }

    private void saveConfig(String raw) throws Exception {
        File file = new File(getFilesDir(), "wireguard.conf");
        try (FileOutputStream out = new FileOutputStream(file, false)) {
            out.write(raw.getBytes(StandardCharsets.UTF_8));
        }
    }

    private void loadSavedConfig() {
        File file = new File(getFilesDir(), "wireguard.conf");
        if (!file.exists()) return;
        try (FileInputStream in = new FileInputStream(file);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            configText = out.toString(StandardCharsets.UTF_8.name());
            config = parseConfig(configText);
            configView.setText("WireGuard configuration loaded");
        } catch (Exception e) {
            config = null;
            configText = null;
            configView.setText("Saved configuration could not be read. Import it again.");
        }
    }

    private void toggleConnection() {
        if (connected) {
            executor.execute(() -> {
                try {
                    backend.setState(tunnel, Tunnel.State.DOWN, null);
                } catch (Exception e) {
                    showError(e);
                }
            });
            return;
        }

        if (config == null) {
            Toast.makeText(this, "Import a valid WireGuard .conf file first", Toast.LENGTH_LONG).show();
            return;
        }

        Intent permissionIntent = GoBackend.VpnService.prepare(this);
        if (permissionIntent != null) {
            permissionPending = true;
            startActivityForResult(permissionIntent, REQUEST_VPN_PERMISSION);
        } else {
            connectNow();
        }
    }

    private void connectNow() {
        if (config == null) return;
        showStatus("CONNECTING…", Color.rgb(255, 195, 95));
        executor.execute(() -> {
            try {
                backend.setState(tunnel, Tunnel.State.UP, config);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    connected = false;
                    connectButton.setText("CONNECT");
                    showStatus("CONNECTION FAILED", Color.rgb(255, 125, 125));
                    Toast.makeText(this, "Connection failed: " + safeMessage(e), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private void showError(Exception e) {
        runOnUiThread(() -> Toast.makeText(this,
                "VPN error: " + safeMessage(e), Toast.LENGTH_LONG).show());
    }

    private String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null || message.trim().isEmpty()
                ? e.getClass().getSimpleName() : message;
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
