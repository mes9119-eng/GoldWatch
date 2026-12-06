package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/** Ring that fills with gold as the sell price moves from your average cost to your target. */
public class ProfitRingView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private double pl, plPct, grams, avg, target, sellNow, shownPl;
    private float fill = 0f, fillTarget = 0f;
    private boolean hasData;
    private ValueAnimator anim;

    public ProfitRingView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    void setData(double pl, double plPct, double grams, double avg, double target, double sellNow) {
        final float fromFill = fill;
        final double fromPl = hasData ? shownPl : 0;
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
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1200);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            fill = fromFill + (fillTarget - fromFill) * t;
            shownPl = fromPl + (this.pl - fromPl) * t;
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!hasData) return;
        float w = getWidth(), h = getHeight();
        float sw = 12 * dp;
        float r = Math.min(h / 2f - sw, w * 0.22f);
        float cx = w - r - sw - 4 * dp; // ring on the right (RTL start)
        float cy = h / 2f;

        c.drawPath(Sketch.circle(cx, cy, r, 0, 0), Sketch.stroke(pal.track, sw));
        if (Math.abs(fill) > 0.002f) {
            boolean up = fill > 0;
            Paint fp = Sketch.stroke(up ? pal.gold : pal.down, sw);
            float sweep = 360f * Math.abs(fill);
            c.drawPath(Sketch.arc(cx, cy, r, -90, up ? sweep : -sweep, 0, 0), fp);
        }

        int col = pl >= 0 ? pal.up : pal.down;
        Paint big = Sketch.text(col, 24 * dp, Sketch.handBold(getContext()));
        c.drawText((shownPl >= 0 ? "+" : "−") + String.format(Locale.US, "%,.0f", Math.abs(shownPl)), cx, cy + 6 * dp, big);
        Paint lab = Sketch.text(pal.inkSoft, 12 * dp, Sketch.ruqaa(getContext()));
        c.drawText("ريال لو بعت", cx, cy + 26 * dp, lab);

        // stats on the left side
        float tx = cx - r - sw - 18 * dp;
        Paint note = Sketch.text(pal.inkSoft, 13 * dp, Sketch.ruqaa(getContext()));
        note.setTextAlign(Paint.Align.RIGHT);
        Paint val = Sketch.text(pal.ink, 19 * dp, Sketch.handBold(getContext()));
        val.setTextAlign(Paint.Align.RIGHT);
        float y = cy - 56 * dp;
        c.drawText("الكمية", tx, y, note);
        c.drawText(String.format(Locale.US, "%,.2f جم", grams), tx, y + 22 * dp, val);
        y += 50 * dp;
        c.drawText("متوسط الشراء", tx, y, note);
        c.drawText(String.format(Locale.US, "%.2f", avg), tx, y + 22 * dp, val);

        Paint ret = Sketch.text(col, 13 * dp, Sketch.handBold(getContext()));
        ret.setTextAlign(Paint.Align.RIGHT);
        c.drawText("العائد " + (plPct >= 0 ? "+" : "−") + String.format(Locale.US, "%.2f%%", Math.abs(plPct)),
                tx, y + 48 * dp, ret);
        if (target > avg && pl >= 0) {
            Paint gp = Sketch.text(pal.goldInk, 12 * dp, Sketch.hand(getContext()));
            gp.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.format(Locale.US, "%.0f%%", Math.max(0, fillTarget) * 100) + " من هدف " + String.format(Locale.US, "%.0f", target),
                    tx, y + 66 * dp, gp);
        }
    }
}
