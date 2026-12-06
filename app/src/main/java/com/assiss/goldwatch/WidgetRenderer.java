package com.assiss.goldwatch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import java.util.Locale;

/** Draws the home-screen widget as a clean rounded card with three price columns. */
final class WidgetRenderer {
    private static final float DW = 330f, DH = 120f; // design canvas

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
        int alpha = Store.widgetAlpha(c);

        RectF card = new RectF(2, 2, DW - 2, DH - 2);
        Paint bg = Sketch.fill(pal.paper);
        bg.setAlpha(alpha);
        cv.drawRoundRect(card, 24, 24, bg);
        Paint br = Sketch.stroke(pal.border, 1.2f);
        br.setAlpha(Math.max(60, alpha));
        cv.drawRoundRect(card, 24, 24, br);

        double oz = Store.oz(c);
        int k = Store.karat(c);
        if (oz <= 0) {
            Paint t = Sketch.text(pal.ink, 15, Sketch.ruqaa(c));
            cv.drawText("افتح التطبيق لتحديث السعر", DW / 2, DH / 2 + 5, t);
            return;
        }

        Paint head = Sketch.text(pal.inkSoft, 12, Sketch.ruqaa(c));
        head.setTextAlign(Paint.Align.RIGHT);
        cv.drawText("ذهب " + k + " · ريال/جم", DW - 20, 28, head);
        double open = Store.dayOpen(c);
        if (open > 0) {
            double pct = (oz - open) / open * 100.0;
            boolean up = pct >= 0;
            Paint pt = Sketch.text(up ? pal.up : pal.down, 12, Sketch.handBold(c));
            String s = (up ? "▲ " : "▼ ") + String.format(Locale.US, "%.2f%%", Math.abs(pct));
            float w = pt.measureText(s) + 20;
            Sketch.chip(cv, s, 20 + w / 2, 24, pt, up ? pal.upBg : pal.downBg, 10, 20);
        }

        double mg = Store.margin(c);
        String[] labels;
        double[] vals;
        int[] colors;
        boolean sellHit = false, buyHit = false;
        if (mg > 0) {
            double sell = Store.bankSell(c, oz, k), buy = Store.bankBuy(c, oz, k);
            labels = new String[]{"بيع", "العالمي", "شراء"};
            vals = new double[]{sell, PriceFetcher.gramSar(oz, k), buy};
            colors = new int[]{pal.down, pal.goldInk, pal.up};
            sellHit = Store.upper(c) > 0 && sell >= Store.upper(c);
            buyHit = Store.lower(c) > 0 && buy <= Store.lower(c);
        } else {
            int[] o = Store.others(k);
            labels = new String[]{"عيار " + o[0], "عيار " + k, "عيار " + o[1]};
            vals = new double[]{PriceFetcher.gramSar(oz, o[0]), PriceFetcher.gramSar(oz, k), PriceFetcher.gramSar(oz, o[1])};
            colors = new int[]{pal.ink, pal.goldInk, pal.ink};
        }

        float[] xs = {270, 165, 60};
        Paint lab = Sketch.text(pal.inkSoft, 12, Sketch.ruqaa(c));
        for (int i = 0; i < 3; i++) {
            String l = labels[i] + ((i == 0 && sellHit) || (i == 2 && buyHit) ? " ●" : "");
            cv.drawText(l, xs[i], 56, lab);
            Paint n = Sketch.text(colors[i], i == 1 ? 26 : 22, Sketch.handBold(c));
            cv.drawText(String.format(Locale.US, "%.1f", vals[i]), xs[i], 84, n);
        }
        Paint sep = Sketch.stroke(pal.border, 1.2f);
        cv.drawLine(112, 46, 112, 90, sep);
        cv.drawLine(218, 46, 218, 90, sep);

        double up = Store.upper(c), low = Store.lower(c);
        String alerts;
        if (up > 0 && low > 0) alerts = "تنبيه بيع ▲ " + fmt0(up) + "   ·   شراء ▼ " + fmt0(low);
        else if (up > 0) alerts = "تنبيه بيع ▲ " + fmt0(up);
        else if (low > 0) alerts = "تنبيه شراء ▼ " + fmt0(low);
        else alerts = "بدون تنبيه";
        Paint al = Sketch.text(pal.inkSoft, 12, Sketch.ruqaa(c));
        cv.drawText(alerts, DW / 2, DH - 12, al);
    }

    private static String fmt0(double v) {
        return v == Math.floor(v) ? String.format(Locale.US, "%.0f", v) : String.format(Locale.US, "%.1f", v);
    }
}
