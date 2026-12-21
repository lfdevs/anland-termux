package com.anland.termux;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

import java.util.LinkedHashSet;

public class KeyInterceptor extends AccessibilityService {
    private static final String PREFS_NAME = "anland_settings";
    private static final String KEY_ACCESSIBILITY_AUTO = "accessibility_key_intercept_automatically";

    LinkedHashSet<Integer> pressedKeys = new LinkedHashSet<>();

    private static final Handler handler = new Handler(Looper.getMainLooper());
    private static KeyInterceptor self;
    private static boolean launchedAutomatically = false;
    private boolean enabled = false;

    public KeyInterceptor() {
        self = this;
    }

    public static boolean launch(Context ctx) {
        try {
            if (ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS)
                    != PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("WRITE_SECURE_SETTINGS is not granted");

            ComponentName component = new ComponentName(ctx, KeyInterceptor.class);
            String service = component.flattenToShortString();
            String enabled = Settings.Secure.getString(ctx.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);

            boolean listed = false;
            if (enabled != null) {
                for (String entry : enabled.split(":")) {
                    if (component.equals(ComponentName.unflattenFromString(entry))) {
                        listed = true;
                        break;
                    }
                }
            }
            if (!listed)
                enabled = enabled == null || enabled.isEmpty() ? service : enabled + ":" + service;

            if (!Settings.Secure.putString(ctx.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, enabled)
                    || !Settings.Secure.putInt(ctx.getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED, 1))
                throw new IllegalStateException("Could not enable accessibility service");
            launchedAutomatically = true;
            return true;
        } catch (SecurityException | IllegalStateException e) {
            android.util.Log.w("KeyInterceptor", "Could not enable accessibility service", e);
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                    .putBoolean(KEY_ACCESSIBILITY_AUTO, false).apply();
            Toast.makeText(ctx, R.string.accessibility_auto_failed, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    public static void shutdown(boolean onlyIfEnabledAutomatically) {
        if (onlyIfEnabledAutomatically && !launchedAutomatically)
            return;

        if (self != null) {
            self.disableSelf();
            self.pressedKeys.clear();
            self = null;
            launchedAutomatically = false;
        }
    }

    public static boolean isLaunched() {
        AccessibilityServiceInfo info = self == null ? null : self.getServiceInfo();
        return info != null && info.getId() != null;
    }

    private static final Runnable disableImmediatelyCallback = KeyInterceptor::disableImmediately;
    private static void disableImmediately() {
        if (self == null) return;
        android.util.Log.d("KeyInterceptor", "disabling interception service");
        AccessibilityServiceInfo info = self.getServiceInfo();
        info.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
        self.setServiceInfo(info);
        self.enabled = false;
    }

    public static void releaseCapture() {
        handler.removeCallbacks(disableImmediatelyCallback);
        disableImmediately();
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        self = this;
        if (launchedAutomatically && !getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getBoolean(KEY_ACCESSIBILITY_AUTO, false)) {
            shutdown(false);
            return;
        }
        recheck();
    }

    @Override
    public void onDestroy() {
        if (self == this) {
            handler.removeCallbacks(disableImmediatelyCallback);
            self = null;
        }
        pressedKeys.clear();
        super.onDestroy();
    }

    public static void recheck() {
        MainActivity a = getMainActivity();
        boolean shouldBeEnabled = (a != null && self != null) && a.isAccessibilityInterceptEnabled();
        if (self == null)
            return;
        handler.removeCallbacks(disableImmediatelyCallback);
        if (shouldBeEnabled != self.enabled) {
            if (shouldBeEnabled) {
                android.util.Log.d("KeyInterceptor", "enabling interception service");
                AccessibilityServiceInfo info = self.getServiceInfo();
                info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
                self.setServiceInfo(info);
                self.enabled = true;
            } else {
                handler.postDelayed(disableImmediatelyCallback, 120000);
            }
        }
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        MainActivity instance = getMainActivity();

        if (instance == null)
            return false;

        // Only intercept keys when the activity is in foreground and has focus
        if (!instance.hasWindowFocus())
            return false;

        int keyCode = event.getKeyCode();
        boolean releaseTrackedKey = event.getAction() == KeyEvent.ACTION_UP
                && pressedKeys.contains(keyCode);
        boolean intercept = instance.isAccessibilityInterceptEnabled();

        boolean ret = false;
        if (intercept || releaseTrackedKey)
            ret = instance.handleAccessibilityKey(event);

        if (intercept && ret && event.getAction() == KeyEvent.ACTION_DOWN)
            pressedKeys.add(keyCode);
        else if (event.getAction() == KeyEvent.ACTION_UP)
            pressedKeys.remove(keyCode);

        recheck();

        return ret;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {}

    @Override
    public void onInterrupt() {}

    private static MainActivity getMainActivity() {
        // MainActivity is the only activity; we can locate it via the global
        // reference set in onCreate. Since we don't have a static getInstance()
        // on MainActivity, we use the singleton from the launcher's assumption.
        return MainActivity.sInstance;
    }
}
