package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/** Three pencil circles (e.g. sell / world / buy) joined by double arrows. */
public class OrbsView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private String[] labels = {"", "", ""};
    private double[] vals = {0, 0, 0};
    private double dayPct = Double.NaN;
    private boolean hasData, showDiffs;
    private float draw = 0f;
    private boolean drawnOnce;

    public OrbsView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    /** Order is right-to-left on screen: [0] right, [1] centre, [2] left. */
    void setData(String[] labels, double[] vals, boolean showDiffs, double dayPct) {
        this.labels = labels;
        this.vals = vals;
        this.showDiffs = showDiffs;
        this.dayPct = dayPct;
        this.hasData = true;
        if (!drawnOnce) {
            drawnOnce = true;
            ValueAnimator d = ValueAnimator.ofFloat(0f, 1f);
            d.setStartDelay(350);
            d.setDuration(1200);
            d.setInterpolator(new DecelerateInterpolator());
            d.addUpdateListener(an -> {
                draw = (float) an.getAnimatedValue();
                invalidate();
            });
            d.start();
        } else {
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!hasData) return;
        float w = getWidth(), h = getHeight();
        float cy = h / 2f + 6 * dp;
        float rBig = Math.min(h / 2f - 14 * dp, w * 0.15f);
        float rSmall = rBig * 0.76f;
        float cxC = w / 2f;
        float cxR = w - rSmall - 8 * dp;
        float cxL = rSmall + 8 * dp;

        Paint ink = Sketch.stroke(pal.ink, 1.9f * dp);
        Paint gold = Sketch.stroke(pal.gold, 3.0f * dp);

        Sketch.pencil(c, Sketch.circle(cxR, cy, rSmall, 1.3f * dp, 21),
                Sketch.circle(cxR + 1, cy + 1, rSmall - 1.5f * dp, 1.8f * dp, 22), ink, draw);
        Sketch.pencil(c, Sketch.circle(cxL, cy, rSmall, 1.3f * dp, 23),
                Sketch.circle(cxL - 1, cy - 1, rSmall - 1.5f * dp, 1.8f * dp, 24), ink, draw);
        Sketch.pencil(c, Sketch.circle(cxC, cy, rBig, 1.5f * dp, 25),
                Sketch.circle(cxC + 1, cy + 1, rBig - 2 * dp, 2f * dp, 26), gold, draw);

        if (draw < 0.6f) return;
        int a = (int) (255 * Math.min(1f, (draw - 0.6f) / 0.4f));

        // double arrows between circles
        Paint arr = Sketch.stroke(pal.ink, 1.6f * dp);
        arr.setAlpha(a);
        arrow(c, cxR - rSmall - 5 * dp, cxC + rBig + 5 * dp, cy, arr);
        arrow(c, cxC - rBig - 5 * dp, cxL + rSmall + 5 * dp, cy, arr);

        Paint lab = Sketch.text(pal.inkSoft, 15.6f * dp, Sketch.ruqaa(getContext()));
        Paint num = Sketch.text(pal.ink, 24.7f * dp, Sketch.handBold(getContext()));
        Paint numBig = Sketch.text(pal.ink, 32.5f * dp, Sketch.handBold(getContext()));
        lab.setAlpha(a);
        num.setAlpha(a);
        numBig.setAlpha(a);

        c.drawText(labels[0], cxR, cy - 6 * dp, lab);
        c.drawText(fmt(vals[0]), cxR, cy + 15 * dp, num);
        c.drawText(labels[1], cxC, cy - 9 * dp, lab);
        c.drawText(fmt(vals[1]), cxC, cy + 17 * dp, numBig);
        c.drawText(labels[2], cxL, cy - 6 * dp, lab);
        c.drawText(fmt(vals[2]), cxL, cy + 15 * dp, num);

        if (showDiffs) {
            Paint diff = Sketch.text(pal.inkSoft, 16.9f * dp, Sketch.hand(getContext()));
            diff.setAlpha(a);
            c.drawText(sign(vals[0] - vals[1]), (cxR - rSmall + cxC + rBig) / 2f, cy - 9 * dp, diff);
            c.drawText(sign(vals[2] - vals[1]), (cxC - rBig + cxL + rSmall) / 2f, cy - 9 * dp, diff);
        }

        // day trend arrow above the centre circle
        if (!Double.isNaN(dayPct)) {
            boolean up = dayPct >= 0;
            int col = up ? pal.up : pal.down;
            Paint tr = Sketch.stroke(col, 2.7f * dp);
            tr.setAlpha(a);
            float top = cy - rBig - 4 * dp;
            float y1 = up ? top : top - 16 * dp, y2 = up ? top - 16 * dp : top;
            c.drawPath(Sketch.line(cxC, y1, cxC, y2, 0.6f * dp, 61), tr);
            c.drawPath(Sketch.line(cxC, y2, cxC - 5 * dp, y2 + (up ? 6 : -6) * dp, 0.4f * dp, 62), tr);
            c.drawPath(Sketch.line(cxC, y2, cxC + 5 * dp, y2 + (up ? 6 : -6) * dp, 0.4f * dp, 63), tr);
            Paint pt = Sketch.text(col, 16.9f * dp, Sketch.handBold(getContext()));
            pt.setAlpha(a);
            pt.setTextAlign(Paint.Align.LEFT);
            c.drawText(String.format(Locale.US, "%.2f%%", Math.abs(dayPct)), cxC + 9 * dp, top - 4 * dp, pt);
        }
    }

    private void arrow(Canvas c, float x1, float x2, float y, Paint p) {
        c.drawPath(Sketch.line(x1, y, x2, y, 0.8f * dp, (long) x1), p);
        float d = 5 * dp;
        float s1 = x1 > x2 ? -1 : 1;
        c.drawPath(Sketch.line(x1, y, x1 + s1 * d, y - d * 0.8f, 0.3f * dp, 5), p);
        c.drawPath(Sketch.line(x1, y, x1 + s1 * d, y + d * 0.8f, 0.3f * dp, 6), p);
        c.drawPath(Sketch.line(x2, y, x2 - s1 * d, y - d * 0.8f, 0.3f * dp, 7), p);
        c.drawPath(Sketch.line(x2, y, x2 - s1 * d, y + d * 0.8f, 0.3f * dp, 8), p);
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String sign(double v) {
        return (v >= 0 ? "+" : "−") + String.format(Locale.US, "%.1f", Math.abs(v));
    }
}
