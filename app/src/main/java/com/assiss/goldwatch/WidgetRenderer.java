package com.assiss.goldwatch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Locale;

/** Draws the home-screen widget as a pencil sketch on a scrap of paper (or charcoal paper at night). */
final class WidgetRenderer {
    private static final float DW = 330f, DH = 130f; // design canvas

    private WidgetRenderer() {}

    static Bitmap render(Context c, int wPx, int hPx) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(wPx, 10), Math.max(hPx, 10), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        float s = Math.min(wPx / DW, hPx / DH);
        cv.translate((wPx - DW * s) / 2f, (hPx - DH * s) / 2f);
        cv.scale(s, s);
        draw(c, cv);
        return bmp;
    }

    private static void draw(Context c, Canvas cv) {
        Sketch.Pal pal = Sketch.pal(c);
        int alpha = Store.widgetAlpha(c); // paper opacity
        int lineAlpha = Math.max(70, alpha);

        // the paper scrap
        Paint paper = new Paint(Paint.ANTI_ALIAS_FLAG);
        paper.setColor(pal.paper);
        paper.setAlpha(alpha);
        cv.drawRoundRect(new RectF(6, 6, DW - 6, DH - 6), 6, 6, paper);
        Paint ink = Sketch.stroke(pal.ink, 1.1f);
        ink.setAlpha((int) (lineAlpha * 0.8f));
        Sketch.pencil(cv, Sketch.box(8, 8, DW - 8, DH - 8, 1.1f, 501),
                Sketch.box(9, 9.5f, DW - 9.5f, DH - 7.5f, 1.4f, 502), ink, 1f);

        double oz = Store.oz(c);
        int k = Store.karat(c);
        Paint lab = Sketch.text(pal.inkSoft, 11, Sketch.ruqaa(c));
        if (oz <= 0) {
            Paint t = Sketch.text(pal.ink, 15, Sketch.ruqaa(c));
            cv.drawText("افتح التطبيق لتحديث السعر", DW / 2, DH / 2 + 5, t);
            return;
        }

        // header: karat on the right, day change on the left
        lab.setTextAlign(Paint.Align.RIGHT);
        cv.drawText("عيار " + k, DW - 20, 27, lab);
        double open = Store.dayOpen(c);
        if (open > 0) {
            double pct = (oz - open) / open * 100.0;
            boolean up = pct >= 0;
            Paint pt = Sketch.text(up ? pal.up : pal.down, 14, Sketch.handBold(c));
            pt.setTextAlign(Paint.Align.LEFT);
            cv.drawText((up ? "▲ " : "▼ ") + String.format(Locale.US, "%.2f%%", Math.abs(pct)), 20, 28, pt);
        }

        // three circles
        double mg = Store.margin(c);
        String[] labels;
        double[] vals;
        boolean sellHit = false, buyHit = false;
        if (mg > 0) {
            double sell = Store.bankSell(c, oz, k), buy = Store.bankBuy(c, oz, k);
            labels = new String[]{"بيع", "العالمي", "شراء"};
            vals = new double[]{sell, PriceFetcher.gramSar(oz, k), buy};
            sellHit = Store.upper(c) > 0 && sell >= Store.upper(c);
            buyHit = Store.lower(c) > 0 && buy <= Store.lower(c);
        } else {
            int[] o = Store.others(k);
            labels = new String[]{"عيار " + o[0], "عيار " + k, "عيار " + o[1]};
            vals = new double[]{PriceFetcher.gramSar(oz, o[0]), PriceFetcher.gramSar(oz, k), PriceFetcher.gramSar(oz, o[1])};
        }
        float cy = 68, rS = 26, rB = 33;
        float xR = 260, xC = 165, xL = 70;
        Paint circ = Sketch.stroke(pal.ink, 1.1f);
        circ.setAlpha(Math.max(150, lineAlpha));
        Paint gold = Sketch.stroke(pal.gold, 1.9f);
        Sketch.pencil(cv, Sketch.circle(xR, cy, rS, 1f, 511), Sketch.circle(xR - 1, cy - 1, rS - 1.5f, 1.3f, 512), circ, 1f);
        Sketch.pencil(cv, Sketch.circle(xL, cy, rS, 1f, 513), Sketch.circle(xL + 1, cy + 1, rS - 1.5f, 1.3f, 514), circ, 1f);
        Sketch.pencil(cv, Sketch.circle(xC, cy, rB, 1.2f, 515), Sketch.circle(xC + 1, cy + 1, rB - 1.5f, 1.4f, 516), gold, 1f);
        Paint arr = Sketch.stroke(pal.ink, 0.9f);
        arr.setAlpha(Math.max(150, lineAlpha));
        cv.drawPath(Sketch.line(xR - rS - 4, cy, xC + rB + 4, cy, 0.6f, 517), arr);
        cv.drawPath(Sketch.line(xC - rB - 4, cy, xL + rS + 4, cy, 0.6f, 518), arr);

        Paint l2 = Sketch.text(pal.inkSoft, 10, Sketch.ruqaa(c));
        Paint n = Sketch.text(pal.ink, 17, Sketch.handBold(c));
        Paint nB = Sketch.text(pal.ink, 21, Sketch.handBold(c));
        cv.drawText(labels[0] + (sellHit ? " 🔔" : ""), xR, cy - 6, l2);
        cv.drawText(fmt(vals[0]), xR, cy + 13, n);
        cv.drawText(labels[1], xC, cy - 9, l2);
        cv.drawText(fmt(vals[1]), xC, cy + 14, nB);
        cv.drawText(labels[2] + (buyHit ? " 🔔" : ""), xL, cy - 6, l2);
        cv.drawText(fmt(vals[2]), xL, cy + 13, n);

        // alert limits
        double up = Store.upper(c), low = Store.lower(c);
        String alerts;
        if (up > 0 && low > 0) alerts = "بيع ▲ " + fmt0(up) + "   ·   شراء ▼ " + fmt0(low);
        else if (up > 0) alerts = "بيع ▲ " + fmt0(up);
        else if (low > 0) alerts = "شراء ▼ " + fmt0(low);
        else alerts = "بدون تنبيه";
        Paint al = Sketch.text(pal.inkSoft, 11, Sketch.ruqaa(c));
        cv.drawText(alerts, DW / 2, DH - 15, al);
    }

    private static String fmt(double v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private static String fmt0(double v) {
        return v == Math.floor(v) ? String.format(Locale.US, "%.0f", v) : String.format(Locale.US, "%.1f", v);
    }
}
