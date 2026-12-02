package com.example.cookinggame;

import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.HashMap;
import java.util.Map;

/**
 * Snaps a picture of something (a chocolate bar, a granola bar) in two: it's broken across
 * its length along a jagged line, and the two halves are pulled apart with a slight tilt.
 * Used for "Halved ..." items that have no picture of their own.
 */
public final class BreakArt {

    private BreakArt() {}

    private static final Map<Integer, Bitmap> cache = new HashMap<>();

    /** The two broken halves of the picture `drawableRes`, side by side (or one above the other). */
    public static Bitmap halves(Resources res, int drawableRes) {
        Bitmap cached = cache.get(drawableRes);
        if (cached != null) return cached;

        Bitmap whole = DrinkArt.trim(DrinkArt.decode(res, drawableRes));
        int w = whole.getWidth(), h = whole.getHeight();
        // Break across the length: a tall bar breaks into top and bottom,
        // a wide or square one into left and right.
        boolean topAndBottom = h > w * 1.2f;
        int length = topAndBottom ? h : w;
        int across = topAndBottom ? w : h;
        int middle = length / 2;
        int zig = Math.max(1, Math.round(length * 0.03f)); // how jagged the break is
        int step = Math.max(2, Math.round(across * 0.12f)); // how often it zigzags

        int[] pixels = new int[w * h];
        whole.getPixels(pixels, 0, w, 0, 0, w, h);
        int[] first = new int[w * h];
        int[] second = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int along = topAndBottom ? y : x;
                int cross = topAndBottom ? x : y;
                int breakAt = middle + ((cross / step) % 2 == 0 ? zig : -zig);
                int i = y * w + x;
                if (along < breakAt) first[i] = pixels[i];
                else second[i] = pixels[i];
            }
        }
        Bitmap a = Bitmap.createBitmap(first, w, h, Bitmap.Config.ARGB_8888);
        Bitmap b = Bitmap.createBitmap(second, w, h, Bitmap.Config.ARGB_8888);

        // Pull the halves apart and tip them away from each other a little.
        int gap = Math.round(length * 0.18f);
        int pad = Math.round(Math.max(w, h) * 0.12f); // room for the tilt
        int outW = w + 2 * pad + (topAndBottom ? 0 : gap);
        int outH = h + 2 * pad + (topAndBottom ? gap : 0);
        Bitmap out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        // Big pictures are smoothed when tilted; small pixel art is kept sharp.
        Paint paint = new Paint();
        paint.setFilterBitmap(Math.max(w, h) > 160);
        float cx = pad + w / 2f, cy = pad + h / 2f;

        canvas.save();
        canvas.rotate(-7f, cx - (topAndBottom ? 0 : w / 4f), cy - (topAndBottom ? h / 4f : 0));
        canvas.drawBitmap(a, pad, pad, paint);
        canvas.restore();

        canvas.save();
        float dx = topAndBottom ? 0 : gap, dy = topAndBottom ? gap : 0;
        canvas.rotate(6f, cx + dx + (topAndBottom ? 0 : w / 4f), cy + dy + (topAndBottom ? h / 4f : 0));
        canvas.drawBitmap(b, pad + dx, pad + dy, paint);
        canvas.restore();

        Bitmap result = DrinkArt.trim(out);
        cache.put(drawableRes, result);
        return result;
    }
}
