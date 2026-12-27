package org.ungoogled.chromium.picoxr;

import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.preference.PreferenceManager;

/** Seed Chromium's own preference once, before the first tabbed activity. */
public final class PicoDefaults extends ContentProvider {
    private static final String TABLET = "force_tablet_ui_enabled";
    private static boolean androidXr;

    @Override @SuppressWarnings("deprecation")
    public boolean onCreate() {
        Context context = getContext();
        androidXr = context.getPackageManager().hasSystemFeature("android.software.xr.api.openxr");
        var prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (!prefs.contains(TABLET)) prefs.edit().putBoolean(TABLET, true).apply();
        ShortcutWindow.install((Application) context.getApplicationContext());
        return true;
    }

    public static boolean hasAndroidXr() {
        return androidXr;
    }

    @Override public String getType(Uri uri) { return null; }
    @Override public Cursor query(Uri uri, String[] p, String s, String[] a, String order) {
        throw new UnsupportedOperationException();
    }
    @Override public Uri insert(Uri uri, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) {
        throw new UnsupportedOperationException();
    }
}
