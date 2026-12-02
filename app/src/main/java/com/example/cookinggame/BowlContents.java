package com.example.cookinggame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

import androidx.annotation.ColorInt;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * A bowl seen from above and what's in it:
 *   pools: liquids and powders that spread out from where they're poured (milk, flour,
 *          a smoothie),
 *   toppings: things that sit in the bowl (an egg yolk, orange halves, kiwi, granola),
 *   a mix: once whisked, everything turns into one mix (whisked eggs, batter, juice).
 *
 * While whisking, everything swirls around the middle and sloshes with the phone.
 * Lives in Gameplay so the results page can show the same bowl.
 *
 * Coordinates are in pixels of the top-view bowl (SIZE x SIZE, center in the middle).
 */
public class BowlContents {

    /** The bowl picture is drawn this many pixels across (about 16 cm, so 4 px per cm). */
    static final int SIZE = 64;
    static final float CENTER = SIZE / 2f;
    /** Inside of the bowl: how far anything can spread from the middle. */
    static final float INSIDE_RADIUS = 24f;
    /** How long a pour takes to spread out. */
    public static final int FILL_MS = 1400;
    /** How long a topping takes to drop into place. */
    static final int DROP_MS = 220;
    /** How far things slosh with the phone, in bowl pixels. */
    private static final float MAX_SLOSH = 4f;

    static class Pool {
        @ColorInt final int color;
        final float x, y, radius;
        final long startMs;

        Pool(int color, float x, float y, float radius, long startMs) {
            this.color = color;
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.startMs = startMs;
        }
    }

    static class Topping {
        final Drawable art;
        final float x, y, w, h;
        final long dropStartMs;

        Topping(Drawable art, float x, float y, float w, float h, long dropStartMs) {
            this.art = art;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.dropStartMs = dropStartMs;
        }
    }

    final List<Pool> pools = new ArrayList<>();
    final List<Topping> toppings = new ArrayList<>();
    /** Once whisked: the mix's picture, and when it appeared. Null before. */
    Bitmap mix;
    long mixStartMs;

    /** Swirl from whisking (degrees around the middle): where it is and where it's heading. */
    float swirl = 0f;
    private float swirlTarget = 0f;
    /** Slosh from the phone moving: offset and speed, in bowl pixels. */
    float sloshX, sloshY;
    private float sloshVX, sloshVY;
    private long lastStepMs;

    /** For pictures that should look finished right away (the recipe cover, tray tiles). */
    private boolean instant = false;
    private final Random random = new Random();

    public void reset() {
        pools.clear();
        toppings.clear();
        mix = null;
        swirl = swirlTarget = 0f;
        sloshX = sloshY = sloshVX = sloshVY = 0f;
        instant = false;
    }

    // ---- Putting things in ----

    /** Pours a smoothie into the middle; it spreads to the sides. Returns how long that takes. */
    public int fill(@ColorInt int color) {
        pools.add(new Pool(color, CENTER, CENTER, INSIDE_RADIUS, now()));
        return FILL_MS;
    }

    /** True for things that are poured or tipped in and spread out, rather than sitting in the bowl. */
    static boolean isPoured(String item) {
        String name = item.toLowerCase(Locale.US);
        return name.equals("milk") || name.equals("flour") || name.equals("yogurt") || name.equals("water")
                || name.equals("consomme");
    }

    /** Pours milk/flour/yogurt in: milk covers the bottom, flour makes a little mound. */
    public void pour(String item) {
        String name = item.toLowerCase(Locale.US);
        switch (name) {
            case "milk":
                pools.add(new Pool(0xFFF8F5EE, CENTER, CENTER, INSIDE_RADIUS, now()));
                break;
            case "consomme":
                // The birria broth, for dipping.
                pools.add(new Pool(0xFFC9611F, CENTER, CENTER, INSIDE_RADIUS, now()));
                break;
            case "water":
                // Fills the bowl for washing things in (e.g. lettuce).
                pools.add(new Pool(0xFF9FD3EC, CENTER, CENTER, INSIDE_RADIUS, now()));
                break;
            case "flour": {
                float a = random.nextFloat() * 6.28f;
                pools.add(new Pool(0xFFFBF7EC, CENTER + 6f * (float) Math.cos(a),
                        CENTER + 6f * (float) Math.sin(a), 11f, now()));
                break;
            }
            default: // yogurt
                pools.add(new Pool(0xFFF6EDEF, CENTER, CENTER, 15f, now()));
                break;
        }
    }

    /** Puts a topping where it was dropped (kept inside the bowl), dropping into place. */
    public void addTopping(Context context, String item, float x, float y) {
        Bitmap bitmap = DrinkArt.fruitPicture(context.getResources(), DrinkArt.artFor(context, item));
        Drawable art = bitmap != null ? PixelArt.crisp(bitmap) : FoodArt.ingredient(context, item).mutate();
        float w = sizeOf(item);
        float h = w;
        if (art.getIntrinsicWidth() > 0 && art.getIntrinsicHeight() > 0) {
            h = w * art.getIntrinsicHeight() / art.getIntrinsicWidth();
        }
        // Keep the whole topping inside the bowl.
        float dx = x - CENTER, dy = y - CENTER;
        float distance = (float) Math.hypot(dx, dy);
        float limit = INSIDE_RADIUS - Math.max(w, h) / 2f;
        if (distance > limit && distance > 0) {
            x = CENTER + dx / distance * Math.max(0f, limit);
            y = CENTER + dy / distance * Math.max(0f, limit);
        }
        toppings.add(new Topping(art, x, y, w, h, now()));
    }

    /** A spot in the bowl, a little off the middle, for the next thing tipped in (e.g. a yolk). */
    float[] landingSpot() {
        float a = random.nextFloat() * 6.28f;
        float d = random.nextFloat() * 6f;
        return new float[]{CENTER + d * (float) Math.cos(a), CENTER + d * (float) Math.sin(a)};
    }

    // ---- Whisking ----

    /** One whisk: everything swirls a bit further around the middle. */
    public void whisk() {
        swirlTarget += 55f;
        lastStepMs = SystemClock.uptimeMillis();
    }

    /** The phone moved (screen directions): the contents slosh the other way, then settle. */
    public void slosh(float x, float y) {
        if (Math.abs(x) < 0.6f && Math.abs(y) < 0.6f) return;
        sloshVX -= x * 2f;
        sloshVY -= y * 2f;
        lastStepMs = SystemClock.uptimeMillis();
    }

    /** Whisking is done: everything becomes one smooth mix. */
    public void finishMix(Context context, String mixName) {
        pools.clear();
        toppings.clear();
        mix = MixArt.disc(context, mixName);
        mixStartMs = now();
    }

    // ---- Moving ----

    /** How far a pool has spread right now. */
    float poolRadius(Pool pool) {
        if (instant) return pool.radius;
        float t = Math.min(1f, (SystemClock.uptimeMillis() - pool.startMs) / (float) FILL_MS);
        // Fast at first, slowing as it reaches the sides, like something thick.
        return pool.radius * (1f - (1f - t) * (1f - t));
    }

    /** Moves the swirl and slosh along to now. Returns true while anything is moving. */
    boolean step() {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min((now - lastStepMs) / 1000f, 0.05f);
        lastStepMs = now;
        boolean moving = false;

        if (swirl != swirlTarget) {
            swirl += (swirlTarget - swirl) * Math.min(1f, 6f * dt);
            if (Math.abs(swirlTarget - swirl) < 0.3f) swirl = swirlTarget;
            else moving = true;
        }

        sloshVX += (-80f * sloshX - 9f * sloshVX) * dt;
        sloshVY += (-80f * sloshY - 9f * sloshVY) * dt;
        sloshX = Math.max(-MAX_SLOSH, Math.min(MAX_SLOSH, sloshX + sloshVX * dt));
        sloshY = Math.max(-MAX_SLOSH, Math.min(MAX_SLOSH, sloshY + sloshVY * dt));
        if (Math.abs(sloshX) > 0.03f || Math.abs(sloshY) > 0.03f
                || Math.abs(sloshVX) > 0.3f || Math.abs(sloshVY) > 0.3f) {
            moving = true;
        } else {
            sloshX = sloshY = sloshVX = sloshVY = 0f;
        }

        if (instant) return moving;
        for (Pool p : pools) if (now - p.startMs < FILL_MS) moving = true;
        for (Topping t : toppings) if (now - t.dropStartMs < DROP_MS) moving = true;
        if (mix != null && now - mixStartMs < FILL_MS) moving = true;
        return moving;
    }

    /** How far the mix has spread (it fades in from the middle when whisking finishes). */
    float mixRadius() {
        if (instant) return INSIDE_RADIUS;
        float t = Math.min(1f, (SystemClock.uptimeMillis() - mixStartMs) / 500f);
        return INSIDE_RADIUS * (0.7f + 0.3f * t);
    }

    private long now() {
        return instant ? 0 : SystemClock.uptimeMillis();
    }

    /** Real-life sizes of things in the bowl, in bowl pixels (4 px per cm). */
    private static float sizeOf(String item) {
        String name = item.toLowerCase(Locale.US);
        if (name.contains("yolk")) return 30f;      // a cracked egg spreads ~7.5 cm
        if (name.contains("kiwi")) return 18f;      // half a kiwi, ~4.5 cm
        if (name.contains("blueberr")) return 12f;  // a few blueberries, ~3 cm
        if (name.contains("granola")) return 18f;   // a sprinkle of granola, ~4.5 cm
        if (name.contains("orange") || name.contains("grapefruit")) return 22f; // a half, ~5.5 cm
        return 14f;
    }

    // ---- Ready-made bowls for pictures ----

    /** A finished-looking smoothie bowl with toppings laid out nicely, for the recipe cover. */
    static BowlContents finishedExample(Context context, Recipe recipe) {
        BowlContents bowl = new BowlContents();
        bowl.instant = true;
        bowl.fill(recipe.bowlColor);
        String[] items = recipe.bowlToppings;
        float[][] spots = {{24f, 26f}, {41f, 27f}, {32f, 41f}, {22f, 40f}, {43f, 40f}};
        for (int i = 0; i < items.length && i < spots.length; i++) {
            bowl.addTopping(context, items[i], spots[i][0], spots[i][1]);
        }
        return bowl;
    }

    /** A bowl of a finished mix (e.g. whisked eggs), for its ingredient tile. */
    static BowlContents mixExample(Context context, String mixName) {
        BowlContents bowl = new BowlContents();
        bowl.instant = true;
        bowl.finishMix(context, mixName);
        return bowl;
    }
}
