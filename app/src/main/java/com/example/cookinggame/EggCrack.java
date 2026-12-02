package com.example.cookinggame;

import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.core.content.ContextCompat;

/**
 * An egg cracking into a bowl seen from above:
 *   the whole egg appears over the bowl and gives three taps,
 *   it splits into its top and bottom shell, which pull apart and tip outward,
 *   the yolk drops out of the gap into the bowl, shrinking as it falls away from us,
 *   the shells fade away.
 *
 * Plays in an overlay layer on top of the bowl. When the yolk lands, `onLanded` is
 * called so the bowl can keep it (and whisk it around later).
 */
public final class EggCrack {

    private EggCrack() {}

    /** How wide the egg is on screen, in dp. */
    private static final int EGG_DP = 110;

    private static final long APPEAR_MS = 150;
    private static final long TAP_MS = 110;   // each of the three taps
    private static final long SPLIT_MS = 450;
    private static final long FALL_MS = 420;
    private static final long FADE_MS = 300;

    /**
     * Plays the egg cracking. The egg appears centered on (eggX, eggY); the yolk lands
     * centered on (landX, landY) at size yolkW x yolkH. All in `layer` coordinates.
     * Returns how long it lasts in ms.
     */
    public static long play(FrameLayout layer, float eggX, float eggY,
                            float landX, float landY, int yolkW, int yolkH, Runnable onLanded) {
        float density = layer.getResources().getDisplayMetrics().density;
        Drawable eggArt = ContextCompat.getDrawable(layer.getContext(), R.drawable.egg_whole);
        int eggW = Math.round(EGG_DP * density);
        int eggH = eggW * eggArt.getIntrinsicHeight() / eggArt.getIntrinsicWidth();
        float eggLeft = eggX - eggW / 2f;
        float eggTop = eggY - eggH / 2f;
        // Where the egg breaks: a little over halfway down.
        float crackY = eggTop + eggH * 0.55f;

        ImageView whole = add(layer, R.drawable.egg_whole, eggW, eggH, eggLeft, eggTop);
        ImageView top = add(layer, R.drawable.egg_shell_top, eggW, eggH, eggLeft, eggTop);
        ImageView bottom = add(layer, R.drawable.egg_shell_bottom, eggW, eggH, eggLeft, eggTop);
        // The yolk is laid out where it will land, and starts back at the crack, bigger.
        ImageView yolk = add(layer, R.drawable.ingredient_egg_yolk, yolkW, yolkH,
                landX - yolkW / 2f, landY - yolkH / 2f);
        top.setVisibility(View.INVISIBLE);
        bottom.setVisibility(View.INVISIBLE);
        yolk.setVisibility(View.INVISIBLE);

        // 1. Appear.
        whole.setAlpha(0f);
        whole.setScaleX(0.8f);
        whole.setScaleY(0.8f);
        whole.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(APPEAR_MS).start();

        // 2. Three taps: dip and tilt, a little harder each time.
        long t = APPEAR_MS;
        float dip = 6 * density;
        float[] tilts = {-6f, 8f, -10f};
        for (float tilt : tilts) {
            long start = t;
            layer.postDelayed(() -> whole.animate().translationY(dip).rotation(tilt)
                    .setDuration(TAP_MS / 2)
                    .withEndAction(() -> whole.animate().translationY(0f).rotation(0f)
                            .setDuration(TAP_MS / 2).start())
                    .start(), start);
            t += TAP_MS + 40;
        }

        // 3. Crack: swap to the two halves, which pull apart and tip outward.
        long crackAt = t;
        layer.postDelayed(() -> {
            whole.setVisibility(View.GONE);
            top.setVisibility(View.VISIBLE);
            bottom.setVisibility(View.VISIBLE);
            top.setPivotY(eggH * 0.55f);
            bottom.setPivotY(eggH * 0.55f);
            top.animate().translationX(-eggW * 0.45f).translationY(-eggH * 0.2f).rotation(-35f)
                    .setDuration(SPLIT_MS).setInterpolator(new DecelerateInterpolator()).start();
            bottom.animate().translationX(eggW * 0.45f).translationY(eggH * 0.05f).rotation(30f)
                    .setDuration(SPLIT_MS).setInterpolator(new DecelerateInterpolator()).start();

            // 4. The yolk drops from the crack into the bowl: starts there and big
            //    (close to us), shrinks to its size as it falls away onto the bowl.
            yolk.setVisibility(View.VISIBLE);
            yolk.setTranslationX(eggX - landX);
            yolk.setTranslationY(crackY - landY);
            yolk.setScaleX(1.5f);
            yolk.setScaleY(1.5f);
            yolk.animate().translationX(0f).translationY(0f).scaleX(1f).scaleY(1f)
                    .setStartDelay(SPLIT_MS / 3).setDuration(FALL_MS)
                    .setInterpolator(new AccelerateInterpolator())
                    .withEndAction(() -> {
                        // The bowl takes it from here (so whisking can move it).
                        onLanded.run();
                        layer.removeView(yolk);
                    })
                    .start();
        }, crackAt);

        // 5. Shells fade away.
        long fadeAt = crackAt + SPLIT_MS;
        layer.postDelayed(() -> {
            top.animate().alpha(0f).setDuration(FADE_MS).start();
            bottom.animate().alpha(0f).setDuration(FADE_MS).start();
        }, fadeAt);
        long end = Math.max(fadeAt + FADE_MS, crackAt + SPLIT_MS / 3 + FALL_MS);
        layer.postDelayed(() -> {
            layer.removeView(whole);
            layer.removeView(top);
            layer.removeView(bottom);
        }, end + 50);
        return end;
    }

    private static ImageView add(FrameLayout layer, int drawableRes, int w, int h, float left, float top) {
        ImageView view = new ImageView(layer.getContext());
        PixelArt.setImage(view, drawableRes);
        view.setScaleType(ImageView.ScaleType.FIT_XY);
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(w, h);
        params.leftMargin = Math.round(left);
        params.topMargin = Math.round(top);
        layer.addView(view, params);
        return view;
    }
}
