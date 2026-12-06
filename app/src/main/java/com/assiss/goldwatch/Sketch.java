package com.assiss.goldwatch;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.Locale;

/** Theme palette, fonts and precise drawing helpers (modern graphite + gold look). */
final class Sketch {
    private Sketch() {}

    // ---------- palette ----------
    static final class Pal {
        int paper, card, border, track, ink, inkSoft, faint, gold, goldInk, onGold, up, down, upBg, downBg;
        boolean dark;
    }

    static boolean isNight(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    static Pal pal(Context c) {
        Pal p = new Pal();
        p.dark = isNight(c);
        if (p.dark) {
            p.paper = 0xFF0E1116;
            p.card = 0xFF151A21;
            p.border = 0xFF2A2F38;
            p.track = 0xFF1F252E;
            p.ink = 0xFFFFFFFF;
            p.inkSoft = 0xFF9AA3B2;
            p.faint = 0xFF3A414D;
            p.gold = 0xFFD4A537;
            p.goldInk = 0xFFF5D27A;
            p.up = 0xFF3DD68C;
            p.down = 0xFFFF7A7A;
            p.upBg = 0xFF12301F;
            p.downBg = 0xFF3A1A1C;
        } else {
            p.paper = 0xFFF4F5F7;
            p.card = 0xFFFFFFFF;
            p.border = 0xFFE1E4E9;
            p.track = 0xFFEBEDF1;
            p.ink = 0xFF0E1116;
            p.inkSoft = 0xFF5A6372;
            p.faint = 0xFFB9BFC8;
            p.gold = 0xFFC4952A;
            p.goldInk = 0xFF8A6100;
            p.up = 0xFF12A150;
            p.down = 0xFFD93A3A;
            p.upBg = 0xFFDDF4E7;
            p.downBg = 0xFFFBE3E3;
        }
        p.onGold = 0xFF0E1116;
        return p;
    }

    // ---------- fonts (IBM Plex Sans Arabic) ----------
    private static Typeface regular, medium, bold;

    static Typeface ruqaa(Context c) { // regular text
        if (regular == null) regular = load(c, R.font.plex);
        return regular;
    }

    static Typeface ruqaaBold(Context c) {
        return handBold(c);
    }

    static Typeface hand(Context c) { // medium numbers
        if (medium == null) medium = load(c, R.font.plex_medium);
        return medium;
    }

    static Typeface handBold(Context c) { // bold numbers / headings
        if (bold == null) bold = load(c, R.font.plex_bold);
        return bold;
    }

    private static Typeface load(Context c, int id) {
        try {
            return c.getResources().getFont(id);
        } catch (Exception e) {
            return Typeface.DEFAULT;
        }
    }

    // ---------- precise shapes ----------
    static Path line(float x1, float y1, float x2, float y2, float wob, long seed) {
        Path p = new Path();
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        return p;
    }

    /** Arc in degrees (0 = 3 o'clock, clockwise, like Canvas). */
    static Path arc(float cx, float cy, float r, float startDeg, float sweepDeg, float wob, long seed) {
        Path p = new Path();
        p.addArc(new RectF(cx - r, cy - r, cx + r, cy + r), startDeg, sweepDeg);
        return p;
    }

    static Path circle(float cx, float cy, float r, float wob, long seed) {
        Path p = new Path();
        p.addCircle(cx, cy, r, Path.Direction.CW);
        return p;
    }

    static Path box(float l, float t, float r, float b, float wob, long seed) {
        Path p = new Path();
        p.addRoundRect(new RectF(l, t, r, b), 14, 14, Path.Direction.CW);
        return p;
    }

    /** Draws the main path (the second pass is ignored in the modern theme). */
    static void pencil(Canvas c, Path main, Path second, Paint paint, float progress) {
        draw(c, main, paint, progress);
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

    static Paint stroke(int color, float width) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        p.setStrokeWidth(width);
        return p;
    }

    static Paint fill(int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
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

    /** Rounded "chip" with centred text, e.g. ▲ 0.42% on a soft green background. */
    static void chip(Canvas c, String s, float cx, float cy, Paint txt, int bg, float padX, float h) {
        float w = txt.measureText(s) + padX * 2;
        RectF r = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
        c.drawRoundRect(r, h / 2, h / 2, fill(bg));
        Paint.FontMetrics fm = txt.getFontMetrics();
        c.drawText(s, cx, cy - (fm.ascent + fm.descent) / 2, txt);
    }

    static String f1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    static String f2(double v) {
        return String.format(Locale.US, "%.2f", v);
    }
}
