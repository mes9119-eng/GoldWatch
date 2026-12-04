package com.assiss.goldwatch;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.util.Locale;

public class GoldWidget extends AppWidgetProvider {
    static final String ACTION_REFRESH = "com.assiss.goldwatch.REFRESH";

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c, m, id));
        PriceJob.schedule(c);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        m.updateAppWidget(id, build(c, m, id)); // re-draw at the new size
    }

    @Override
    public void onEnabled(Context c) {
        PriceJob.schedule(c);
        final Context a = c.getApplicationContext();
        new Thread(() -> Updater.run(a)).start();
    }

    @Override
    public void onReceive(Context c, Intent i) {
        super.onReceive(c, i);
        if (ACTION_REFRESH.equals(i.getAction())) {
            final PendingResult pr = goAsync();
            final Context a = c.getApplicationContext();
            new Thread(() -> {
                Updater.run(a);
                pr.finish();
            }).start();
        }
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, GoldWidget.class));
        if (ids == null) return;
        for (int id : ids) m.updateAppWidget(id, build(c, m, id));
    }

    static RemoteViews build(Context c, AppWidgetManager m, int id) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_gold);
        Bundle o = m.getAppWidgetOptions(id);
        int wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0) wDp = 250;
        if (hDp <= 0) hDp = 100;
        float d = c.getResources().getDisplayMetrics().density;
        int wPx = Math.min((int) (wDp * d), 1000);
        int hPx = Math.min((int) (hDp * d), 600);
        v.setImageViewBitmap(R.id.wImg, WidgetRenderer.render(c, wPx, hPx));

        // tap opens the app (which also refreshes the price)
        PendingIntent openApp = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.wRoot, openApp);
        return v;
    }
}
