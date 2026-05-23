package io.github.nanguage.audiocaptureunlock;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final String BITRATE_MODE_KEY = "hookxitong_record_bitrate_mode";
    private static final String BITRATE_INDEX_KEY = "recording_settings_custom_bit_rate_level";

    private static final int DEFAULT_BITRATE_INDEX = 2;
    private static final int DEFAULT_BITRATE_MODE = 0;

    private static final String[] BITRATE_LABELS = {
        "16 Mbps",
        "20 Mbps",
        "24 Mbps",
        "30 Mbps",
        "50 Mbps"
    };

    private static final String[] MODE_LABELS = {
        "Auto / default",
        "CBR",
        "VBR"
    };

    private Spinner bitrateSpinner;
    private Spinner modeSpinner;
    private TextView permissionText;
    private TextView statusText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.app_name);
        setContentView(buildContent());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    private ScrollView buildContent() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        root.setPadding(pad, pad, pad, pad);
        scrollView.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("OnePlus Ace 3 Pro Screen Recorder Enhancer");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        root.addView(title);

        TextView intro = new TextView(this);
        intro.setText("Default preset: 24 Mbps + Auto. Bitrate is the budget; mode controls how the encoder spends it.");
        intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        root.addView(intro);

        permissionText = new TextView(this);
        root.addView(permissionText);

        Button grantButton = new Button(this);
        grantButton.setText("Grant WRITE_SETTINGS");
        grantButton.setOnClickListener(v -> openWriteSettingsPage());
        root.addView(grantButton);

        TextView bitrateLabel = new TextView(this);
        bitrateLabel.setText("Bitrate");
        root.addView(bitrateLabel);

        bitrateSpinner = createSpinner(BITRATE_LABELS);
        root.addView(bitrateSpinner);

        TextView modeLabel = new TextView(this);
        modeLabel.setText("Mode");
        root.addView(modeLabel);

        modeSpinner = createSpinner(MODE_LABELS);
        root.addView(modeSpinner);

        statusText = new TextView(this);
        root.addView(statusText);

        Button saveButton = new Button(this);
        saveButton.setText("Save");
        saveButton.setOnClickListener(v -> saveSettings());
        root.addView(saveButton);

        Button resetButton = new Button(this);
        resetButton.setText("Reset to defaults");
        resetButton.setOnClickListener(v -> {
            bitrateSpinner.setSelection(DEFAULT_BITRATE_INDEX, false);
            modeSpinner.setSelection(DEFAULT_BITRATE_MODE, false);
            saveSettings();
        });
        root.addView(resetButton);

        return scrollView;
    }

    private Spinner createSpinner(String[] items) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private void refreshUi() {
        int bitrateIndex = clamp(Settings.System.getInt(getContentResolver(), BITRATE_INDEX_KEY, DEFAULT_BITRATE_INDEX), 0, BITRATE_LABELS.length - 1);
        int modeIndex = clamp(Settings.System.getInt(getContentResolver(), BITRATE_MODE_KEY, DEFAULT_BITRATE_MODE), 0, MODE_LABELS.length - 1);
        bitrateSpinner.setSelection(bitrateIndex, false);
        modeSpinner.setSelection(modeIndex, false);

        boolean canWrite = Settings.System.canWrite(this);
        permissionText.setText(canWrite
                ? "WRITE_SETTINGS permission: granted"
                : "WRITE_SETTINGS permission: not granted");
        statusText.setText("Current: " + BITRATE_LABELS[bitrateIndex] + " | " + MODE_LABELS[modeIndex]);
    }

    private void saveSettings() {
        if (!Settings.System.canWrite(this)) {
            toast("Grant WRITE_SETTINGS first.");
            openWriteSettingsPage();
            refreshUi();
            return;
        }

        int bitrateIndex = clamp(bitrateSpinner.getSelectedItemPosition(), 0, BITRATE_LABELS.length - 1);
        int modeIndex = clamp(modeSpinner.getSelectedItemPosition(), 0, MODE_LABELS.length - 1);

        boolean bitrateSaved = Settings.System.putInt(getContentResolver(), BITRATE_INDEX_KEY, bitrateIndex);
        boolean modeSaved = Settings.System.putInt(getContentResolver(), BITRATE_MODE_KEY, modeIndex);

        refreshUi();
        toast((bitrateSaved && modeSaved) ? "Saved" : "Save failed");
    }

    private void openWriteSettingsPage() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable t) {
            toast("Cannot open settings page: " + t.getMessage());
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private int dp(int value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics());
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
