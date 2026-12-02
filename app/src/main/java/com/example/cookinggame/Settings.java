package com.example.cookinggame;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;

/**
 * Hidden settings, opened from the little gear in the top left of the recipe list.
 *
 * Test controls: shows a button at the bottom right of the cooking station that does a
 * cut (the fold-and-reopen) or a shake for you, for testing without folding or shaking
 * the phone.
 */
public final class Settings {

    private Settings() {}

    private static final String PREFS = "settings";
    private static final String TEST_CONTROLS = "test_controls";

    public static boolean testControls(Context context) {
        return prefs(context).getBoolean(TEST_CONTROLS, false);
    }

    private static void setTestControls(Context context, boolean on) {
        prefs(context).edit().putBoolean(TEST_CONTROLS, on).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Opens the settings box. */
    public static void show(Activity activity) {
        float density = activity.getResources().getDisplayMetrics().density;
        int pad = Math.round(20 * density);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, 0);

        SwitchCompat toggle = new SwitchCompat(activity);
        toggle.setText(R.string.settings_test_controls);
        toggle.setTextAppearance(R.style.PixelText);
        toggle.setChecked(testControls(activity));
        toggle.setOnCheckedChangeListener((button, on) -> setTestControls(activity, on));
        box.addView(toggle);

        TextView about = new TextView(activity);
        about.setTextAppearance(R.style.PixelText_Small);
        about.setText(R.string.settings_test_controls_about);
        about.setGravity(Gravity.START);
        about.setPadding(0, pad / 3, 0, 0);
        box.addView(about);

        // Book colors (cream page, dark ink) so it reads clearly in light or dark mode.
        int ink = androidx.core.content.ContextCompat.getColor(activity, R.color.book_ink);
        int paper = androidx.core.content.ContextCompat.getColor(activity, R.color.book_paper);
        toggle.setTextColor(ink);
        about.setTextColor(ink);

        TextView title = new TextView(activity);
        title.setTextAppearance(R.style.PixelText_Title);
        title.setTextColor(ink);
        title.setText(R.string.settings_title);
        title.setPadding(pad, pad, pad, 0);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setCustomTitle(title)
                .setView(box)
                .setPositiveButton(R.string.settings_done, null)
                .show();
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(paper);
        background.setCornerRadius(12 * density);
        if (dialog.getWindow() != null) dialog.getWindow().setBackgroundDrawable(background);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(ink);
    }

    /** The little pixel-art gear for the secret settings button. */
    public static Bitmap gearIcon() {
        String[] rows = {
                "....##....",
                ".#.####.#.",
                "..######..",
                ".###..###.",
                "###....###",
                "###....###",
                ".###..###.",
                "..######..",
                ".#.####.#.",
                "....##....",
        };
        int w = rows[0].length(), h = rows.length;
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (rows[y].charAt(x) == '#') pixels[y * w + x] = 0xFF354B38; // book ink
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
    }
}
