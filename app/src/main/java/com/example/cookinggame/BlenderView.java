package com.example.cookinggame;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The blender, drawn in layers so what you put in it shows inside the jar:
 *
 *   the blender (its glass is solid light blue here: that's the back of the jar)
 *   milk/yogurt, then the fruit, then a see-through layer of the milk over it,
 *     all cut to the shape of the jar's inside
 *   the blender again, with its glass mostly see-through: the front of the jar
 *
 * Fruit drops in from the top and lands in a pile. While the phone is shaken, everything
 * inside sloshes the way the phone moves (left/right, up/down). As the blending goes on
 * the fruit fades into a rising smoothie.
 *
 * Coordinates are in pixels of the blender art (180 x 342), scaled to fit the view.
 */
public class BlenderView extends View {

    /** How wide a piece of fruit is, in blender-art pixels (the jar is ~118 wide). */
    private static final float ITEM_SIZE = 46f;
    /** The widest a piece can be, so it still fits in the jar. */
    private static final float MAX_ITEM_WIDTH = 90f;
    private static final float GRAVITY = 1400f;
    /** How much each pour of milk/yogurt raises the level, in blender-art pixels. */
    private static final float LIQUID_POUR = 28f;
    /** How far the contents can slosh from their spot, in blender-art pixels. */
    private static final float MAX_SLOSH = 14f;
    @ColorInt private static final int DEFAULT_SMOOTHIE = 0xFFE86A92;

    private final Drawable body, front, mask;
    private final int artW, artH;
    /** The jar's inside: for each row, its left and right edge (-1 if none). */
    private final int[] rowLeft, rowRight;
    private final int jarTop, jarBottom;

    private static class Item {
        final Drawable art;
        final float w, h;
        float restX, restY, x, y, vy;

        Item(Drawable art, float w, float h) {
            this.art = art;
            this.w = w;
            this.h = h;
        }
    }

    /**
     * What's in the blender. Kept in Gameplay (not in this view) so it survives the
     * switch from the Assembly page (putting fruit in) to the Cooking page (blending).
     */
    public static class Contents {
        final List<Item> items = new ArrayList<>();
        int piled = 0;
        /** Milk/yogurt in the jar: where its top is heading and where it is now (art pixels from the bottom). */
        float liquidTarget = 0f, liquidShown = 0f;
        @ColorInt int liquidColor = 0xFFF6F2E8;
        /** 0 = nothing blended yet, 1 = all smoothie. */
        float blend = 0f;
        @ColorInt int smoothieColor = DEFAULT_SMOOTHIE;
        /** Slosh: how far everything inside is pushed from its spot, and how fast it's moving. */
        float sloshX, sloshY, sloshVX, sloshVY;
    }

    private Contents s = new Contents();
    private final Random random = new Random();
    private long lastFrameMs;

    /** Shows this blender's contents (shared, so the next page's blender carries on with it). */
    public void setContents(Contents contents) {
        this.s = contents;
        startAnimating();
    }
    private final Paint liquidPaint = new Paint();

    public BlenderView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        Resources res = getResources();
        body = PixelArt.crisp(DrinkArt.decode(res, R.drawable.blender_body));
        front = PixelArt.crisp(DrinkArt.decode(res, R.drawable.blender_front));
        Bitmap maskBitmap = DrinkArt.decode(res, R.drawable.blender_glass_mask);
        artW = maskBitmap.getWidth();
        artH = maskBitmap.getHeight();
        mask = PixelArt.crisp(maskBitmap);
        ((BitmapDrawable) mask).getPaint().setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));

        rowLeft = new int[artH];
        rowRight = new int[artH];
        int top = -1, bottom = -1;
        for (int y = 0; y < artH; y++) {
            rowLeft[y] = rowRight[y] = -1;
            for (int x = 0; x < artW; x++) {
                if (Color.alpha(maskBitmap.getPixel(x, y)) > 0) {
                    if (rowLeft[y] < 0) rowLeft[y] = x;
                    rowRight[y] = x;
                }
            }
            if (rowLeft[y] >= 0) {
                if (top < 0) top = y;
                bottom = y;
            }
        }
        jarTop = top;
        jarBottom = bottom;
    }

    // ---- What the kitchen calls ----

    /** Empties the blender. */
    public void reset() {
        s.items.clear();
        s.piled = 0;
        s.liquidTarget = s.liquidShown = 0f;
        s.blend = 0f;
        s.sloshX = s.sloshY = s.sloshVX = s.sloshVY = 0f;
        invalidate();
    }

    /** Drops an item in: liquids raise the level, anything else falls onto the pile. */
    public void addItem(String item) {
        String name = item.toLowerCase(Locale.US);
        if (name.equals("milk") || name.equals("yogurt")) {
            s.liquidTarget = Math.min(s.liquidTarget + LIQUID_POUR, (jarBottom - jarTop) * 0.6f);
        } else {
            Drawable art = itemArt(item);
            // Every piece covers about the same area, so long flat pictures (like the
            // chopped banana) come out wider instead of as a thin sliver.
            float w = ITEM_SIZE, h = ITEM_SIZE;
            int iw = art.getIntrinsicWidth(), ih = art.getIntrinsicHeight();
            if (iw > 0 && ih > 0) {
                float aspect = iw / (float) ih;
                w = Math.min(ITEM_SIZE * (float) Math.sqrt(aspect), MAX_ITEM_WIDTH);
                h = w / aspect;
            }
            Item it = new Item(art, w, h);
            pileSpot(it);
            it.x = it.restX;
            it.y = jarTop - h; // just above the jar, hidden under the lid
            s.items.add(it);
        }
        startAnimating();
    }

    /** The phone moved this way (screen directions, m/s²): the contents lag behind and slosh. */
    public void onPhoneMoved(float x, float y) {
        if (getVisibility() != VISIBLE || (s.items.isEmpty() && s.liquidTarget == 0f)) return;
        // Ignore the tiny jitters of a phone held still.
        if (Math.abs(x) < 0.6f && Math.abs(y) < 0.6f) return;
        s.sloshVX -= x * 6f;
        s.sloshVY -= y * 6f;
        startAnimating();
    }

    /** How far the blending has got (0 to 1), and the smoothie's color. */
    public void setBlend(float progress, @ColorInt int color) {
        s.blend = Math.max(0f, Math.min(progress, 1f));
        if (color != 0) s.smoothieColor = color;
        invalidate();
    }

    // ---- Moving ----

    /**
     * Stacks fruit in a little pile: three across the bottom, then the next row
     * a bit higher up, each a little off-center so it looks tossed in.
     */
    private void pileSpot(Item it) {
        int row = s.piled / 3, col = s.piled % 3;
        s.piled++;
        float y = jarBottom - it.h / 2f - row * ITEM_SIZE * 0.7f - 2f;
        int rowY = Math.max(jarTop, Math.min(jarBottom, Math.round(y)));
        float left = rowLeft[rowY] + it.w / 2f;
        float right = rowRight[rowY] - it.w / 2f;
        float x = left + (right - left) * (col + 0.5f) / 3f + (random.nextFloat() - 0.5f) * 8f;
        it.restX = Math.max(left, Math.min(right, x));
        it.restY = y;
    }

    private void startAnimating() {
        lastFrameMs = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    /** Moves everything along one frame. Returns true while anything is still moving. */
    private boolean step() {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min((now - lastFrameMs) / 1000f, 0.05f);
        lastFrameMs = now;
        boolean moving = false;

        // Fruit falls straight down and stops on the pile.
        for (Item it : s.items) {
            if (it.y < it.restY) {
                it.vy += GRAVITY * dt;
                it.y = Math.min(it.restY, it.y + it.vy * dt);
                if (it.y >= it.restY) it.vy = 0f;
                else moving = true;
            }
        }

        // Milk rises smoothly to its new level.
        if (s.liquidShown != s.liquidTarget) {
            s.liquidShown += (s.liquidTarget - s.liquidShown) * Math.min(1f, 5f * dt);
            if (Math.abs(s.liquidTarget - s.liquidShown) < 0.2f) s.liquidShown = s.liquidTarget;
            else moving = true;
        }

        // Slosh pulls back to the middle, slowing down as it goes.
        s.sloshVX += (-60f * s.sloshX - 7f * s.sloshVX) * dt;
        s.sloshVY += (-60f * s.sloshY - 7f * s.sloshVY) * dt;
        s.sloshX = clamp(s.sloshX + s.sloshVX * dt, MAX_SLOSH);
        s.sloshY = clamp(s.sloshY + s.sloshVY * dt, MAX_SLOSH);
        if (Math.abs(s.sloshX) > 0.05f || Math.abs(s.sloshY) > 0.05f
                || Math.abs(s.sloshVX) > 0.5f || Math.abs(s.sloshVY) > 0.5f) {
            moving = true;
        } else {
            s.sloshX = s.sloshY = s.sloshVX = s.sloshVY = 0f;
        }
        return moving;
    }

    /** Where the blender is drawn in this view (for checking if a drop hit it). */
    public android.graphics.RectF blenderBounds() {
        float scale = Math.min(getWidth() / (float) artW, getHeight() / (float) artH);
        float left = (getWidth() - artW * scale) / 2f;
        float top = (getHeight() - artH * scale) / 2f;
        return new android.graphics.RectF(left, top, left + artW * scale, top + artH * scale);
    }

    // ---- Drawing ----

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean moving = step();

        float scale = Math.min(getWidth() / (float) artW, getHeight() / (float) artH);
        canvas.save();
        canvas.translate((getWidth() - artW * scale) / 2f, (getHeight() - artH * scale) / 2f);
        canvas.scale(scale, scale);

        drawLayer(canvas, body);

        int saved = canvas.saveLayer(0, 0, artW, artH, null);
        // Milk, turning into smoothie and rising as it blends.
        float smoothieTop = (jarBottom - jarTop) * 0.8f;
        float level = s.liquidShown + (smoothieTop - s.liquidShown) * s.blend;
        @ColorInt int color = mix(s.liquidColor, s.smoothieColor, s.liquidShown > 0 ? s.blend : 1f);
        if (level > 0) {
            liquidPaint.setColor(color);
            canvas.drawRect(0, jarBottom + 1 - level + s.sloshY * 0.4f, artW, artH, liquidPaint);
        }
        // Fruit, fading away as it's blended.
        int alpha = Math.round(255 * (1f - s.blend));
        for (Item it : s.items) {
            float x = it.x + s.sloshX, y = it.y + s.sloshY;
            it.art.setAlpha(alpha);
            it.art.setBounds(Math.round(x - it.w / 2f), Math.round(y - it.h / 2f),
                    Math.round(x + it.w / 2f), Math.round(y + it.h / 2f));
            it.art.draw(canvas);
        }
        // The liquid again, see-through, so fruit under the surface looks submerged.
        if (level > 0) {
            liquidPaint.setColor(color);
            liquidPaint.setAlpha(80);
            canvas.drawRect(0, jarBottom + 1 - level + s.sloshY * 0.4f, artW, artH, liquidPaint);
            liquidPaint.setAlpha(255);
        }
        drawLayer(canvas, mask); // keep only what's inside the jar
        canvas.restoreToCount(saved);

        drawLayer(canvas, front);
        canvas.restore();

        if (moving) postInvalidateOnAnimation();
    }

    private void drawLayer(Canvas canvas, Drawable layer) {
        layer.setBounds(0, 0, artW, artH);
        layer.draw(canvas);
    }

    /**
     * The blender with a smoothie of this color inside, as one picture: used as the
     * "Smoothie" ingredient tile when it's poured out.
     */
    public static Drawable picture(Context context, @ColorInt int color) {
        Resources res = context.getResources();
        Bitmap body = DrinkArt.decode(res, R.drawable.blender_body);
        Bitmap front = DrinkArt.decode(res, R.drawable.blender_front);
        Bitmap mask = DrinkArt.decode(res, R.drawable.blender_glass_mask);
        int w = body.getWidth(), h = body.getHeight();

        // Top and bottom of the jar's inside.
        int top = -1, bottom = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (Color.alpha(mask.getPixel(x, y)) > 0) {
                    if (top < 0) top = y;
                    bottom = y;
                    break;
                }
            }
        }

        // The smoothie, cut to the shape of the jar.
        Bitmap inside = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(inside);
        Paint paint = new Paint();
        paint.setColor(color);
        c.drawRect(0, bottom + 1 - (bottom - top) * 0.8f, w, h, paint);
        Paint keepInside = new Paint();
        keepInside.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.drawBitmap(mask, 0, 0, keepInside);

        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawBitmap(body, 0, 0, null);
        canvas.drawBitmap(inside, 0, 0, null);
        canvas.drawBitmap(front, 0, 0, null);
        return PixelArt.crisp(out);
    }

    // ---- Helpers ----

    /** The item's picture with empty borders trimmed (one half, for halved fruit). */
    private Drawable itemArt(String item) {
        Bitmap bitmap = DrinkArt.fruitPicture(getResources(), DrinkArt.artFor(getContext(), item));
        if (bitmap != null) return PixelArt.crisp(bitmap);
        return FoodArt.ingredient(getContext(), item).mutate(); // colored placeholder
    }

    private static float clamp(float v, float limit) {
        return Math.max(-limit, Math.min(v, limit));
    }

    @ColorInt
    private static int mix(@ColorInt int a, @ColorInt int b, float t) {
        return Color.rgb(
                Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
