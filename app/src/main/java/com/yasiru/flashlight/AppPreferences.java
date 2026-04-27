package com.yasiru.flashlight;

import android.content.Context;
import android.content.SharedPreferences;

public final class AppPreferences {
    private static final String PREF_NAME = "flashlight_prefs";
    public static final String KEY_AUTO_ON_AT_LAUNCH = "auto_on_at_launch";
    public static final String KEY_SOUND_EFFECTS = "sound_effects";
    public static final String KEY_LOW_BATTERY_AUTO_OFF = "low_battery_auto_off";
    public static final String KEY_KEEP_FLASHLIGHT_ON_LOCK = "keep_flashlight_on_lock";

    private AppPreferences() {
    }

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }
}
