package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/** Pencil ring that fills with gold as the sell price moves from your average cost to your target. */
public class ProfitRingView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private double pl, plPct, grams, avg, target, sellNow;
    private float fill = 0f, fillTarget = 0f, draw = 0f;
    private boolean hasData, drawnOnce;

    public ProfitRingView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    void setData(double pl, double plPct, double grams, double avg, double target, double sellNow) {
        this.pl = pl;
        this.plPct = plPct;
        this.grams = grams;
        this.avg = avg;
        this.target = target;
        this.sellNow = sellNow;
        this.hasData = true;
        if (pl >= 0) {
            fillTarget = target > avg ? (float) Math.min(1, (sellNow - avg) / (target - avg)) : 0f;
        } else {
            fillTarget = -(float) Math.min(1, Math.abs(plPct) / 5.0); // a 5% loss = full red ring
        }
        ValueAnimator d = ValueAnimator.ofFloat(drawnOnce ? 1f : 0f, 1f);
        ValueAnimator f = ValueAnimator.ofFloat(drawnOnce ? fill : 0f, fillTarget);
        drawnOnce = true;
        d.setDuration(900);
        f.setStartDelay(500);
        f.setDuration(1400);
        f.setInterpolator(new DecelerateInterpolator());
        d.addUpdateListener(an -> {
            draw = (float) an.getAnimatedValue();
            invalidate();
        });
        f.addUpdateListener(an -> {
            fill = (float) an.getAnimatedValue();
            invalidate();
        });
        d.start();
        f.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!hasData) return;
        float w = getWidth(), h = getHeight();
        float r = Math.min(h / 2f - 14 * dp, w * 0.24f);
        float cx = w - r - 16 * dp; // ring on the right (RTL start)
        float cy = h / 2f;

        Paint track = Sketch.stroke(pal.faint, 9 * dp);
        c.drawPath(Sketch.circle(cx, cy, r, 0.8f * dp, 31), track);

        if (fill != 0f) {
            boolean up = fill > 0;
            Paint fp = Sketch.stroke(up ? pal.gold : pal.down, 9 * dp);
            float sweep = 360f * Math.abs(fill);
            c.drawPath(Sketch.arc(cx, cy, r, -90, up ? sweep : -sweep, 0.8f * dp, 32), fp);
        }
        Paint ink = Sketch.stroke(pal.ink, 1.2f * dp);
        ink.setAlpha(170);
        Sketch.pencil(c, Sketch.circle(cx, cy, r + 8 * dp, 1.2f * dp, 33),
                Sketch.circle(cx, cy, r - 8 * dp, 1.2f * dp, 34), ink, draw);

        int col = pl >= 0 ? pal.up : pal.down;
        Paint lab = Sketch.text(pal.inkSoft, 11 * dp, Sketch.ruqaa(getContext()));
        c.drawText("لو بعت الحين", cx, cy - 12 * dp, lab);
        Paint big = Sketch.text(col, 22 * dp, Sketch.handBold(getContext()));
        c.drawText((pl >= 0 ? "+" : "−") + String.format(Locale.US, "%,.0f", Math.abs(pl)), cx, cy + 10 * dp, big);
        Paint pct = Sketch.text(col, 13 * dp, Sketch.hand(getContext()));
        c.drawText((plPct >= 0 ? "+" : "−") + String.format(Locale.US, "%.2f%%", Math.abs(plPct)), cx, cy + 26 * dp, pct);

        // side notes, written like margin notes in a sketchbook
        float tx = cx - r - 26 * dp;
        Paint note = Sketch.text(pal.inkSoft, 13 * dp, Sketch.ruqaa(getContext()));
        note.setTextAlign(Paint.Align.RIGHT);
        Paint val = Sketch.text(pal.ink, 18 * dp, Sketch.handBold(getContext()));
        val.setTextAlign(Paint.Align.RIGHT);
        float y = cy - 34 * dp;
        c.drawText("الكمية (جرام)", tx, y, note);
        c.drawText(String.format(Locale.US, "%,.2f", grams), tx, y + 19 * dp, val);
        y += 44 * dp;
        c.drawText("متوسط شرائك", tx, y, note);
        c.drawText(String.format(Locale.US, "%.2f", avg), tx, y + 19 * dp, val);

        Paint goal = Sketch.text(pal.goldInk, 12 * dp, Sketch.ruqaa(getContext()));
        goal.setTextAlign(Paint.Align.RIGHT);
        String g;
        if (target > avg && pl >= 0) {
            g = String.format(Locale.US, "%.0f", Math.max(0, fillTarget) * 100) + "٪ من هدفك (" + String.format(Locale.US, "%.0f", target) + ")";
        } else if (target <= 0) {
            g = "حط هدف البيع في التنبيهات";
        } else if (pl < 0) {
            g = "تحت متوسطك بـ " + String.format(Locale.US, "%.2f", avg - sellNow) + " ريال";
        } else {
            g = "هدفك تحت متوسطك";
        }
        c.drawText(g, tx, y + 46 * dp, goal);
    }
}
