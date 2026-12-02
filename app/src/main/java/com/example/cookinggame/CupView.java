package com.example.cookinggame;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

/**
 * Draws a cup and what's in it (a CupContents), in layers so things inside show through:
 *
 *   back of the cup
 *   the front's white glass, only where there's no drink (so it doesn't wash the drink out)
 *   liquid (solid)
 *   mix-ins (ice, lemon slice...), only visible inside the cup
 *   liquid again, see-through, so the mix-ins look like they're in the drink
 *   the front's outline
 *   optionally, a fruit standing at the base of the cup (results page)
 *
 * Keeps redrawing while the cup is filling or anything in it is still moving.
 * Coordinates are in pixels of the cup art (52 x 58), scaled up to fit the view.
 */
public class CupView extends View {

    /** How see-through the liquid in front of the mix-ins is (0-255). */
    private static final int FRONT_LIQUID_ALPHA = 120;
    /** How tall the cup is in real life, so a fruit beside it can be drawn to scale. */
    private static final float CUP_HEIGHT_CM = 14f;

    private final Drawable back, outline, insideMask;
    private final Bitmap glassBitmap;
    private final int cupW, cupH;

    private CupContents contents = new CupContents();

    /** Layers made from the current drink picture; remade when the level changes. */
    private Bitmap shownLiquid;
    private Drawable liquid, liquidSeeThrough, glass;

    /** Fruit drawn at the base of the cup, and where (cup-art pixels). */
    private Drawable fruit;
    private float fruitLeft, fruitTop, fruitW, fruitH;
    /** The whole picture's size: the cup, plus the fruit if it sticks out. */
    private float totalW, totalH;

    public CupView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        Resources res = getResources();
        back = PixelArt.crisp(DrinkArt.decode(res, R.drawable.cup_back));
        Bitmap[] front = DrinkArt.frontParts(res);
        outline = PixelArt.crisp(front[DrinkArt.OUTLINE]);
        glassBitmap = front[DrinkArt.GLASS];
        glass = PixelArt.crisp(glassBitmap);

        Bitmap mask = DrinkArt.decode(res, R.drawable.cup_inside_mask);
        cupW = mask.getWidth();
        cupH = mask.getHeight();
        totalW = cupW;
        totalH = cupH;
        insideMask = PixelArt.crisp(mask);
        // The mask's paint keeps only what's already drawn inside the cup.
        ((BitmapDrawable) insideMask).getPaint().setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    }

    /** Shows this cup's contents (shared, so another CupView can carry on showing it later). */
    public void setContents(CupContents contents) {
        this.contents = contents;
        contents.wake();
        invalidate();
    }

    /**
     * Stands a fruit at the base of the cup, `widthCm` wide in real life, moved `shiftPx`
     * cup-art pixels right. Same placement as the recipe cover picture.
     */
    public void setFruit(String item, float widthCm, int shiftPx) {
        Resources res = getResources();
        Bitmap art = DrinkArt.fruitPicture(res, DrinkArt.artFor(getContext(), item));
        if (art == null) return;
        fruit = PixelArt.crisp(art);
        fruitW = widthCm * cupH / CUP_HEIGHT_CM;
        fruitH = fruitW * art.getHeight() / art.getWidth();
        fruitLeft = cupW * 0.45f + shiftPx;
        fruitTop = cupH - fruitH + fruitH / 8f;
        totalW = Math.max(cupW, fruitLeft + fruitW);
        totalH = Math.max(cupH, fruitTop + fruitH);
        invalidate();
    }

    // ---- What the kitchen calls ----

    public void reset() {
        contents.reset();
        invalidate();
    }

    /** Starts filling the cup. Returns how long it takes in ms. */
    public int fill(int color) {
        int ms = contents.fill(color);
        contents.wake();
        invalidate();
        return ms;
    }

    public void addMixin(String item) {
        contents.addMixin(getContext(), item);
        invalidate();
    }

    /** Where the cup itself is drawn in this view (for checking if a drop hit it). */
    public android.graphics.RectF cupBounds() {
        float scale = Math.min(getWidth() / totalW, getHeight() / totalH);
        float left = (getWidth() - totalW * scale) / 2f;
        float top = (getHeight() - totalH * scale) / 2f;
        return new android.graphics.RectF(left, top, left + cupW * scale, top + cupH * scale);
    }

    // ---- Drawing ----

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean moving = contents.step(getResources());
        updateLiquid();

        float scale = Math.min(getWidth() / totalW, getHeight() / totalH);
        canvas.save();
        canvas.translate((getWidth() - totalW * scale) / 2f, (getHeight() - totalH * scale) / 2f);
        canvas.scale(scale, scale);

        drawLayer(canvas, back);
        drawLayer(canvas, glass);
        if (liquid != null) drawLayer(canvas, liquid);

        if (!contents.mixins.isEmpty()) {
            // Draw the mix-ins on their own layer, then keep only the part inside the cup.
            int saved = canvas.saveLayer(0, 0, cupW, cupH, null);
            for (CupContents.Mixin m : contents.mixins) {
                canvas.save();
                canvas.translate(m.x, m.y);
                canvas.rotate(m.angle);
                // Keep the picture's shape: MIXIN_SIZE wide, as tall as it needs to be.
                float halfW = CupContents.MIXIN_SIZE / 2f;
                float halfH = halfW;
                int iw = m.art.getIntrinsicWidth(), ih = m.art.getIntrinsicHeight();
                if (iw > 0 && ih > 0) halfH = halfW * ih / iw;
                m.art.setBounds(Math.round(-halfW), Math.round(-halfH), Math.round(halfW), Math.round(halfH));
                m.art.draw(canvas);
                canvas.restore();
            }
            drawLayer(canvas, insideMask);
            canvas.restoreToCount(saved);
        }

        if (liquidSeeThrough != null) drawLayer(canvas, liquidSeeThrough);
        drawLayer(canvas, outline);

        if (fruit != null) {
            fruit.setBounds(Math.round(fruitLeft), Math.round(fruitTop),
                    Math.round(fruitLeft + fruitW), Math.round(fruitTop + fruitH));
            fruit.draw(canvas);
        }
        canvas.restore();

        if (moving) postInvalidateOnAnimation();
    }

    /** Remakes the drink layers when the cup's level (or the drink) changes. */
    private void updateLiquid() {
        Bitmap now = contents.liquid(getResources());
        if (now == shownLiquid) return;
        shownLiquid = now;
        if (now == null) {
            liquid = liquidSeeThrough = null;
            glass = PixelArt.crisp(glassBitmap);
        } else {
            liquid = PixelArt.crisp(now);
            liquidSeeThrough = PixelArt.crisp(now);
            liquidSeeThrough.setAlpha(FRONT_LIQUID_ALPHA);
            glass = PixelArt.crisp(DrinkArt.glassWithout(glassBitmap, now));
        }
    }

    private void drawLayer(Canvas canvas, Drawable layer) {
        layer.setBounds(0, 0, cupW, cupH);
        layer.draw(canvas);
    }
}
