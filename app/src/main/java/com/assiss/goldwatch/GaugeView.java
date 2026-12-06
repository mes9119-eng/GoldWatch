package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import java.util.Locale;

/** Speedometer-style dial, drawn in pencil, showing where today's price sits. */
public class GaugeView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private double value, low, high, target;
    private String label = "", lowLabel = "قاع اليوم", highLabel = "قمة اليوم";
    private boolean hasData;
    private float draw = 0f;       // 0..1 pencil drawing progress
    private float needle = 0f;     // 0..1 needle position (animated)
    private float needleTarget = 0f;
    private boolean drawnOnce;

    public GaugeView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    void setData(double value, double low, double high, double target, String label) {
        if (high - low < value * 0.002) { // flat day: give the dial a sensible span
            double mid = (high + low) / 2;
            low = Math.min(low, mid - value * 0.004);
            high = Math.max(high, mid + value * 0.004);
        }
        this.value = value;
        this.low = low;
        this.high = high;
        this.target = target;
        this.label = label;
        this.hasData = true;
        float f = (float) ((value - low) / (high - low));
        needleTarget = Math.max(0f, Math.min(1f, f));
        if (!drawnOnce) {
            drawnOnce = true;
            ValueAnimator d = ValueAnimator.ofFloat(0f, 1f);
            d.setDuration(1100);
            d.setInterpolator(new DecelerateInterpolator());
            d.addUpdateListener(an -> {
                draw = (float) an.getAnimatedValue();
                invalidate();
            });
            d.start();
            animateNeedle(0f, 700);
        } else {
            animateNeedle(needle, 0);
        }
    }

    private void animateNeedle(float from, long delay) {
        ValueAnimator n = ValueAnimator.ofFloat(from, needleTarget);
        n.setStartDelay(delay);
        n.setDuration(1300);
        n.setInterpolator(new OvershootInterpolator(2.2f));
        n.addUpdateListener(an -> {
            needle = (float) an.getAnimatedValue();
            invalidate();
        });
        n.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float cx = w / 2f;
        float r = Math.min(w / 2f - 30 * dp, h - 80 * dp);
        float cy = 34 * dp + r;

        Paint ink = Sketch.stroke(pal.ink, 2.2f * dp);
        Sketch.pencil(c, Sketch.arc(cx, cy, r, 180, 180, 1.4f * dp, 11),
                Sketch.arc(cx, cy, r - 3 * dp, 181, 178, 2f * dp, 12), ink, draw);

        // tick marks
        Paint tick = Sketch.stroke(pal.ink, 1.5f * dp);
        for (int i = 0; i <= 10; i++) {
            if (draw < i / 10f) break;
            double a = Math.toRadians(180 + 18 * i);
            float len = (i % 5 == 0 ? 14 : 8) * dp;
            float x1 = cx + (float) Math.cos(a) * (r - 4 * dp), y1 = cy + (float) Math.sin(a) * (r - 4 * dp);
            float x2 = cx + (float) Math.cos(a) * (r - 4 * dp - len), y2 = cy + (float) Math.sin(a) * (r - 4 * dp - len);
            c.drawPath(Sketch.line(x1, y1, x2, y2, 0.6f * dp, 40 + i), tick);
        }

        // light hatching on the two ends of the dial (near low / near high)
        if (draw > 0.9f) {
            Paint hd = Sketch.stroke(pal.down, 1.4f * dp);
            hd.setAlpha(110);
            Paint hu = Sketch.stroke(pal.up, 1.4f * dp);
            hu.setAlpha(110);
            for (int i = 0; i < 7; i++) {
                double a1 = Math.toRadians(182 + i * 4.5), a2 = Math.toRadians(358 - i * 4.5);
                c.drawPath(Sketch.line(cx + (float) Math.cos(a1) * (r + 4 * dp), cy + (float) Math.sin(a1) * (r + 4 * dp),
                        cx + (float) Math.cos(a1 + 0.05) * (r + 11 * dp), cy + (float) Math.sin(a1 + 0.05) * (r + 11 * dp),
                        0.4f * dp, 70 + i), hd);
                c.drawPath(Sketch.line(cx + (float) Math.cos(a2) * (r + 4 * dp), cy + (float) Math.sin(a2) * (r + 4 * dp),
                        cx + (float) Math.cos(a2 - 0.05) * (r + 11 * dp), cy + (float) Math.sin(a2 - 0.05) * (r + 11 * dp),
                        0.4f * dp, 90 + i), hu);
            }
        }

        if (!hasData) {
            Paint tp = Sketch.text(pal.inkSoft, 19.5f * dp, Sketch.ruqaa(getContext()));
            c.drawText("جاري التحميل...", cx, cy - r / 3, tp);
            return;
        }

        // sell target marker (gold leaf)
        Paint gold = Sketch.stroke(pal.gold, 8.1f * dp);
        Paint goldTxt = Sketch.text(pal.goldInk, 15.6f * dp, Sketch.ruqaa(getContext()));
        if (target > 0 && draw > 0.95f) {
            if (target >= low && target <= high) {
                float f = (float) ((target - low) / (high - low));
                float ang = 180 + 180 * f;
                c.drawPath(Sketch.arc(cx, cy, r + 1 * dp, ang - 5, 10, 0.5f * dp, 99), gold);
                double a = Math.toRadians(ang);
                c.drawText("هدفك " + fmt0(target), cx + (float) Math.cos(a) * (r + 20 * dp),
                        cy + (float) Math.sin(a) * (r + 16 * dp), goldTxt);
            } else {
                goldTxt.setTextAlign(Paint.Align.RIGHT);
                c.drawText((target > high ? "هدفك فوق ↗ " : "هدفك تحت ↙ ") + fmt0(target),
                        w - 6 * dp, 14 * dp, goldTxt);
            }
        }

        // needle
        double na = Math.toRadians(180 + 180 * needle);
        float nl = r - 22 * dp;
        float nx = cx + (float) Math.cos(na) * nl, ny = cy + (float) Math.sin(na) * nl;
        Paint np = Sketch.stroke(pal.ink, 4.1f * dp);
        Sketch.pencil(c, Sketch.line(cx, cy, nx, ny, 1f * dp, 7),
                Sketch.line(cx + 1 * dp, cy + 1 * dp, nx + 1 * dp, ny, 1.2f * dp, 8), np, 1f);
        Paint hub = new Paint(Paint.ANTI_ALIAS_FLAG);
        hub.setColor(pal.gold);
        c.drawCircle(cx, cy, 8 * dp, hub);
        Paint hubInk = Sketch.stroke(pal.ink, 1.6f * dp);
        c.drawPath(Sketch.circle(cx, cy, 8.5f * dp, 0.6f * dp, 3), hubInk);

        // big price + label
        Paint big = Sketch.text(pal.ink, 52.0f * dp, Sketch.handBold(getContext()));
        c.drawText(String.format(Locale.US, "%.2f", value), cx, cy - r * 0.32f, big);
        Paint lab = Sketch.text(pal.inkSoft, 18.2f * dp, Sketch.ruqaa(getContext()));
        c.drawText(label, cx, cy + 30 * dp, lab);

        // ends
        Paint end = Sketch.text(pal.inkSoft, 14.3f * dp, Sketch.ruqaa(getContext()));
        Paint endNum = Sketch.text(pal.ink, 18.2f * dp, Sketch.hand(getContext()));
        c.drawText(lowLabel, cx - r, cy + 22 * dp, end);
        c.drawText(fmt1(low), cx - r, cy + 38 * dp, endNum);
        c.drawText(highLabel, cx + r, cy + 22 * dp, end);
        c.drawText(fmt1(high), cx + r, cy + 38 * dp, endNum);
    }

    private static String fmt0(double v) {
        return String.format(Locale.US, "%.0f", v);
    }

    private static String fmt1(double v) {
        return String.format(Locale.US, "%.1f", v);
    }
}
