package com.anland.termux;

import android.content.SharedPreferences;

enum TouchpadMode {
    ABSOLUTE("absolute", R.string.touchpad_mode_absolute),
    RELATIVE("relative", R.string.touchpad_mode_relative),
    DISABLED("disabled", R.string.touchpad_mode_disabled);

    static final String KEY = "touchpad_mode";

    private final String value;
    final int label;

    TouchpadMode(String value, int label) {
        this.value = value;
        this.label = label;
    }

    static TouchpadMode get(SharedPreferences prefs) {
        Object stored = prefs.getAll().get(KEY);
        for (TouchpadMode mode : values()) {
            if (mode.value.equals(stored)) return mode;
        }
        // Older versions stored whether relative mode was enabled.
        return Boolean.TRUE.equals(stored) ? RELATIVE : ABSOLUTE;
    }

    void save(SharedPreferences prefs) {
        prefs.edit().putString(KEY, value).apply();
    }

    TouchpadMode next() {
        TouchpadMode[] modes = values();
        return modes[(ordinal() + 1) % modes.length];
    }
}
