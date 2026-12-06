package com.assiss.goldwatch;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.Locale;

/** Three price cards (e.g. sell / world / buy). Index 0 is drawn on the right (RTL). */
public class OrbsView extends View {
    private final float dp;
    private final Sketch.Pal pal;
    private String[] labels = {"", "", ""};
    private double[] vals = {0, 0, 0}, shown = {0, 0, 0};
    private boolean hasData, bank;
    private ValueAnimator anim;

    public OrbsView(Context c, AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        pal = Sketch.pal(c);
    }

    void setData(String[] labels, double[] vals, boolean bank, double dayPct) {
        final double[] from = hasData ? shown.clone() : new double[]{vals[0] * 0.98, vals[1] * 0.98, vals[2] * 0.98};
        this.labels = labels;
        this.vals = vals;
        this.bank = bank;
        this.hasData = true;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1000);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(an -> {
            float t = (float) an.getAnimatedValue();
            for (int i = 0; i < 3; i++) shown[i] = from[i] + (this.vals[i] - from[i]) * t;
            invalidate();
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!hasData) return;
        float w = getWidth(), h = getHeight();
        float gap = 10 * dp;
        float cw = (w - gap * 2) / 3f;
        int[] colors = bank ? new int[]{pal.down, pal.ink, pal.up} : new int[]{pal.ink, pal.ink, pal.ink};
        for (int i = 0; i < 3; i++) {
            float right = w - i * (cw + gap);
            RectF r = new RectF(right - cw + 0.5f * dp, 0.5f * dp, right - 0.5f * dp, h - 0.5f * dp);
            boolean centre = i == 1;
            c.drawRoundRect(r, 18 * dp, 18 * dp, Sketch.fill(pal.card));
            c.drawRoundRect(r, 18 * dp, 18 * dp, Sketch.stroke(centre ? pal.gold : pal.border, (centre ? 1.8f : 1f) * dp));

            float cx = r.centerX();
            Paint lab = Sketch.text(pal.inkSoft, 13 * dp, Sketch.ruqaa(getContext()));
            c.drawText(labels[i], cx, r.top + 28 * dp, lab);
            Paint num = Sketch.text(centre && bank ? pal.goldInk : colors[i], (centre ? 25 : 22) * dp, Sketch.handBold(getContext()));
            c.drawText(Sketch.f1(shown[i]), cx, r.centerY() + 12 * dp, num);

            String sub;
            if (bank) {
                sub = centre ? "السعر المرجعي" : (i == 0 ? "−" : "+") + String.format(Locale.US, "%.2f", Math.abs(vals[i] - vals[1]));
            } else {
                sub = centre ? "المختار" : "ريال/جم";
            }
            Paint sp = Sketch.text(pal.inkSoft, 12 * dp, Sketch.hand(getContext()));
            c.drawText(sub, cx, r.bottom - 14 * dp, sp);
        }
    }
}
