package io.github.nanguage.audiocaptureunlock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.util.Properties;
import de.robv.android.xposed.XSharedPreferences;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "screen_recorder_enhancer";
    private static final String PREF_BITRATE_INDEX = "bitrate_index";
    private static final String PREF_BITRATE_MODE = "bitrate_mode";
    private static final String EXTERNAL_CONFIG_FILE = "screen_recorder_enhancer.properties";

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
    private TextView storageText;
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
        makePreferencesReadable();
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
        intro.setText("v2.0.13 LSPosed config. Supports Oplus Screen Recorder 16.5.12 hook points, with local prefs, Android/media markers, provider config, and recorder diagnostics.");
        intro.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        root.addView(intro);

        storageText = new TextView(this);
        storageText.setText("Storage: module preferences + Android/media markers + provider");
        root.addView(storageText);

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
        SharedPreferences prefs = getPrefs();
        int bitrateIndex = clamp(prefs.getInt(PREF_BITRATE_INDEX, DEFAULT_BITRATE_INDEX), 0, BITRATE_LABELS.length - 1);
        int modeIndex = clamp(prefs.getInt(PREF_BITRATE_MODE, DEFAULT_BITRATE_MODE), 0, MODE_LABELS.length - 1);
        bitrateSpinner.setSelection(bitrateIndex, false);
        modeSpinner.setSelection(modeIndex, false);

        statusText.setText("Saved: " + BITRATE_LABELS[bitrateIndex] + " | " + MODE_LABELS[modeIndex]);
    }

    private void saveSettings() {
        int bitrateIndex = clamp(bitrateSpinner.getSelectedItemPosition(), 0, BITRATE_LABELS.length - 1);
        int modeIndex = clamp(modeSpinner.getSelectedItemPosition(), 0, MODE_LABELS.length - 1);

        boolean saved = getPrefs()
                .edit()
                .putInt(PREF_BITRATE_INDEX, bitrateIndex)
                .putInt(PREF_BITRATE_MODE, modeIndex)
                .commit();

        makePreferencesReadable();
        boolean externalSaved = writeExternalConfig(bitrateIndex, modeIndex);

        refreshUi();
        toast((saved && externalSaved) ? "Saved. Stop and reopen the recorder panel before testing." : "Saved locally; external config failed");
    }

    private SharedPreferences getPrefs() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
    }

    private void makePreferencesReadable() {
        try {
            new XSharedPreferences(getPackageName(), PREFS_NAME).makeWorldReadable();
        } catch (Throwable ignored) {
        }
        try {
            File dataDir = new File(getApplicationInfo().dataDir);
            File prefsDir = new File(dataDir, "shared_prefs");
            File prefsFile = new File(prefsDir, PREFS_NAME + ".xml");
            dataDir.setExecutable(true, false);
            dataDir.setReadable(true, false);
            prefsDir.setExecutable(true, false);
            prefsDir.setReadable(true, false);
            prefsFile.setReadable(true, false);
        } catch (Throwable ignored) {
        }
    }

    private boolean writeExternalConfig(int bitrateIndex, int modeIndex) {
        try {
            File dir = null;
            File[] mediaDirs = getExternalMediaDirs();
            if (mediaDirs != null && mediaDirs.length > 0) {
                dir = mediaDirs[0];
            }
            if (dir == null) {
                dir = getExternalFilesDir(null);
            }
            if (dir == null) {
                return false;
            }
            if (!dir.exists() && !dir.mkdirs()) {
                return false;
            }

            Properties properties = new Properties();
            properties.setProperty(PREF_BITRATE_INDEX, String.valueOf(bitrateIndex));
            properties.setProperty(PREF_BITRATE_MODE, String.valueOf(modeIndex));
            File config = new File(dir, EXTERNAL_CONFIG_FILE);
            try (FileOutputStream output = new FileOutputStream(config, false)) {
                properties.store(output, "OnePlus Ace 3 Pro Screen Recorder Enhancer");
            }
            config.setReadable(true, false);
            writeMarkerFile(dir, bitrateIndex, modeIndex);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void writeMarkerFile(File dir, int bitrateIndex, int modeIndex) {
        for (int bitrate = 0; bitrate < BITRATE_LABELS.length; bitrate++) {
            for (int mode = 0; mode < MODE_LABELS.length; mode++) {
                File marker = new File(dir, markerName(bitrate, mode));
                if (marker.exists()) {
                    marker.delete();
                }
            }
        }
        try {
            File marker = new File(dir, markerName(bitrateIndex, modeIndex));
            if (!marker.exists()) {
                try (FileOutputStream output = new FileOutputStream(marker, false)) {
                    output.write(0);
                }
            }
            marker.setReadable(true, false);
        } catch (Throwable ignored) {
        }
    }

    private String markerName(int bitrateIndex, int modeIndex) {
        return "config_b" + bitrateIndex + "_m" + modeIndex + ".marker";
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
