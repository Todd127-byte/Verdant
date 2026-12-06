package com.verdant.app.database;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.Gson;
import com.verdant.app.models.AppSettings;

/**
 * SharedPreferences-backed persistence for monitoring thresholds, notification preferences,
 * simulator timing, and data source selection.
 */
public class SettingsStore {
    private static final String PREF_NAME = "verdant_settings_prefs";
    private static final String KEY_SETTINGS_JSON = "app_settings_json";

    private final SharedPreferences prefs;
    private final Gson gson;

    public SettingsStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.gson = new Gson();
    }

    public synchronized AppSettings load() {
        String json = prefs.getString(KEY_SETTINGS_JSON, null);
        if (json == null || json.trim().isEmpty()) {
            AppSettings defaults = AppSettings.createDefaults();
            save(defaults);
            return defaults;
        }
        try {
            AppSettings loaded = gson.fromJson(json, AppSettings.class);
            if (loaded == null) {
                return AppSettings.createDefaults();
            }
            // Ensure newly added threshold keys exist if loaded from an older schema.
            loaded.getThresholds();
            return loaded;
        } catch (Exception e) {
            return AppSettings.createDefaults();
        }
    }

    public synchronized void save(AppSettings settings) {
        if (settings == null) {
            return;
        }
        String json = gson.toJson(settings);
        prefs.edit().putString(KEY_SETTINGS_JSON, json).apply();
    }
}
