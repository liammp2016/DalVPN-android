package com.dallabs.dalvpn;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;

import java.io.ByteArrayInputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_VPN_PERMISSION = 4102;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private GoBackend backend;
    private Config config;
    private TextInputEditText urlField;
    private TextView statusView, configView;
    private MaterialButton connectButton, importButton;
    private boolean connected = false;
    private boolean permissionPending = false;

    private final Tunnel tunnel = new Tunnel() {
        @Override public String getName() { return "DalVPN"; }
        @Override public void onStateChange(State state) {
            runOnUiThread(() -> {
                connected = state == State.UP;
                renderStatus(connected ? "Connected" : "Not connected");
            });
        }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        backend = new GoBackend(this);
        buildScreen();
        loadSavedConfig();
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView label(String value, int size) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(getColor(com.google.android.material.R.color.material_on_surface_emphasis_medium));
        return view;
    }

    private void buildScreen() {
        int pad = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, dp(38), pad, pad);
        root.setBackgroundColor(getColor(com.google.android.material.R.color.material_dynamic_neutral10));

        TextView brand = new TextView(this);
        brand.setText("DALVPN");
        brand.setTextSize(14);
        brand.setLetterSpacing(0.2f);
        brand.setTextColor(getColor(com.google.android.material.R.color.material_dynamic_primary80));
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(brand);

        TextView heading = new TextView(this);
        heading.setText("Your connection.\nYour control.");
        heading.setTextSize(30);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setTextColor(getColor(com.google.android.material.R.color.material_dynamic_neutral_variant99));
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(-1, -2);
        headingParams.topMargin = dp(22);
        root.addView(heading, headingParams);

        MaterialCardView statusCard = new MaterialCardView(this);
        statusCard.setRadius(dp(28));
        statusCard.setCardElevation(0);
        statusCard.setStrokeWidth(dp(1));
        statusCard.setStrokeColor(getColor(com.google.android.material.R.color.material_dynamic_neutral_variant30));
        statusCard.setCardBackgroundColor(getColor(com.google.android.material.R.color.material_dynamic_neutral20));
        LinearLayout cardContent = new LinearLayout(this);
        cardContent.setOrientation(LinearLayout.VERTICAL);
        cardContent.setGravity(Gravity.CENTER);
        cardContent.setPadding(dp(20), dp(26), dp(20), dp(22));
        statusView = new TextView(this);
        statusView.setText("Not connected");
        statusView.setTextSize(22);
        statusView.setTypeface(null, android.graphics.Typeface.BOLD);
        statusView.setTextColor(getColor(com.google.android.material.R.color.material_dynamic_neutral_variant99));
        cardContent.addView(statusView);
        configView = label("No configuration imported", 13);
        LinearLayout.LayoutParams configParams = new LinearLayout.LayoutParams(-2, -2);
        configParams.topMargin = dp(8);
        cardContent.addView(configView, configParams);
        connectButton = new MaterialButton(this);
        connectButton.setText("Connect");
        connectButton.setCornerRadius(dp(18));
        LinearLayout.LayoutParams connectParams = new LinearLayout.LayoutParams(-1, -2);
        connectParams.topMargin = dp(22);
        cardContent.addView(connectButton, connectParams);
        statusCard.addView(cardContent);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = dp(26);
        root.addView(statusCard, cardParams);
        connectButton.setOnClickListener(v -> toggleConnection());

        TextView section = label("CONFIGURATION", 12);
        section.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, -2);
        sectionParams.topMargin = dp(28);
        root.addView(section, sectionParams);

        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint("HTTPS configuration URL");
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setBoxCornerRadii(dp(16), dp(16), dp(16), dp(16));
        urlField = new TextInputEditText(inputLayout);
        urlField.setSingleLine(true);
        urlField.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        inputLayout.addView(urlField, new ViewGroup.LayoutParams(-1, -2));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, -2);
        inputParams.topMargin = dp(12);
        root.addView(inputLayout, inputParams);

        importButton = new MaterialButton(this);
        importButton.setText("Import from URL");
        importButton.setIconResource(android.R.drawable.stat_sys_download_done);
        importButton.setCornerRadius(dp(16));
        LinearLayout.LayoutParams importParams = new LinearLayout.LayoutParams(-1, -2);
        importParams.topMargin = dp(10);
        root.addView(importButton, importParams);
        importButton.setOnClickListener(v -> importFromUrl());

        MaterialButton pasteButton = new MaterialButton(this, null,
                com.google.android.material.R.attr.materialButtonOutlinedStyle);
        pasteButton.setText("Paste configuration text");
        pasteButton.setCornerRadius(dp(16));
        root.addView(pasteButton, new LinearLayout.LayoutParams(-1, -2));
        pasteButton.setOnClickListener(v -> showPasteDialog());

        TextView footnote = label("WireGuard configs are validated before saving. Use HTTPS links from providers you trust.", 12);
        footnote.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footParams = new LinearLayout.LayoutParams(-1, -2);
        footParams.topMargin = dp(16);
        root.addView(footnote, footParams);
        setContentView(root);
    }

    private void renderStatus(String message) {
        statusView.setText(message);
        connectButton.setText(connected ? "Disconnect" : "Connect");
    }

    private void importFromUrl() {
        String raw = urlField.getText() == null ? "" : urlField.getText().toString().trim();
        Uri uri = Uri.parse(raw);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            urlField.setError("Enter a valid HTTPS URL");
            return;
        }
        importButton.setEnabled(false);
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(raw).openConnection();
                connection.setConnectTimeout(12000);
                connection.setReadTimeout(12000);
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("GET");
                connection.setRequestProperty("Accept", "text/plain");
                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code);
                if (connection.getContentLengthLong() > 65536) throw new IllegalStateException("Config exceeds 64 KiB");
                StringBuilder text = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        text.append(line).append('\n');
                        if (text.length() > 65536) throw new IllegalStateException("Config exceeds 64 KiB");
                    }
                }
                installConfig(text.toString());
            } catch (Exception e) {
                runOnUiThread(() -> {
                    importButton.setEnabled(true);
                    Toast.makeText(this, "Import failed: " + message(e), Toast.LENGTH_LONG).show();
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        });
    }

    private void showPasteDialog() {
        EditText editor = new EditText(this);
        editor.setHint("[Interface] ...");
        editor.setMinLines(8);
        editor.setGravity(Gravity.TOP);
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        new MaterialAlertDialogBuilder(this).setTitle("Paste WireGuard config")
                .setView(editor).setNegativeButton("Cancel", null)
                .setPositiveButton("Import", (dialog, which) -> installConfig(editor.getText().toString()))
                .show();
    }

    private void installConfig(String text) {
        try {
            Config parsed = Config.parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
            MasterKey key = new MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
            android.content.SharedPreferences prefs = EncryptedSharedPreferences.create(
                    this, "dalvpn_config", key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
            prefs.edit().putString("wireguard_config", text).apply();
            config = parsed;
            runOnUiThread(() -> {
                importButton.setEnabled(true);
                configView.setText("WireGuard configuration saved securely");
                Toast.makeText(this, "Configuration imported", Toast.LENGTH_LONG).show();
            });
        } catch (Exception e) {
            runOnUiThread(() -> {
                importButton.setEnabled(true);
                Toast.makeText(this, "Invalid WireGuard config: " + message(e), Toast.LENGTH_LONG).show();
            });
        }
    }

    private void loadSavedConfig() {
        try {
            MasterKey key = new MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build();
            android.content.SharedPreferences prefs = EncryptedSharedPreferences.create(
                    this, "dalvpn_config", key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM);
            String saved = prefs.getString("wireguard_config", null);
            if (saved != null) {
                config = Config.parse(new ByteArrayInputStream(saved.getBytes(StandardCharsets.UTF_8)));
                configView.setText("Saved WireGuard configuration");
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not load saved configuration", Toast.LENGTH_LONG).show();
        }
    }

    private void toggleConnection() {
        if (connected) {
            runVpn(Tunnel.State.DOWN);
            return;
        }
        if (config == null) {
            Toast.makeText(this, "Import a WireGuard configuration first", Toast.LENGTH_LONG).show();
            return;
        }
        Intent intent = GoBackend.VpnService.prepare(this);
        if (intent != null) {
            permissionPending = true;
            startActivityForResult(intent, REQUEST_VPN_PERMISSION);
        } else runVpn(Tunnel.State.UP);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_VPN_PERMISSION && permissionPending) {
            permissionPending = false;
            if (resultCode == Activity.RESULT_OK) runVpn(Tunnel.State.UP);
        }
    }

    private void runVpn(Tunnel.State state) {
        connectButton.setEnabled(false);
        executor.execute(() -> {
            try {
                backend.setState(tunnel, state, state == Tunnel.State.UP ? config : null);
                runOnUiThread(() -> {
                    connected = state == Tunnel.State.UP;
                    connectButton.setEnabled(true);
                    renderStatus(connected ? "Connected" : "Not connected");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    connectButton.setEnabled(true);
                    Toast.makeText(this, "VPN error: " + message(e), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private String message(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    @Override protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
