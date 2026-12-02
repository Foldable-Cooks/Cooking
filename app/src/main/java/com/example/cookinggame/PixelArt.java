package com.example.cookinggame;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.widget.ImageView;

import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Helpers for showing pixel art without blurring it.
 *
 * Small sprites (like 32x32 fruit) are first blown up by a whole number with no
 * smoothing, so every pixel becomes a crisp, equal-sized square. The screen then
 * only has a little resizing left to do, which it does smoothly. This keeps edges
 * sharp without the uneven, wobbly pixels plain nearest-neighbor scaling gives.
 */
public final class PixelArt {

    private PixelArt() {}

    /** Bitmaps this small or smaller count as pixel art to sharpen. */
    private static final int SMALL_PX = 160;
    /** Small sprites are blown up to about this many pixels on their longest side. */
    private static final int UPSCALE_TO_PX = 480;

    /** Already-sharpened versions, so the same sprite isn't blown up again every step. */
    private static final Map<Bitmap, Bitmap> sharpened = new WeakHashMap<>();

    /** Sets an image, keeping pixel art crisp when scaled. */
    public static void setImage(ImageView view, @DrawableRes int drawableRes) {
        view.setImageDrawable(crisp(ContextCompat.getDrawable(view.getContext(), drawableRes)));
    }

    /** Pixel-art-friendly version of a drawable (no effect on shape placeholders). */
    public static Drawable crisp(Drawable drawable) {
        if (drawable instanceof BitmapDrawable) {
            Bitmap bitmap = ((BitmapDrawable) drawable).getBitmap();
            if (bitmap != null) return crisp(bitmap);
        }
        return drawable;
    }

    /** Pixel-art-friendly drawable for a bitmap, the same size on screen as the original. */
    public static BitmapDrawable crisp(Bitmap bitmap) {
        Resources res = Resources.getSystem();
        int longest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        Bitmap shown = bitmap;
        if (longest <= SMALL_PX) {
            shown = sharpened.get(bitmap);
            if (shown == null) {
                int factor = Math.max(1, (UPSCALE_TO_PX + longest - 1) / longest);
                shown = Bitmap.createScaledBitmap(bitmap,
                        bitmap.getWidth() * factor, bitmap.getHeight() * factor, false);
                // Tell Android it's `factor` times denser, so it still measures as the original size.
                shown.setDensity(res.getDisplayMetrics().densityDpi * factor);
                sharpened.put(bitmap, shown);
            }
        }
        BitmapDrawable drawable = new BitmapDrawable(res, shown);
        // Big pictures (and the blown-up small ones) look best smoothly resized.
        drawable.setFilterBitmap(true);
        return drawable;
    }
}
