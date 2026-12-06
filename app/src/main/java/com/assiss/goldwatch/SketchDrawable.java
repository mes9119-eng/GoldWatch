package com.assiss.goldwatch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import java.util.Random;

/** Pencil-drawn backgrounds for cards, buttons, inputs, tabs and the paper page. */
class SketchDrawable extends Drawable {
    static final int CARD = 0, BUTTON = 1, GHOST = 2, INPUT = 3, TAB = 4, PAPER = 5, BADGE = 6, UNDERLINE = 7;

    private final int kind;
    private final Sketch.Pal pal;
    private final float dp;
    private final long seed;
    private boolean selected, pressed;

    SketchDrawable(Context c, int kind, long seed) {
        this.kind = kind;
        this.pal = Sketch.pal(c);
        this.dp = c.getResources().getDisplayMetrics().density;
        this.seed = seed;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float l = b.left + 4 * dp, t = b.top + 4 * dp, r = b.right - 4 * dp, bt = b.bottom - 4 * dp;
        Paint ink = Sketch.stroke(pal.ink, 1.8f * dp);
        switch (kind) {
            case PAPER: {
                c.drawColor(pal.paper);
                Paint rule = Sketch.stroke(pal.paperLine, 1.4f * dp);
                float gap = 34 * dp;
                int i = 0;
                for (float y = b.top + gap; y < b.bottom; y += gap, i++) {
                    c.drawPath(Sketch.line(b.left, y, b.right, y, 0.6f * dp, seed + i), rule);
                }
                // faint graphite speckles
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(pal.faint);
                dot.setAlpha(60);
                Random rnd = new Random(seed);
                int n = (int) (b.width() * b.height() / (dp * dp * 900));
                for (int k = 0; k < n; k++) {
                    c.drawCircle(b.left + rnd.nextFloat() * b.width(), b.top + rnd.nextFloat() * b.height(),
                            (0.4f + rnd.nextFloat() * 0.6f) * dp, dot);
                }
                break;
            }
            case CARD:
            case BADGE: {
                ink.setAlpha(kind == BADGE ? 255 : 220);
                Sketch.pencil(c, Sketch.box(l, t, r, bt, 1.2f * dp, seed),
                        Sketch.box(l + 1.5f * dp, t + 1 * dp, r - 1 * dp, bt + 1 * dp, 1.6f * dp, seed + 50), ink, 1f);
                if (kind == BADGE) {
                    Paint g = Sketch.stroke(pal.gold, 1.4f * dp);
                    g.setAlpha(140);
                    Sketch.hatch(c, l + 2 * dp, t + 2 * dp, r - 2 * dp, bt - 2 * dp, 5 * dp, g, seed);
                }
                break;
            }
            case BUTTON: {
                Paint g = Sketch.stroke(pal.gold, 2.2f * dp);
                g.setAlpha(pressed ? 255 : 230);
                Sketch.hatch(c, l + 3 * dp, t + 3 * dp, r - 3 * dp, bt - 3 * dp, (pressed ? 3 : 4.5f) * dp, g, seed);
                Sketch.pencil(c, Sketch.box(l, t, r, bt, 1.4f * dp, seed),
                        Sketch.box(l + 1 * dp, t + 1.5f * dp, r - 1.5f * dp, bt + 0.5f * dp, 1.8f * dp, seed + 9), ink, 1f);
                break;
            }
            case GHOST: {
                ink.setAlpha(pressed ? 255 : 230);
                Sketch.pencil(c, Sketch.box(l, t, r, bt, 1.4f * dp, seed),
                        Sketch.box(l + 1 * dp, t + 1 * dp, r - 1 * dp, bt + 1 * dp, 1.8f * dp, seed + 9), ink, 1f);
                break;
            }
            case UNDERLINE: {
                Paint g = Sketch.stroke(pal.gold, 3.2f * dp);
                float y = b.exactCenterY();
                Sketch.pencil(c, Sketch.line(b.left + 2 * dp, y + 1 * dp, b.right - 2 * dp, y - 1.5f * dp, 1.6f * dp, seed),
                        Sketch.line(b.left + 10 * dp, y + 3 * dp, b.right - 12 * dp, y + 1 * dp, 1.8f * dp, seed + 2), g, 1f);
                break;
            }
            case INPUT: {
                ink.setAlpha(255);
                Sketch.pencil(c, Sketch.line(l, bt - 2 * dp, r, bt - 3 * dp, 1.4f * dp, seed),
                        Sketch.line(l + 4 * dp, bt - 1 * dp, r - 2 * dp, bt - 2 * dp, 1.6f * dp, seed + 3), ink, 1f);
                break;
            }
            case TAB: {
                if (selected) {
                    Paint g = Sketch.stroke(pal.gold, 3.0f * dp);
                    float cx = b.exactCenterX(), cy = b.exactCenterY();
                    float rx = (r - l) / 2f, ry = (bt - t) / 2f;
                    c.save();
                    c.scale(1f, ry / rx, cx, cy);
                    Sketch.pencil(c, Sketch.circle(cx, cy, rx, 1.5f * dp, seed),
                            Sketch.circle(cx, cy, rx - 2 * dp, 2f * dp, seed + 4), g, 1f);
                    c.restore();
                } else {
                    ink.setAlpha(140);
                    c.drawPath(Sketch.line(l + 8 * dp, bt - 2 * dp, r - 8 * dp, bt - 3 * dp, 1f * dp, seed), ink);
                }
                break;
            }
        }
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
