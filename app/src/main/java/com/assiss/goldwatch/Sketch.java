package com.assiss.goldwatch;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Pencil-on-paper drawing helpers. Every shape is drawn with a slight,
 * repeatable wobble so it looks hand drawn rather than machine perfect.
 */
final class Sketch {
    private Sketch() {}

    // ---------- palette ----------
    static final class Pal {
        int paper, paperLine, ink, inkSoft, faint, gold, goldInk, up, down;
        boolean dark;
    }

    static boolean isNight(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static Pal pal(Context c) {
        Pal p = new Pal();
        p.dark = isNight(c);
        if (p.dark) { // charcoal paper + chalk
            p.paper = 0xFF1E1D1B;
            p.paperLine = 0xFF2C2B28;
            p.ink = 0xFFF1EFE8;
            p.inkSoft = 0xFFB4B2A9;
            p.faint = 0xFF55534E;
            p.gold = 0xFFEF9F27;
            p.goldInk = 0xFFFAC775;
            p.up = 0xFF97C459;
            p.down = 0xFFF09595;
        } else { // cream sketchbook + graphite
            p.paper = 0xFFF4EFE4;
            p.paperLine = 0xFFE6DFD0;
            p.ink = 0xFF2C2C2A;
            p.inkSoft = 0xFF5F5E5A;
            p.faint = 0xFFC9C1B0;
            p.gold = 0xFFB8902A;
            p.goldInk = 0xFF854F0B;
            p.up = 0xFF3B6D11;
            p.down = 0xFFA32D2D;
        }
        return p;
    }

    // ---------- fonts ----------
    private static Typeface ruqaa, ruqaaBold, hand, handBold;

    static Typeface ruqaa(Context c) {
        if (ruqaa == null) ruqaa = load(c, R.font.ruqaa);
        return ruqaa;
    }

    static Typeface ruqaaBold(Context c) {
        if (ruqaaBold == null) ruqaaBold = load(c, R.font.ruqaa_bold);
        return ruqaaBold;
    }

    /** Hand-written digits. */
    static Typeface hand(Context c) {
        if (hand == null) hand = load(c, R.font.hand);
        return hand;
    }

    static Typeface handBold(Context c) {
        if (handBold == null) handBold = load(c, R.font.hand_bold);
        return handBold;
    }

    private static Typeface load(Context c, int id) {
        try {
            return c.getResources().getFont(id);
        } catch (Exception e) {
            return Typeface.DEFAULT;
        }
    }

    // ---------- wobbly noise ----------
    /** Smooth repeatable noise in [-1, 1] along t. */
    static final class Wobble {
        private final float[] f = new float[3], ph = new float[3], a = {0.55f, 0.3f, 0.15f};

        Wobble(long seed) {
            Random r = new Random(seed);
            for (int i = 0; i < 3; i++) {
                f[i] = 1.2f + r.nextFloat() * (2.5f + i * 3f);
                ph[i] = r.nextFloat() * 6.283f;
            }
        }

        float at(float t) {
            float s = 0;
            for (int i = 0; i < 3; i++) s += a[i] * (float) Math.sin(f[i] * t * 6.283f + ph[i]);
            return s;
        }
    }

    // ---------- shapes ----------
    static Path line(float x1, float y1, float x2, float y2, float wob, long seed) {
        Wobble w = new Wobble(seed);
        Path p = new Path();
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.5f) {
            p.moveTo(x1, y1);
            p.lineTo(x2, y2);
            return p;
        }
        float nx = -dy / len, ny = dx / len;
        int n = Math.max(2, (int) (len / 6));
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            float env = (float) Math.sin(Math.PI * t) * 0.8f + 0.2f;
            float o = w.at(t) * wob * env;
            float x = x1 + dx * t + nx * o, y = y1 + dy * t + ny * o;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        return p;
    }

    /** Arc in degrees (0 = 3 o'clock, clockwise, like Canvas). */
    static Path arc(float cx, float cy, float r, float startDeg, float sweepDeg, float wob, long seed) {
        Wobble w = new Wobble(seed);
        Path p = new Path();
        int n = Math.max(8, (int) (Math.abs(sweepDeg) * r / 200f));
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            double a = Math.toRadians(startDeg + sweepDeg * t);
            float rr = r + w.at(t) * wob;
            float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        return p;
    }

    /** Hand-drawn circle that overshoots its start a little, like a pencil loop. */
    static Path circle(float cx, float cy, float r, float wob, long seed) {
        Random rnd = new Random(seed);
        float start = rnd.nextFloat() * 360f;
        return arc(cx, cy, r, start, 372f + rnd.nextFloat() * 10f, wob, seed * 31 + 7);
    }

    /** Box from four separate strokes whose ends overshoot the corners. */
    static Path box(float l, float t, float r, float b, float wob, long seed) {
        float o = Math.min(6f, (r - l) * 0.02f + 2f);
        Path p = new Path();
        p.addPath(line(l - o, t + 1, r + o * 0.6f, t - 1, wob, seed));
        p.addPath(line(r + 1, t - o * 0.6f, r - 1, b + o, wob, seed + 1));
        p.addPath(line(r + o * 0.4f, b, l - o * 0.7f, b + 1, wob, seed + 2));
        p.addPath(line(l, b + o * 0.5f, l + 1, t - o, wob, seed + 3));
        return p;
    }

    /** Draws a path twice (a firm stroke + a light second pass), up to `progress` of its length. */
    static void pencil(Canvas c, Path main, Path second, Paint paint, float progress) {
        int alpha = paint.getAlpha();
        float sw = paint.getStrokeWidth();
        draw(c, main, paint, progress);
        if (second != null) {
            paint.setAlpha((int) (alpha * 0.45f));
            paint.setStrokeWidth(sw * 0.55f);
            draw(c, second, paint, progress);
            paint.setAlpha(alpha);
            paint.setStrokeWidth(sw);
        }
    }

    /** Draws only the first `progress` (0..1) of a path's total length. */
    static void draw(Canvas c, Path p, Paint paint, float progress) {
        if (progress >= 0.999f) {
            c.drawPath(p, paint);
            return;
        }
        if (progress <= 0f) return;
        PathMeasure pm = new PathMeasure(p, false);
        float total = 0;
        do {
            total += pm.getLength();
        } while (pm.nextContour());
        float want = total * progress;
        pm = new PathMeasure(p, false);
        Path out = new Path();
        do {
            float len = pm.getLength();
            if (want <= 0) break;
            pm.getSegment(0, Math.min(len, want), out, true);
            want -= len;
        } while (pm.nextContour());
        c.drawPath(out, paint);
    }

    /** Parallel diagonal hatching lines inside a rectangle, like pencil shading. */
    static void hatch(Canvas c, float l, float t, float r, float b, float gap, Paint paint, long seed) {
        c.save();
        c.clipRect(l, t, r, b);
        float h = b - t;
        int i = 0;
        for (float x = l - h; x < r; x += gap, i++) {
            c.drawPath(line(x, b, x + h, t, 0.8f, seed + i), paint);
        }
        c.restore();
    }

    static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        p.setStrokeWidth(width);
        return p;
    }

    static Paint text(int color, float size, Typeface tf) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setTextSize(size);
        p.setTypeface(tf);
        p.setTextAlign(Paint.Align.CENTER);
        return p;
    }
}
