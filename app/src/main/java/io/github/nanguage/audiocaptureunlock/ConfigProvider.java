package io.github.nanguage.audiocaptureunlock;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

public class ConfigProvider extends ContentProvider {

    public static final String AUTHORITY = "io.github.nanguage.audiocaptureunlock.config";
    public static final Uri SETTINGS_URI = Uri.parse("content://" + AUTHORITY + "/settings");

    private static final String PREFS_NAME = "screen_recorder_enhancer";
    private static final String PREF_BITRATE_INDEX = "bitrate_index";
    private static final String PREF_BITRATE_MODE = "bitrate_mode";
    private static final int DEFAULT_BITRATE_INDEX = 2;
    private static final int DEFAULT_BITRATE_MODE = 0;

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String key = resolveKey(uri, selectionArgs);
        if (key == null) {
            return null;
        }

        Integer value = readValue(key);
        if (value == null) {
            return null;
        }

        MatrixCursor cursor = new MatrixCursor(new String[] {"key", "value"});
        cursor.addRow(new Object[] {key, value});
        return cursor;
    }

    private String resolveKey(Uri uri, String[] selectionArgs) {
        if (uri != null && uri.getPathSegments().size() >= 2) {
            return uri.getPathSegments().get(1);
        }
        if (selectionArgs != null && selectionArgs.length > 0) {
            return selectionArgs[0];
        }
        return null;
    }

    private Integer readValue(String key) {
        SharedPreferences prefs = getContext().getSharedPreferences(PREFS_NAME, 0);
        if (PREF_BITRATE_INDEX.equals(key)) {
            return prefs.getInt(PREF_BITRATE_INDEX, DEFAULT_BITRATE_INDEX);
        }
        if (PREF_BITRATE_MODE.equals(key)) {
            return prefs.getInt(PREF_BITRATE_MODE, DEFAULT_BITRATE_MODE);
        }
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
