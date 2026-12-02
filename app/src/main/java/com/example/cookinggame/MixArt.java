package com.example.cookinggame;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.annotation.ColorInt;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Pictures of mixed things seen from above, as they look in a bowl or pan:
 * whisked eggs, crepe batter, squeezed juice.
 *
 * If there's a picture named after the mix (e.g. res/drawable-nodpi/whisked_eggs.png)
 * it's used. Until then a speckled pixel-art disc in the mix's color is drawn.
 */
public final class MixArt {

    private MixArt() {}

    private static final Map<String, Integer> COLORS = new HashMap<>();
    static {
        COLORS.put("whisked eggs", 0xFFF6C744);
        COLORS.put("batter", 0xFFF1DCA8);
        COLORS.put("juice", 0xFFFFA22E);
    }

    private static final Map<String, Bitmap> cache = new HashMap<>();

    /** True for things that are made by whisking in a bowl (and poured into a pan or cup). */
    public static boolean isMix(String name) {
        return name != null && COLORS.containsKey(name.toLowerCase(Locale.US));
    }

    @ColorInt
    public static int colorOf(String name) {
        Integer color = COLORS.get(name.toLowerCase(Locale.US));
        return color != null ? color : 0xFFF6C744;
    }

    /** The mix as a round, top-down picture (square bitmap, transparent outside the circle). */
    @SuppressLint("DiscouragedApi")
    public static Bitmap disc(Context context, String name) {
        String key = name.toLowerCase(Locale.US);
        Bitmap cached = cache.get(key);
        if (cached != null) return cached;

        Bitmap bitmap = null;
        int res = context.getResources().getIdentifier(
                key.replaceAll("[^a-z0-9]+", "_"), "drawable", context.getPackageName());
        if (res != 0) bitmap = DrinkArt.decode(context.getResources(), res);
        if (bitmap == null) bitmap = drawDisc(colorOf(name), key.hashCode());
        cache.put(key, bitmap);
        return bitmap;
    }

    /** The omelette once it's folded in the pan. */
    public static final String FOLDED_OMELETTE = "Folded omelette";

    private static Bitmap foldedOmelette;

    /**
     * The whisked eggs folded in half: the bottom half of the round picture (the top half
     * has flipped down over it), with a darker line along the fold. Same size as the disc,
     * so it stays in place in the pan.
     */
    public static Bitmap folded(Context context) {
        if (foldedOmelette != null) return foldedOmelette;
        Bitmap disc = disc(context, "Whisked eggs");
        int w = disc.getWidth(), h = disc.getHeight();
        int[] pixels = new int[w * h];
        disc.getPixels(pixels, 0, w, 0, 0, w, h);
        int fold = h / 2;
        int edge = Math.max(1, h / 32); // fold line thickness
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int i = y * w + x;
                if (y < fold) {
                    pixels[i] = 0;                       // folded away
                } else if (y < fold + edge && Color.alpha(pixels[i]) > 0) {
                    pixels[i] = scale(pixels[i], 0.75f); // the fold
                }
            }
        }
        foldedOmelette = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888);
        return foldedOmelette;
    }

    /**
     * PLACEHOLDER: a 48px disc of the mix's color with lighter and darker speckles and a
     * darker edge, so it reads as something fluffy and mixed rather than flat paint.
     */
    private static Bitmap drawDisc(@ColorInt int color, int seed) {
        int size = 48;
        float c = (size - 1) / 2f, r = size / 2f - 0.5f;
        int[] pixels = new int[size * size];
        Random random = new Random(seed);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float d = (float) Math.hypot(x - c, y - c);
                if (d > r) continue;
                float shade;
                if (d > r - 1.5f) shade = 0.78f;                      // edge
                else {
                    float n = random.nextFloat();
                    shade = n < 0.12f ? 1.12f : n < 0.22f ? 0.9f : 1f; // speckles
                    if (x + y < size * 0.7f) shade += 0.05f;          // light from the top left
                }
                pixels[y * size + x] = scale(color, shade);
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888);
    }

    @ColorInt
    private static int scale(@ColorInt int color, float f) {
        return Color.rgb(Math.min(255, Math.round(Color.red(color) * f)),
                Math.min(255, Math.round(Color.green(color) * f)),
                Math.min(255, Math.round(Color.blue(color) * f)));
    }
}
