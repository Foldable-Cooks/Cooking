package com.example.cookinggame;

import android.app.Activity;
import android.view.Window;

import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

/**
 * Makes a screen full screen: hides the status bar (clock, battery) at the top and the
 * navigation bar at the bottom. Swiping in from an edge shows them for a moment; they
 * hide again by themselves.
 *
 * Call from onCreate (after setContentView) and from onWindowFocusChanged, so they hide
 * again after a pop-up (like the settings box) or coming back to the app.
 */
public final class FullScreen {

    private FullScreen() {}

    public static void apply(Activity activity) {
        Window window = activity.getWindow();
        WindowCompat.setDecorFitsSystemWindows(window, false);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(window, window.getDecorView());
        bars.hide(WindowInsetsCompat.Type.systemBars());
        bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }
}
