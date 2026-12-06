package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/** Precise half-ring dial: gold progress from today's low to the current price. */
public class GaugeView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private double value, shown, low, high, target, dayPct = Double.NaN;
    private String label = "";
    private boolean hasData;
    private float pos = 0f;          // animated 0..1 position on the dial
    private ValueAnimator anim;

    public GaugeView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    void setData(double value, double low, double high, double target, String label) {
        setData(value, low, high, target, label, Double.NaN);
    }

    void setData(double value, double low, double high, double target, String label, double dayPct) {
        if (high - low < value * 0.002) { // flat day: give the dial a sensible span
            double mid = (high + low) / 2;
            low = Math.min(low, mid - value * 0.004);
            high = Math.max(high, mid + value * 0.004);
        }
        final double fromVal = hasData ? shown : value * 0.98;
        final float fromPos = pos;
        this.value = value;
        this.low = low;
        this.high = high;
        this.target = target;
        this.label = label;
        this.dayPct = dayPct;
        this.hasData = true;
        final float toPos = (float) Math.max(0, Math.min(1, (value - low) / (high - low)));
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1200);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            pos = fromPos + (toPos - fromPos) * t;
            shown = fromVal + (this.value - fromVal) * t; // count-up number
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f;
        float r = Math.min(w / 2f - 34 * dp, h - 112 * dp);
        float cy = 44 * dp + r;
        float sw = 14 * dp;

        Paint track = Sketch.stroke(pal.track, sw);
        c.drawPath(Sketch.arc(cx, cy, r, 180, 180, 0, 0), track);

        // fine scale ticks outside the ring
        Paint tick = Sketch.stroke(pal.faint, 1.5f * dp);
        for (int i = 0; i <= 10; i++) {
            double a = Math.toRadians(180 + 18 * i);
            float r1 = r + sw / 2 + 5 * dp, r2 = r1 + (i % 5 == 0 ? 8 : 4) * dp;
            c.drawLine(cx + (float) Math.cos(a) * r1, cy + (float) Math.sin(a) * r1,
                    cx + (float) Math.cos(a) * r2, cy + (float) Math.sin(a) * r2, tick);
        }

        if (!hasData) {
            Paint tp = Sketch.text(pal.inkSoft, 17 * dp, Sketch.ruqaa(getContext()));
            c.drawText("جاري التحميل...", cx, cy - r / 3, tp);
            return;
        }

        // gold progress
        Paint prog = Sketch.stroke(pal.gold, sw);
        if (pos > 0.002f) c.drawPath(Sketch.arc(cx, cy, r, 180, 180 * pos, 0, 0), prog);

        // glowing marker at the current price
        double a = Math.toRadians(180 + 180 * pos);
        float mx = cx + (float) Math.cos(a) * r, my = cy + (float) Math.sin(a) * r;
        Paint halo = Sketch.fill(pal.gold);
        halo.setAlpha(55);
        c.drawCircle(mx, my, 15 * dp, halo);
        c.drawCircle(mx, my, 9 * dp, Sketch.fill(pal.paper));
        c.drawCircle(mx, my, 9 * dp, Sketch.stroke(pal.goldInk, 3.5f * dp));

        // sell target marker
        if (target > 0) {
            Paint tt = Sketch.text(pal.goldInk, 13 * dp, Sketch.hand(getContext()));
            if (target >= low && target <= high) {
                double ta = Math.toRadians(180 + 180 * (target - low) / (high - low));
                float r1 = r - sw / 2 - 2 * dp, r2 = r + sw / 2 + 2 * dp;
                c.drawLine(cx + (float) Math.cos(ta) * r1, cy + (float) Math.sin(ta) * r1,
                        cx + (float) Math.cos(ta) * r2, cy + (float) Math.sin(ta) * r2,
                        Sketch.stroke(pal.goldInk, 3 * dp));
                c.drawText("الهدف " + fmt0(target), cx + (float) Math.cos(ta) * (r + 34 * dp),
                        cy + (float) Math.sin(ta) * (r + 30 * dp), tt);
            } else {
                tt.setTextAlign(Paint.Align.RIGHT);
                c.drawText((target > high ? "الهدف ↑ " : "الهدف ↓ ") + fmt0(target), w - 4 * dp, 16 * dp, tt);
            }
        }

        // centre: price, label, change chip
        Paint big = Sketch.text(pal.ink, 46 * dp, Sketch.handBold(getContext()));
        c.drawText(String.format(Locale.US, "%.2f", shown), cx, cy - r * 0.22f, big);
        Paint lab = Sketch.text(pal.inkSoft, 15 * dp, Sketch.ruqaa(getContext()));
        c.drawText(label, cx, cy - r * 0.22f + 26 * dp, lab);
        if (!Double.isNaN(dayPct)) {
            boolean up = dayPct >= 0;
            Paint ct = Sketch.text(up ? pal.up : pal.down, 14 * dp, Sketch.handBold(getContext()));
            Sketch.chip(c, (up ? "▲ " : "▼ ") + String.format(Locale.US, "%.2f%%", Math.abs(dayPct)),
                    cx, cy + 22 * dp, ct, up ? pal.upBg : pal.downBg, 12 * dp, 26 * dp);
        }

        // day low / high under the ring ends
        Paint end = Sketch.text(pal.inkSoft, 12 * dp, Sketch.ruqaa(getContext()));
        Paint endNum = Sketch.text(pal.ink, 15 * dp, Sketch.hand(getContext()));
        c.drawText("أقل اليوم", cx - r, cy + 30 * dp, end);
        c.drawText(Sketch.f1(low), cx - r, cy + 50 * dp, endNum);
        c.drawText("أعلى اليوم", cx + r, cy + 30 * dp, end);
        c.drawText(Sketch.f1(high), cx + r, cy + 50 * dp, endNum);
    }

    private static String fmt0(double v) {
        return String.format(Locale.US, "%.0f", v);
    }
}
