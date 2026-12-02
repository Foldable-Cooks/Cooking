package com.example.cookinggame;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import androidx.annotation.ColorInt;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * What's in the cup: how full it is, and the mix-ins (ice, lemon slice...) floating in it.
 *
 * This lives in Gameplay, not in a CupView, so the cup on the kitchen table and the
 * cup on the results page are the same cup: anything still filling or bobbing when the
 * recipe ends carries on moving on the results page.
 *
 * Everything is timed by the clock, so it doesn't matter which view is drawing it.
 * Coordinates are in pixels of the cup art (52 x 58).
 */
public class CupContents {

    /** Liquid pictures from a little to full. Level 0 is an empty cup. */
    static final int[] LIQUID_LEVELS = {
            R.drawable.cup_liquid_1, R.drawable.cup_liquid_2, R.drawable.cup_liquid_3,
            R.drawable.cup_liquid_4, R.drawable.cup_liquid_5,
    };
    public static final int FILL_STEP_MS = 260;

    /** Inside of the cup, in cup-art pixels: where mix-ins can rest. */
    private static final float INSIDE_LEFT = 9f, INSIDE_RIGHT = 43f, INSIDE_BOTTOM = 51f;
    /** How big a mix-in is, in cup-art pixels (about a 3 cm piece in a 14 cm cup). */
    static final float MIXIN_SIZE = 13f;

    static class Mixin {
        final Drawable art;
        float x, y, vx, vy, angle, spin;
        float restX;
        /** A little deeper and tilted differently from the others, so a few look jumbled. */
        float restDepth, restAngle;

        Mixin(Drawable art) {
            this.art = art;
        }
    }

    final List<Mixin> mixins = new ArrayList<>();
    private final Random random = new Random();

    @ColorInt private int color;
    /** When pouring started (uptime ms), or -1 if nothing has been poured. */
    private long fillStartMs = -1;
    /** The drink tinted to this recipe's color, one picture per level (made when first needed). */
    private final Bitmap[] tinted = new Bitmap[LIQUID_LEVELS.length];
    /** Top row of each liquid level's picture: where the drink's surface is. */
    private float[] surfaceY;
    private long lastStepMs = 0;

    /** Empties the cup and takes out all mix-ins. */
    public void reset() {
        fillStartMs = -1;
        mixins.clear();
        for (int i = 0; i < tinted.length; i++) tinted[i] = null;
    }

    /** Starts pouring a drink of this color. Returns how long filling takes in ms. */
    public int fill(@ColorInt int color) {
        this.color = color;
        for (int i = 0; i < tinted.length; i++) tinted[i] = null;
        fillStartMs = SystemClock.uptimeMillis();
        return FILL_STEP_MS * LIQUID_LEVELS.length;
    }

    /** Drops an item (e.g. "Ice") straight down into the cup from just above it. */
    public void addMixin(Context context, String item) {
        Mixin m = new Mixin(mixinArt(context, item));
        m.restX = freeSpot();
        m.restDepth = random.nextFloat() * 6f;
        m.restAngle = (random.nextFloat() - 0.5f) * 30f;
        m.x = m.restX;
        m.y = -MIXIN_SIZE;
        m.angle = m.restAngle;
        mixins.add(m);
        lastStepMs = SystemClock.uptimeMillis();
    }

    /** How full the cup is right now: 0 (empty) to LIQUID_LEVELS.length (full). */
    public int level() {
        if (fillStartMs < 0) return 0;
        long poured = SystemClock.uptimeMillis() - fillStartMs;
        return (int) Math.min(LIQUID_LEVELS.length, poured / FILL_STEP_MS + 1);
    }

    public boolean isFilling() {
        return fillStartMs >= 0 && level() < LIQUID_LEVELS.length;
    }

    /** The drink picture for the current level, or null if the cup is empty. */
    Bitmap liquid(Resources res) {
        int level = level();
        if (level == 0) return null;
        if (tinted[level - 1] == null) {
            tinted[level - 1] = DrinkArt.tint(res, LIQUID_LEVELS[level - 1], color);
        }
        return tinted[level - 1];
    }

    // ---- Floating ----

    /**
     * A spot across the cup away from what's already in it (the ones already there
     * stay put). Tries a few random spots and keeps the one with the most room.
     */
    private float freeSpot() {
        float best = (INSIDE_LEFT + INSIDE_RIGHT) / 2f;
        float bestGap = -1f;
        for (int tries = 0; tries < 12; tries++) {
            float x = INSIDE_LEFT + random.nextFloat() * (INSIDE_RIGHT - INSIDE_LEFT);
            float gap = Float.MAX_VALUE;
            for (Mixin other : mixins) gap = Math.min(gap, Math.abs(other.restX - x));
            if (gap > bestGap) {
                bestGap = gap;
                best = x;
            }
        }
        return best;
    }

    /** Where a mix-in comes to rest up and down: in the drink near the top, or on the bottom. */
    private float restY(Resources res) {
        int level = level();
        float bottom = INSIDE_BOTTOM - MIXIN_SIZE / 2f;
        if (level == 0) return bottom;
        if (surfaceY == null) {
            surfaceY = new float[LIQUID_LEVELS.length];
            for (int i = 0; i < surfaceY.length; i++) {
                surfaceY[i] = topRow(DrinkArt.decode(res, LIQUID_LEVELS[i]));
            }
        }
        return Math.min(surfaceY[level - 1] + MIXIN_SIZE * 0.9f, bottom);
    }

    /** How fast things fall, in cup-art pixels per second per second. */
    private static final float GRAVITY = 400f;

    /**
     * Moves every mix-in along to now. Each one falls straight down (speeding up) and
     * stops dead at its resting spot: no bouncing. If the drink rises above it later,
     * it glides up to the new surface.
     * Returns true while anything (mix-ins or the pour) is still moving.
     */
    boolean step(Resources res) {
        long now = SystemClock.uptimeMillis();
        // After a pause (e.g. switching pages) carry on smoothly instead of jumping.
        float dt = Math.min((now - lastStepMs) / 1000f, 0.05f);
        lastStepMs = now;

        float surfaceRestY = restY(res);
        boolean moving = isFilling();
        for (Mixin m : mixins) {
            float targetY = Math.min(surfaceRestY + m.restDepth, INSIDE_BOTTOM - MIXIN_SIZE / 2f);
            if (m.y < targetY) {
                // Falling.
                m.vy += GRAVITY * dt;
                m.y = Math.min(targetY, m.y + m.vy * dt);
                if (m.y >= targetY) m.vy = 0f;
            } else if (m.y > targetY) {
                // The drink rose above it: float up smoothly, no overshoot.
                m.vy = 0f;
                m.y += (targetY - m.y) * Math.min(1f, 6f * dt);
                if (m.y - targetY < 0.1f) m.y = targetY;
            }
            if (m.y != targetY) moving = true;
        }
        return moving;
    }

    /** Call when a view starts drawing this cup, so the first frame doesn't jump. */
    void wake() {
        lastStepMs = SystemClock.uptimeMillis();
    }

    // ---- Picture helpers ----

    /** The item's picture with empty borders trimmed, so e.g. a thin lemon slice isn't tiny. */
    private static Drawable mixinArt(Context context, String item) {
        int res = FoodArt.drawableFor(context, item);
        if (res != 0) {
            Bitmap bitmap = DrinkArt.decode(context.getResources(), res);
            if (bitmap != null) return PixelArt.crisp(DrinkArt.trim(bitmap));
        }
        return FoodArt.ingredient(context, item).mutate(); // colored placeholder
    }

    /** The first row with anything visible in it. */
    private static float topRow(Bitmap bitmap) {
        for (int y = 0; y < bitmap.getHeight(); y++) {
            for (int x = 0; x < bitmap.getWidth(); x++) {
                if (Color.alpha(bitmap.getPixel(x, y)) > 20) return y;
            }
        }
        return bitmap.getHeight();
    }
}
