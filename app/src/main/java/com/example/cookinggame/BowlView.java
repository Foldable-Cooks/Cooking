package com.example.cookinggame;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.Nullable;

/**
 * A bowl seen from straight above, with what's in it (see BowlContents): pools that
 * spread out, things dropped in, and once whisked, a smooth mix.
 *
 * PLACEHOLDER art: the bowl is drawn in code as pixel-art circles. To use a picture
 * instead, replace drawBowl() with drawing that picture.
 */
public class BowlView extends View {

    private BowlContents contents = new BowlContents();

    public BowlView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setContents(BowlContents contents) {
        this.contents = contents;
        invalidate();
    }

    public BowlContents getContents() {
        return contents;
    }

    public void reset() {
        contents.reset();
        invalidate();
    }

    /** Pours the smoothie in. Returns how long it takes to spread out, in ms. */
    public int fill(@ColorInt int color) {
        int ms = contents.fill(color);
        invalidate();
        return ms;
    }

    /** Pours milk, flour or yogurt in. */
    public void pour(String item) {
        contents.pour(item);
        invalidate();
    }

    /** Drops a topping where the player let go (view coordinates). */
    public void addTopping(String item, float viewX, float viewY) {
        float[] bowl = toBowl(viewX, viewY);
        contents.addTopping(getContext(), item, bowl[0], bowl[1]);
        invalidate();
    }

    /** Puts something in at a spot given in bowl pixels (e.g. where a yolk landed). */
    public void addToppingAt(String item, float bowlX, float bowlY) {
        contents.addTopping(getContext(), item, bowlX, bowlY);
        invalidate();
    }

    public void whisk() {
        contents.whisk();
        invalidate();
    }

    public void slosh(float x, float y) {
        if (getVisibility() != VISIBLE) return;
        contents.slosh(x, y);
        invalidate();
    }

    public void finishMix(String mixName) {
        contents.finishMix(getContext(), mixName);
        invalidate();
    }

    // ---- Bowl pixels <-> view coordinates ----

    /** How many view pixels one bowl pixel is. */
    public float scale() {
        return Math.min(getWidth(), getHeight()) / (float) BowlContents.SIZE;
    }

    private float offsetX() {
        return (getWidth() - BowlContents.SIZE * scale()) / 2f;
    }

    private float offsetY() {
        return (getHeight() - BowlContents.SIZE * scale()) / 2f;
    }

    public float[] toBowl(float viewX, float viewY) {
        return new float[]{(viewX - offsetX()) / scale(), (viewY - offsetY()) / scale()};
    }

    public float[] toView(float bowlX, float bowlY) {
        return new float[]{offsetX() + bowlX * scale(), offsetY() + bowlY * scale()};
    }

    // ---- Drawing ----

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean moving = contents.step();
        float scale = scale();
        canvas.save();
        canvas.translate(offsetX(), offsetY());
        canvas.scale(scale, scale);
        draw(canvas, contents);
        canvas.restore();
        if (moving) postInvalidateOnAnimation();
    }

    /** The recipe cover: a finished smoothie bowl with toppings laid out. */
    public static Drawable cover(Context context, Recipe recipe) {
        return picture(BowlContents.finishedExample(context, recipe));
    }

    /** A bowl of a finished mix (e.g. whisked eggs): used as that ingredient's tile picture. */
    public static Drawable mixPicture(Context context, String mixName) {
        return picture(BowlContents.mixExample(context, mixName));
    }

    private static Drawable picture(BowlContents contents) {
        int zoom = 8;
        Bitmap out = Bitmap.createBitmap(BowlContents.SIZE * zoom, BowlContents.SIZE * zoom,
                Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.scale(zoom, zoom);
        draw(canvas, contents);
        return PixelArt.crisp(out);
    }

    private static final Paint sharp = new Paint();

    /** Draws the bowl and its contents onto a canvas already scaled to bowl pixels. */
    static void draw(Canvas canvas, BowlContents contents) {
        // The bowl and pools are drawn small, then blown up without smoothing (pixel look).
        Bitmap small = Bitmap.createBitmap(BowlContents.SIZE, BowlContents.SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(small);
        drawBowl(c);
        c.save();
        c.translate(Math.round(contents.sloshX), Math.round(contents.sloshY));
        c.rotate(contents.swirl, BowlContents.CENTER, BowlContents.CENTER);
        for (BowlContents.Pool pool : contents.pools) {
            drawPool(c, pool.x, pool.y, contents.poolRadius(pool), pool.color);
        }
        c.restore();
        sharp.setFilterBitmap(false);
        canvas.drawBitmap(small, null, new Rect(0, 0, BowlContents.SIZE, BowlContents.SIZE), sharp);

        // Everything inside is kept within the bowl's inner circle.
        canvas.save();
        Path inside = new Path();
        inside.addCircle(BowlContents.CENTER, BowlContents.CENTER, BowlContents.INSIDE_RADIUS + 0.5f,
                Path.Direction.CW);
        canvas.clipPath(inside);
        canvas.translate(contents.sloshX, contents.sloshY);
        canvas.rotate(contents.swirl, BowlContents.CENTER, BowlContents.CENTER);

        if (contents.mix != null) {
            float r = contents.mixRadius();
            canvas.drawBitmap(contents.mix, null, new RectF(BowlContents.CENTER - r, BowlContents.CENTER - r,
                    BowlContents.CENTER + r, BowlContents.CENTER + r), sharp);
        }

        long now = SystemClock.uptimeMillis();
        for (BowlContents.Topping t : contents.toppings) {
            // Dropping in from above: starts bigger (closer to us) and shrinks into place.
            float p = Math.min(1f, (now - t.dropStartMs) / (float) BowlContents.DROP_MS);
            float grow = 1f + 0.6f * (1f - p * p);
            float w = t.w * grow, h = t.h * grow;
            t.art.setBounds(Math.round(t.x - w / 2f), Math.round(t.y - h / 2f),
                    Math.round(t.x + w / 2f), Math.round(t.y + h / 2f));
            t.art.draw(canvas);
        }
        canvas.restore();
    }

    // Bowl colors: a cream ceramic bowl with a dark outline.
    private static final int INK = 0xFF2B1E16;
    private static final int RIM = 0xFFF4EEE3;
    private static final int RIM_SHADE = 0xFFE3D9CA;
    private static final int INSIDE_WALL = 0xFFDCD1C0;
    private static final int INSIDE_BOTTOM = 0xFFE9E1D4;

    private static void drawBowl(Canvas c) {
        float cx = BowlContents.CENTER, cy = BowlContents.CENTER;
        circle(c, cx + 1, cy + 2, 31f, 0x33000000); // shadow on the table
        circle(c, cx, cy, 30.5f, INK);
        circle(c, cx, cy, 29.5f, RIM_SHADE);
        circle(c, cx - 0.5f, cy - 0.5f, 28.5f, RIM);   // light from the top left
        circle(c, cx, cy, 25.5f, INK);                 // inner edge of the rim
        circle(c, cx, cy, 24.5f, INSIDE_WALL);
        circle(c, cx + 1f, cy + 1f, 19f, INSIDE_BOTTOM); // flat bottom, lit from the top left
    }

    private static void drawPool(Canvas c, float cx, float cy, float radius, @ColorInt int color) {
        if (radius < 0.5f) return;
        // Keep the pool inside the bowl even if it was poured off-center.
        float d = (float) Math.hypot(cx - BowlContents.CENTER, cy - BowlContents.CENTER);
        float max = BowlContents.INSIDE_RADIUS - d;
        radius = Math.min(radius, Math.max(1f, max));
        circle(c, cx, cy, radius, darker(color, 0.85f));                    // edge
        circle(c, cx, cy, Math.max(0f, radius - 1f), color);
        if (radius > 6f) {
            circle(c, cx - radius * 0.25f, cy - radius * 0.25f, radius * 0.35f, lighter(color, 0.25f)); // shine
        }
    }

    private static final Paint fill = new Paint();

    /** A solid circle with hard pixel edges (no smoothing). */
    private static void circle(Canvas c, float cx, float cy, float r, @ColorInt int color) {
        fill.setAntiAlias(false);
        fill.setColor(color);
        c.drawOval(new RectF(cx - r, cy - r, cx + r, cy + r), fill);
    }

    @ColorInt
    private static int darker(@ColorInt int color, float f) {
        return Color.rgb(Math.round(Color.red(color) * f), Math.round(Color.green(color) * f),
                Math.round(Color.blue(color) * f));
    }

    @ColorInt
    private static int lighter(@ColorInt int color, float f) {
        return Color.rgb(Math.round(Color.red(color) + (255 - Color.red(color)) * f),
                Math.round(Color.green(color) + (255 - Color.green(color)) * f),
                Math.round(Color.blue(color) + (255 - Color.blue(color)) * f));
    }
}
