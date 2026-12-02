package com.example.cookinggame;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;

import androidx.core.content.ContextCompat;

import java.util.Locale;

/**
 * Pictures for ingredients (and in-between foods like "Batter").
 *
 * To add real art for an ingredient, put a PNG in res/drawable named
 * "ingredient_" + the name in lower case with spaces/symbols as underscores:
 *   "Chocolate bar"    -> ingredient_chocolate_bar.png
 *   "Onion & cilantro" -> ingredient_onion_cilantro.png
 * No code changes needed. Until then a colored square placeholder is drawn.
 * Pixel art goes in res/drawable-nodpi so Android doesn't blur it by rescaling.
 */
public final class FoodArt {

    private FoodArt() {}

    public static Drawable ingredient(Context context, String name) {
        if (name.equalsIgnoreCase(MixArt.FOLDED_OMELETTE)) return PixelArt.crisp(MixArt.folded(context));
        int res = drawableFor(context, name);
        if (res != 0) {
            // Ground beef starts raw: the cooked beef picture, colored raw-meat pink.
            if (name.equalsIgnoreCase(RAW_BEEF)) return PixelArt.crisp(rawMeat(context, res));
            return PixelArt.crisp(ContextCompat.getDrawable(context, res));
        }
        if (name.equalsIgnoreCase("Water")) return PixelArt.crisp(waterDrop());
        // "Halved ..." with no picture of its own (e.g. a chocolate bar): break the whole one in two.
        if (name.toLowerCase(Locale.US).startsWith("halved ")) {
            int wholeRes = drawableFor(context, name.substring("halved ".length()));
            if (wholeRes != 0) return PixelArt.crisp(BreakArt.halves(context.getResources(), wholeRes));
        }

        GradientDrawable square = new GradientDrawable();
        square.setShape(GradientDrawable.RECTANGLE);
        square.setColor(placeholderColor(name));
        return square;
    }

    /**
     * PLACEHOLDER water picture: a pixel-art drop drawn in code. To use real art, add
     * res/drawable-nodpi/ingredient_water.png (it's used instead automatically).
     */
    private static android.graphics.Bitmap waterDrop() {
        String[] rows = {
                ".......##.......",
                "......#BB#......",
                "......#BB#......",
                ".....#BBBB#.....",
                ".....#BBBB#.....",
                "....#BBBBBB#....",
                "...#BBBBBBBB#...",
                "...#BWBBBBBB#...",
                "..#BWWBBBBBBB#..",
                "..#BWBBBBBBBB#..",
                ".#BBWBBBBBBBBB#.",
                ".#BBBBBBBBBBBB#.",
                ".#BBBBBBBBBBDB#.",
                ".#BBBBBBBBBBDB#.",
                ".#BBBBBBBBBDDB#.",
                "..#BBBBBBBDDB#..",
                "..#BBBBBDDDBB#..",
                "...##BBBBBB##...",
                ".....######.....",
        };
        int w = rows[0].length(), h = rows.length;
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                switch (rows[y].charAt(x)) {
                    case '#': pixels[y * w + x] = 0xFF1F4E79; break; // outline
                    case 'B': pixels[y * w + x] = 0xFF5BB4E5; break; // water
                    case 'D': pixels[y * w + x] = 0xFF3C8DC4; break; // shadow
                    case 'W': pixels[y * w + x] = 0xFFE6F6FF; break; // shine
                    default: break;
                }
            }
        }
        return android.graphics.Bitmap.createBitmap(pixels, w, h, android.graphics.Bitmap.Config.ARGB_8888);
    }

    /** The raw meat that turns into "Cooked beef" in the pan (both use the ground beef picture). */
    public static final String RAW_BEEF = "Ground beef";
    public static final String COOKED_BEEF = "Cooked beef";

    private static android.graphics.Bitmap rawBeef;

    /**
     * The meat picture recolored to look raw: every colored pixel becomes a shade of
     * raw-meat pink (darker parts darker pink), while the black outline stays as it is.
     */
    static android.graphics.Bitmap rawMeat(Context context, int drawableRes) {
        if (rawBeef != null) return rawBeef;
        android.graphics.Bitmap bitmap = DrinkArt.decode(context.getResources(), drawableRes)
                .copy(android.graphics.Bitmap.Config.ARGB_8888, true);
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        int[] pixels = new int[w * h];
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h);
        int dark = 0xFFB4505E, light = 0xFFF7AEB6; // raw meat, shadow to highlight
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = Color.alpha(p);
            if (a == 0) continue;
            float lum = (0.3f * Color.red(p) + 0.59f * Color.green(p) + 0.11f * Color.blue(p)) / 255f;
            if (lum < 0.12f) continue; // outline
            float t = Math.max(0f, Math.min(1f, (lum - 0.18f) / 0.32f));
            pixels[i] = Color.argb(a,
                    Math.round(Color.red(dark) + (Color.red(light) - Color.red(dark)) * t),
                    Math.round(Color.green(dark) + (Color.green(light) - Color.green(dark)) * t),
                    Math.round(Color.blue(dark) + (Color.blue(light) - Color.blue(dark)) * t));
        }
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
        rawBeef = bitmap;
        return bitmap;
    }

    /** The finished dish: the recipe's picture, or for cup drinks the filled cup with its fruit. */
    public static Drawable dish(Context context, Recipe recipe) {
        if (recipe.isCupDrink()) return DrinkArt.finished(context, recipe);
        if (recipe.isSmoothieBowl()) return BowlView.cover(context, recipe);
        if (recipe.servedWith != null) return withSide(context, recipe);
        return PixelArt.crisp(ContextCompat.getDrawable(context, recipe.imageRes));
    }

    /**
     * The dish with something served beside it: the dish takes most of the picture
     * (top left) and the side item (e.g. a bowl of consomme for dipping) sits at the
     * bottom right, overlapping the dish's corner a little.
     */
    private static Drawable withSide(Context context, Recipe recipe) {
        android.content.res.Resources res = context.getResources();
        android.graphics.Bitmap dish = DrinkArt.trim(DrinkArt.decode(res, recipe.imageRes));
        int sideRes = drawableFor(context, recipe.servedWith);
        if (sideRes == 0) return PixelArt.crisp(dish);
        android.graphics.Bitmap side = DrinkArt.trim(DrinkArt.decode(res, sideRes));

        int dishW = dish.getWidth(), dishH = dish.getHeight();
        int sideW = Math.round(dishW * 0.45f);
        int sideH = sideW * side.getHeight() / side.getWidth();
        int sideLeft = dishW - sideW * 3 / 4;   // a quarter of the bowl past the dish's right edge
        int sideTop = dishH - sideH / 2;        // half of it below the dish
        int w = Math.max(dishW, sideLeft + sideW);
        int h = Math.max(dishH, sideTop + sideH);

        android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(out);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
        canvas.drawBitmap(dish, 0, 0, paint);
        canvas.drawBitmap(side, null, new android.graphics.Rect(sideLeft, sideTop, sideLeft + sideW, sideTop + sideH), paint);
        return PixelArt.crisp(out);
    }

    /** A soft color picked from the name, so the same ingredient always matches. */
    private static int placeholderColor(String name) {
        int h = name.hashCode();
        h ^= h >>> 16;
        h *= 0x45d9f3b;
        h ^= h >>> 16;
        float hue = (h & 0xFFFF) / 65536f * 360f;
        return Color.HSVToColor(new float[]{hue, 0.45f, 0.88f});
    }

    /**
     * The "cut open" animation strip for an item, or 0 if there is none.
     * Named "anim_open_" + slug, e.g. "Dragon fruit" -> anim_open_dragon_fruit.png
     * (10 frames side by side, from the Pixel Fruits: Cut & Peel pack).
     */
    public static int openAnimation(Context context, String name) {
        return lookup(context, "anim_open_" + slug(name));
    }

    static int drawableFor(Context context, String name) {
        // Cooked beef is the ground beef picture as drawn (it's drawn cooked).
        if (name.equalsIgnoreCase(COOKED_BEEF)) name = RAW_BEEF;
        return lookup(context, "ingredient_" + slug(name));
    }

    private static String slug(String name) {
        return name.toLowerCase(Locale.US)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
    }

    // Looking art up by name lets new PNGs work without touching any code.
    @SuppressLint("DiscouragedApi")
    private static int lookup(Context context, String resourceName) {
        return context.getResources().getIdentifier(
                resourceName, "drawable", context.getPackageName());
    }
}
