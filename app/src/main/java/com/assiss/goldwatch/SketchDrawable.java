package com.assiss.goldwatch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Clean modern backgrounds for cards, buttons, inputs, tabs, badges and accents. */
class SketchDrawable extends Drawable {
    static final int CARD = 0, BUTTON = 1, GHOST = 2, INPUT = 3, TAB = 4, PAPER = 5, BADGE = 6, UNDERLINE = 7;

    private final int kind;
    private final Sketch.Pal pal;
    private final float dp;
    private boolean selected, pressed;

    SketchDrawable(Context c, int kind, long seed) {
        this.kind = kind;
        this.pal = Sketch.pal(c);
        this.dp = c.getResources().getDisplayMetrics().density;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        RectF r = new RectF(b);
        float in = 0.5f * dp;
        RectF ri = new RectF(r.left + in, r.top + in, r.right - in, r.bottom - in);
        Paint border = Sketch.stroke(pal.border, 1f * dp);
        switch (kind) {
            case PAPER:
                c.drawColor(pal.paper);
                break;
            case CARD:
                c.drawRoundRect(ri, 20 * dp, 20 * dp, Sketch.fill(pal.card));
                c.drawRoundRect(ri, 20 * dp, 20 * dp, border);
                break;
            case BUTTON: {
                int col = pressed ? darker(pal.gold) : pal.gold;
                c.drawRoundRect(r, 16 * dp, 16 * dp, Sketch.fill(col));
                break;
            }
            case GHOST:
                if (pressed) c.drawRoundRect(ri, 16 * dp, 16 * dp, Sketch.fill(pal.track));
                c.drawRoundRect(ri, 16 * dp, 16 * dp, border);
                break;
            case INPUT:
                c.drawRoundRect(ri, 14 * dp, 14 * dp, Sketch.fill(pal.track));
                c.drawRoundRect(ri, 14 * dp, 14 * dp, border);
                break;
            case TAB:
                if (selected) {
                    c.drawRoundRect(new RectF(r.left + 3 * dp, r.top + 4 * dp, r.right - 3 * dp, r.bottom - 4 * dp),
                            12 * dp, 12 * dp, Sketch.fill(pal.gold));
                }
                break;
            case BADGE: {
                Paint g = Sketch.stroke(pal.gold, 1.2f * dp);
                Paint bg = Sketch.fill(pal.gold);
                bg.setAlpha(pal.dark ? 30 : 22);
                c.drawRoundRect(ri, 14 * dp, 14 * dp, bg);
                c.drawRoundRect(ri, 14 * dp, 14 * dp, g);
                break;
            }
            case UNDERLINE: {
                float h = Math.min(4 * dp, r.height());
                float cy = r.centerY();
                c.drawRoundRect(new RectF(r.left, cy - h / 2, r.right, cy + h / 2), h / 2, h / 2, Sketch.fill(pal.gold));
                break;
            }
        }
    }

    private static int darker(int c) {
        int r = (int) (((c >> 16) & 0xFF) * 0.85f), g = (int) (((c >> 8) & 0xFF) * 0.85f), b = (int) ((c & 0xFF) * 0.85f);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean isStateful() {
        return kind == TAB || kind == BUTTON || kind == GHOST;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        boolean sel = false, pr = false;
        for (int s : state) {
            if (s == android.R.attr.state_selected) sel = true;
            if (s == android.R.attr.state_pressed) pr = true;
        }
        if (sel != selected || pr != pressed) {
            selected = sel;
            pressed = pr;
            invalidateSelf();
            return true;
        }
        return false;
    }

    @Override
    public void setAlpha(int alpha) {}

    @Override
    public void setColorFilter(ColorFilter cf) {}

    @Override
    public int getOpacity() {
        return kind == PAPER ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
    }
}
