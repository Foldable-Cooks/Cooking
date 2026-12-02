package com.example.cookinggame;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Drawable;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;

/**
 * Cup pictures for drinks. The cup art is drawn with a red drink; tint() recolors
 * just the red pixels so each recipe gets its own color (see Recipe.drinkColor).
 */
public final class DrinkArt {

    private DrinkArt() {}

    /** The red the cup art is drawn with. Pixels this red come out exactly the new color. */
    private static final int BASE_RED = 202;
    private static final int BASE_REDNESS = 200;

    /** A full cup in one picture, at the cup art's own size. */
    private static Bitmap fullCup(Resources res, @ColorInt int color) {
        Bitmap back = decode(res, R.drawable.cup_back);
        Bitmap liquid = tint(res, R.drawable.cup_liquid_5, color);
        Bitmap[] front = frontParts(res);
        Bitmap out = Bitmap.createBitmap(back.getWidth(), back.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(back, 0, 0, null);
        canvas.drawBitmap(glassWithout(front[GLASS], liquid), 0, 0, null);
        canvas.drawBitmap(liquid, 0, 0, null);
        canvas.drawBitmap(front[OUTLINE], 0, 0, null);
        return out;
    }

    static final int OUTLINE = 0, GLASS = 1;

    /**
     * Splits the cup's front into its dark outline and its see-through white glass.
     * The glass would wash out the drink if drawn over it, so it goes behind the drink
     * (only where there's no drink) while the outline stays on top.
     */
    static Bitmap[] frontParts(Resources res) {
        Bitmap front = decode(res, R.drawable.cup_front);
        int w = front.getWidth(), h = front.getHeight();
        int[] pixels = new int[w * h];
        front.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] outline = new int[pixels.length];
        int[] glass = new int[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            if (Color.alpha(pixels[i]) >= 200) outline[i] = pixels[i];
            else glass[i] = pixels[i];
        }
        return new Bitmap[]{
                Bitmap.createBitmap(outline, w, h, Bitmap.Config.ARGB_8888),
                Bitmap.createBitmap(glass, w, h, Bitmap.Config.ARGB_8888),
        };
    }

    /** The glass with the drink's shape cut out of it. */
    static Bitmap glassWithout(Bitmap glass, Bitmap liquid) {
        Bitmap out = glass.copy(Bitmap.Config.ARGB_8888, true);
        if (liquid == null) return out;
        Paint cut = new Paint();
        cut.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
        new Canvas(out).drawBitmap(liquid, 0, 0, cut);
        return out;
    }

    /** How tall the cup is in real life, so the fruit beside it can be drawn to scale. */
    private static final float CUP_HEIGHT_CM = 14f;
    /** The cup is blown up this many times (no smoothing) before the fruit is added. */
    private static final int COVER_SCALE = 8;

    /**
     * The finished drink: a big full cup in the recipe's color, with its main fruit
     * sitting at the base of the cup, sized like it would be in real life.
     */
    public static Drawable finished(Context context, Recipe recipe) {
        Resources res = context.getResources();
        Bitmap cup = blowUp(fullCup(res, recipe.drinkColor), COVER_SCALE);
        int cupW = cup.getWidth();
        int cupH = cup.getHeight();

        Bitmap fruit = fruitPicture(res, artFor(context, recipe.mainFruit));
        if (fruit != null) {
            // Size the fruit to its real width, using a whole-number zoom so its pixels stay even.
            float pxPerCm = cupH / CUP_HEIGHT_CM;
            float wantedW = recipe.mainFruitCm * pxPerCm;
            if (wantedW >= fruit.getWidth()) {
                fruit = blowUp(fruit, Math.max(1, Math.round(wantedW / fruit.getWidth())));
            } else {
                // Big art (e.g. the 500px chocolate bar): shrink it smoothly to its real size.
                int h = Math.round(fruit.getHeight() * wantedW / fruit.getWidth());
                fruit = Bitmap.createScaledBitmap(fruit, Math.round(wantedW), h, true);
            }
        }

        // The fruit sits in front of the cup's base, toward the right, with its bottom
        // just below the cup's bottom so it looks like it's standing in front.
        int fruitW = fruit != null ? fruit.getWidth() : 0;
        int fruitH = fruit != null ? fruit.getHeight() : 0;
        int fruitLeft = cupW * 45 / 100 + recipe.mainFruitShiftPx * COVER_SCALE;
        int fruitTop = cupH - fruitH + fruitH / 8;
        int width = Math.max(cupW, fruitLeft + fruitW);
        int height = Math.max(cupH, fruitTop + fruitH);

        Bitmap out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint sharp = new Paint();
        sharp.setFilterBitmap(false); // keep pixels sharp
        canvas.drawBitmap(cup, 0, 0, sharp);
        if (fruit != null) canvas.drawBitmap(fruit, fruitLeft, fruitTop, sharp);
        return PixelArt.crisp(out);
    }

    /**
     * The fruit's picture with empty space trimmed off. Halved-fruit art shows both
     * halves side by side, so only one half (the left one) is used.
     */
    static Bitmap fruitPicture(Resources res, @DrawableRes int drawableRes) {
        Bitmap art = decode(res, drawableRes);
        if (art == null) return null;
        if (art.getWidth() == art.getHeight() * 2) {
            art = Bitmap.createBitmap(art, 0, 0, art.getWidth() / 2, art.getHeight());
        }
        return trim(art);
    }

    /** Crops away fully see-through rows and columns around a picture. */
    static Bitmap trim(Bitmap bitmap) {
        int w = bitmap.getWidth(), h = bitmap.getHeight();
        int left = w, top = h, right = -1, bottom = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (Color.alpha(bitmap.getPixel(x, y)) > 20) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        if (right < 0) return bitmap;
        return Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1);
    }

    /** Enlarges by a whole number with no smoothing, so every pixel stays a crisp square. */
    private static Bitmap blowUp(Bitmap bitmap, int factor) {
        if (factor == 1) return bitmap;
        return Bitmap.createScaledBitmap(bitmap,
                bitmap.getWidth() * factor, bitmap.getHeight() * factor, false);
    }

    /**
     * Recolors the red drink pixels of a picture. Lighter or darker reds keep their
     * shading: a pixel's brightness and how washed-out it is carry over to the new color.
     */
    public static Bitmap tint(Resources res, @DrawableRes int drawableRes, @ColorInt int color) {
        Bitmap bitmap = decode(res, drawableRes).copy(Bitmap.Config.ARGB_8888, true);
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int tr = Color.red(color), tg = Color.green(color), tb = Color.blue(color);
        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            int a = Color.alpha(p);
            int r = Color.red(p), g = Color.green(p), b = Color.blue(p);
            int redness = r - Math.max(g, b);
            if (a == 0 || r < 80 || redness < 40) continue; // not the drink

            float shade = Math.min(r / (float) BASE_RED, 1.3f);
            float white = clamp01(1f - redness / (float) BASE_REDNESS);
            pixels[i] = Color.argb(a,
                    mix(tr * shade, white), mix(tg * shade, white), mix(tb * shade, white));
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    /** Uses the fruit's picture by item name, e.g. "Halved mango" -> ingredient_halved_mango. */
    @SuppressWarnings("DiscouragedApi")
    static int artFor(Context context, String item) {
        if (item == null) return 0;
        String slug = item.toLowerCase(java.util.Locale.US)
                .replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
        return context.getResources().getIdentifier(
                "ingredient_" + slug, "drawable", context.getPackageName());
    }

    static Bitmap decode(Resources res, @DrawableRes int drawableRes) {
        if (drawableRes == 0) return null;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        return BitmapFactory.decodeResource(res, drawableRes, options);
    }

    /** A color channel, pushed toward white by `white` (0 = none, 1 = all the way). */
    private static int mix(float channel, float white) {
        float c = Math.min(channel, 255f);
        return Math.round(c + (255f - c) * white);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(v, 1f));
    }
}
