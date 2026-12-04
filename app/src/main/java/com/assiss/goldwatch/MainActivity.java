package com.assiss.goldwatch;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView pMain, pA, pB, lMain, lA, lB, change, time, alertStatus;
    private EditText up, low;
    private RadioGroup karats;
    private Button refreshBtn;
    private final Handler h = new Handler(Looper.getMainLooper());
    private Sketch.Pal pal;
    private GaugeView gauge;
    private OrbsView orbs;
    private ProfitRingView ring;
    private double dayLowOz = 0, dayHighOz = 0;

    /** Gives every tagged view its pencil-drawn background. */
    private void sketchify(View v) {
        Object tag = v.getTag();
        if (tag instanceof String) {
            int kind = -1;
            switch ((String) tag) {
                case "card": kind = SketchDrawable.CARD; break;
                case "btn": kind = SketchDrawable.BUTTON; break;
                case "ghost": kind = SketchDrawable.GHOST; break;
                case "input": kind = SketchDrawable.INPUT; break;
                case "tab": kind = SketchDrawable.TAB; break;
                case "badge": kind = SketchDrawable.BADGE; break;
                case "underline": kind = SketchDrawable.UNDERLINE; break;
            }
            if (kind >= 0) {
                long seed = (v.getId() != View.NO_ID ? v.getId() : System.identityHashCode(v)) & 0xFFFF;
                v.setBackground(new SketchDrawable(this, kind, seed));
            }
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) sketchify(g.getChildAt(i));
        }
    }
    private ChartView chart;
    private TextView chartInfo;
    private int chartRange = ChartData.DAY;
    private int chartReq = 0;
    private long pfDate = 0; // 0 = today

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        getWindow().setBackgroundDrawable(new SketchDrawable(this, SketchDrawable.PAPER, 5));
        sketchify(findViewById(R.id.root));
        pal = Sketch.pal(this);
        gauge = findViewById(R.id.gauge);
        orbs = findViewById(R.id.orbs);
        ring = findViewById(R.id.ring);
        pMain = findViewById(R.id.pMain);
        pA = findViewById(R.id.pA);
        pB = findViewById(R.id.pB);
        lMain = findViewById(R.id.lMain);
        lA = findViewById(R.id.lA);
        lB = findViewById(R.id.lB);
        change = findViewById(R.id.change);
        time = findViewById(R.id.time);
        alertStatus = findViewById(R.id.alertStatus);
        up = findViewById(R.id.up);
        low = findViewById(R.id.low);
        karats = findViewById(R.id.karats);
        refreshBtn = findViewById(R.id.refresh);

        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Notifier.ensureChannel(this);
        PriceJob.schedule(this);

        // load saved alert
        int k = Store.karat(this);
        karats.check(k == 24 ? R.id.k24 : (k == 18 ? R.id.k18 : R.id.k21));
        if (Store.upper(this) > 0) up.setText(Updater.fmt(Store.upper(this)));
        if (Store.lower(this) > 0) low.setText(Updater.fmt(Store.lower(this)));

        karats.setOnCheckedChangeListener((g, id) -> {
            int nk = selectedKarat();
            if (nk != Store.karat(this)) {
                Store.saveAlerts(this, nk, Store.upper(this), Store.lower(this));
                render();
                renderAlert();
                GoldWidget.updateAll(this);
                loadChart();
            }
        });
        refreshBtn.setOnClickListener(v -> refresh());
        findViewById(R.id.save).setOnClickListener(v -> saveAlert());
        findViewById(R.id.clear).setOnClickListener(v -> {
            up.setText("");
            low.setText("");
            Store.saveAlerts(this, selectedKarat(), 0, 0);
            renderAlert();
            GoldWidget.updateAll(this);
            toast("تم إلغاء التنبيهات");
        });
        findViewById(R.id.testAlert).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                toast("وافق على الإشعارات أولاً، وبعدها اضغط الزر مرة ثانية");
                return;
            }
            double curOz = Store.oz(this);
            int curK = Store.karat(this);
            String price = curOz > 0 ? Updater.fmt(Store.gram(this, curOz, curK)) + " ريال" : "--";
            Notifier.show(this, 3, "🔔 تنبيه تجريبي",
                    "هذا شكل وصوت تنبيه مراقب الذهب. سعر عيار " + curK + " الآن " + price);
        });
        final EditText marginIn = findViewById(R.id.margin);
        final RadioGroup modeGroup = findViewById(R.id.marginMode);
        if (Store.margin(this) > 0) marginIn.setText(Updater.fmt(Store.margin(this)));
        modeGroup.check(Store.sellMode(this) ? R.id.modeSell : R.id.modeBuy);
        findViewById(R.id.saveMargin).setOnClickListener(v -> {
            double m = parse(marginIn.getText().toString());
            if (m < 0 || m > 20) {
                toast("اكتب نسبة بين 0 و 20");
                return;
            }
            Store.setMargin(this, m, modeGroup.getCheckedRadioButtonId() != R.id.modeBuy);
            render();
            renderAlert();
            GoldWidget.updateAll(this);
            loadChart();
            toast(m > 0 ? "تم الحفظ ✔" : "رجعنا للسعر العالمي");
        });
        // ---- portfolio ----
        final Button pfDateBtn = findViewById(R.id.pfDate);
        pfDateBtn.setOnClickListener(v -> {
            java.util.Calendar cal = java.util.Calendar.getInstance();
            if (pfDate > 0) cal.setTimeInMillis(pfDate);
            new android.app.DatePickerDialog(this, (dp, y, m, d) -> {
                java.util.Calendar pick = java.util.Calendar.getInstance();
                pick.set(y, m, d, 12, 0, 0);
                pfDate = pick.getTimeInMillis();
                pfDateBtn.setText("📅 " + String.format(Locale.US, "%02d/%02d/%d", d, m + 1, y));
            }, cal.get(java.util.Calendar.YEAR), cal.get(java.util.Calendar.MONTH),
                    cal.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });
        findViewById(R.id.pfAdd).setOnClickListener(v -> {
            EditText gIn = findViewById(R.id.pfGrams), pIn = findViewById(R.id.pfPrice);
            double g = parse(gIn.getText().toString());
            double p = parse(pIn.getText().toString());
            if (g <= 0 || p <= 0) {
                toast("اكتب الجرامات وسعر الجرام");
                return;
            }
            Portfolio.add(this, pfDate > 0 ? pfDate : System.currentTimeMillis(), g, p);
            gIn.setText("");
            pIn.setText("");
            pfDate = 0;
            pfDateBtn.setText("📅 اليوم");
            renderPortfolio();
            toast("تمت الإضافة ✔");
        });

        final TextView alphaValue = findViewById(R.id.alphaValue);
        final android.widget.SeekBar alphaBar = findViewById(R.id.alphaBar);
        // progress = transparency % (0 = opaque, 100 = fully transparent)
        int transp = Math.round((255 - Store.widgetAlpha(this)) * 100f / 255f);
        alphaBar.setProgress(transp);
        alphaValue.setText(transp + "%");
        alphaBar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar sb, int progress, boolean fromUser) {
                alphaValue.setText(progress + "%");
                if (fromUser) {
                    Store.setWidgetAlpha(MainActivity.this, Math.round(255 - progress * 255f / 100f));
                    GoldWidget.updateAll(MainActivity.this);
                }
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar sb) {}

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar sb) {}
        });
        findViewById(R.id.addWidget).setOnClickListener(v -> pinWidget());
        findViewById(R.id.battery).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) {
                toast("افتح إعدادات البطارية يدوياً");
            }
        });

        String dedication = getString(R.string.dedication);
        if (!dedication.isEmpty()) {
            findViewById(R.id.dedication).setVisibility(View.VISIBLE);
            ((TextView) findViewById(R.id.dedicationName)).setText(dedication);
        }

        try {
            String ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            ((TextView) findViewById(R.id.version)).setText("مراقب الذهب • الإصدار " + ver);
        } catch (Exception ignored) {
        }

        chart = findViewById(R.id.chart);
        chartInfo = findViewById(R.id.chartInfo);
        final int[] tabIds = {R.id.tDay, R.id.tWeek, R.id.tMonth, R.id.tYear};
        for (int i = 0; i < tabIds.length; i++) {
            final int range = i;
            findViewById(tabIds[i]).setOnClickListener(v -> {
                for (int id : tabIds) findViewById(id).setSelected(false);
                v.setSelected(true);
                chartRange = range;
                loadChart();
            });
        }
        findViewById(R.id.tDay).setSelected(true);

        render();
        renderAlert();
        refresh();
    }

    private int selectedKarat() {
        int id = karats.getCheckedRadioButtonId();
        return id == R.id.k24 ? 24 : (id == R.id.k18 ? 18 : 21);
    }

    private void refresh() {
        refreshBtn.setEnabled(false);
        refreshBtn.setText("جاري التحديث...");
        new Thread(() -> {
            boolean ok = Updater.run(getApplicationContext());
            h.post(() -> {
                refreshBtn.setEnabled(true);
                refreshBtn.setText("تحديث الآن");
                render();
                loadChart();
                if (!ok) toast("تعذر جلب السعر، تأكد من الاتصال بالإنترنت");
            });
        }).start();
    }

    private void render() {
        renderPortfolio();
        double oz = Store.oz(this);
        if (oz <= 0) return;
        int k = Store.karat(this);
        int[] o = Store.others(k);
        double mg = Store.margin(this);
        boolean sellMode = Store.sellMode(this);

        // day range (world, USD/oz) from our own readings, widened by the day chart when loaded
        double lo = oz, hi = oz;
        long from = System.currentTimeMillis() - 24 * 3600 * 1000L;
        for (double[] r : Store.log(this)) {
            if (r[0] < from) continue;
            lo = Math.min(lo, r[1]);
            hi = Math.max(hi, r[1]);
        }
        if (dayLowOz > 0) lo = Math.min(lo, dayLowOz);
        if (dayHighOz > 0) hi = Math.max(hi, dayHighOz);
        double factor = Store.gram(this, oz, k) / oz; // converts USD/oz to the dial's SAR/gram basis
        double target = mg > 0 && !sellMode ? Store.lower(this) : Store.upper(this);
        gauge.setData(Store.gram(this, oz, k), lo * factor, hi * factor, target,
                Store.basisLabel(this) + " · عيار " + k);

        double open = Store.dayOpen(this);
        double dayPct = open > 0 ? (oz - open) / open * 100.0 : Double.NaN;
        if (mg > 0) {
            orbs.setData(new String[]{"بيع للبنك", "العالمي", "شراء"},
                    new double[]{Store.bankSell(this, oz, k), PriceFetcher.gramSar(oz, k), Store.bankBuy(this, oz, k)},
                    true, dayPct);
        } else {
            orbs.setData(new String[]{"عيار " + o[0], "عيار " + k, "عيار " + o[1]},
                    new double[]{PriceFetcher.gramSar(oz, o[0]), PriceFetcher.gramSar(oz, k), PriceFetcher.gramSar(oz, o[1])},
                    false, dayPct);
        }

        pMain.setText(Updater.fmt(Store.gram(this, oz, k)));
        lA.setText("عيار " + o[0]);
        pA.setText(Updater.fmt(Store.gram(this, oz, o[0])));
        lB.setText("عيار " + o[1]);
        pB.setText(Updater.fmt(Store.gram(this, oz, o[1])));
        String t = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(Store.time(this)));
        String marginTxt = mg <= 0 ? "" : "  ·  فرق البنك " + Updater.fmt(mg) + "%";
        time.setText("الأونصة " + String.format(Locale.US, "%.0f", oz) + "$  ·  " + t + marginTxt);
    }

    private static String money(double v) {
        return String.format(Locale.US, "%,.2f", v);
    }

    private void renderPortfolio() {
        java.util.List<Portfolio.Buy> list = Portfolio.all(this);
        android.widget.LinearLayout box = findViewById(R.id.pfList);
        box.removeAllViews();
        View summary = findViewById(R.id.pfSummary);
        if (list.isEmpty()) {
            summary.setVisibility(View.GONE);
            return;
        }
        double oz = Store.oz(this);
        double sellNow = oz > 0 ? (Store.margin(this) > 0 ? Store.bankSell(this, oz, 24)
                : PriceFetcher.gramSar(oz, 24)) : 0;
        double grams = Portfolio.totalGrams(list);
        double cost = Portfolio.totalCost(list);
        double avg = cost / grams;

        summary.setVisibility(View.VISIBLE);
        TextView dt = findViewById(R.id.pfDetails);
        if (sellNow > 0) {
            double value = grams * sellNow;
            double pl = value - cost;
            ring.setData(pl, pl / cost * 100, grams, avg, Store.upper(this), sellNow);
            dt.setText("دفعت " + money(cost) + " ريال  ·  قيمتها الحين " + money(value) + " ريال"
                    + "\nتبدأ تربح إذا سعر البيع فوق " + money(avg));
        } else {
            dt.setText("حدّث السعر أولاً");
        }

        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("dd/MM/yyyy", Locale.US);
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            Portfolio.Buy b = list.get(i);
            android.widget.LinearLayout row = new android.widget.LinearLayout(this);
            row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            int pad = (int) (8 * getResources().getDisplayMetrics().density);
            row.setPadding(0, pad, 0, pad);

            TextView info = new TextView(this);
            info.setLayoutParams(new android.widget.LinearLayout.LayoutParams(0,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            info.setTextColor(pal.ink);
            info.setTextSize(14);
            info.setTypeface(Sketch.ruqaa(this));
            info.setText(f.format(new java.util.Date(b.date)) + "\n" + money(b.grams) + " جرام × "
                    + money(b.price) + " = " + money(b.cost()) + " ريال");
            row.addView(info);

            if (sellNow > 0) {
                double pl = b.grams * (sellNow - b.price);
                TextView plv = new TextView(this);
                plv.setTextSize(19);
                plv.setTypeface(Sketch.handBold(this));
                plv.setText((pl >= 0 ? "+" : "") + money(pl));
                plv.setTextColor(pl >= 0 ? pal.up : pal.down);
                plv.setPadding(pad, 0, pad, 0);
                row.addView(plv);
            }

            TextView del = new TextView(this);
            del.setText("✕");
            del.setTextSize(16);
            del.setTextColor(pal.inkSoft);
            del.setPadding(pad, 0, pad, 0);
            del.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setMessage("حذف هذي العملية؟")
                    .setPositiveButton("حذف", (d, w) -> {
                        Portfolio.remove(this, idx);
                        renderPortfolio();
                    })
                    .setNegativeButton("إلغاء", null)
                    .show());
            row.addView(del);

            View line = new View(this);
            line.setBackground(new SketchDrawable(this, SketchDrawable.INPUT, 300 + i));
            box.addView(row);
            box.addView(line, new android.widget.LinearLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT, pad));
        }
    }

    private void loadChart() {
        final int req = ++chartReq;
        final int range = chartRange;
        final int k = Store.karat(this);
        final double live = Store.oz(this);
        chart.setEmpty("جاري التحميل...");
        chartInfo.setText("");
        new Thread(() -> {
            try {
                ChartData.Series s = ChartData.load(getApplicationContext(), range, live);
                final long[] t = s.t;
                final android.content.Context ac = getApplicationContext();
                final boolean bank = Store.margin(ac) > 0;
                final double[] g = new double[s.size()];
                final double[] gb = bank ? new double[s.size()] : null;
                for (int i = 0; i < g.length; i++) {
                    if (bank) {
                        g[i] = Store.bankSell(ac, s.oz[i], k);
                        gb[i] = Store.bankBuy(ac, s.oz[i], k);
                    } else {
                        g[i] = PriceFetcher.gramSar(s.oz[i], k);
                    }
                }
                h.post(() -> {
                    if (req != chartReq) return;
                    if (g.length < 2) {
                        chart.setEmpty("لا توجد بيانات كافية لهذه الفترة");
                        return;
                    }
                    chart.setData(t, g, gb, range == ChartData.DAY);
                    double diff = g[g.length - 1] - g[0];
                    double pct = diff / g[0] * 100;
                    String arrow = diff >= 0 ? "▲" : "▼";
                    String sign = diff >= 0 ? "+" : "";
                    String txt = arrow + " " + sign + String.format(Locale.US, "%.2f", pct) + "%  •  عيار " + k;
                    if (gb != null) {
                        double db = gb[gb.length - 1] - gb[0];
                        txt += "\n● بيع: " + Updater.fmt(g[g.length - 1]) + "  (" + sign + Updater.fmt(diff) + ")"
                                + "\n● شراء: " + Updater.fmt(gb[gb.length - 1]) + "  (" + (db >= 0 ? "+" : "")
                                + Updater.fmt(db) + ")";
                    } else {
                        txt += "  •  " + sign + Updater.fmt(diff) + " ريال  •  السعر العالمي";
                    }
                    chartInfo.setText(txt);
                    chartInfo.setTextColor(diff >= 0 ? pal.up : pal.down);
                    if (range == ChartData.DAY && s.size() > 1) { // widen the dial to the real day range
                        double mn = Double.MAX_VALUE, mx = 0;
                        for (double v : s.oz) { mn = Math.min(mn, v); mx = Math.max(mx, v); }
                        if (Math.abs(mn - dayLowOz) > 0.01 || Math.abs(mx - dayHighOz) > 0.01) {
                            dayLowOz = mn;
                            dayHighOz = mx;
                            render();
                        }
                    }
                });
            } catch (Exception e) {
                h.post(() -> {
                    if (req == chartReq) chart.setEmpty("تعذر تحميل الرسم، تأكد من الإنترنت");
                });
            }
        }).start();
    }

    private void renderAlert() {
        double u = Store.upper(this), l = Store.lower(this);
        if (u <= 0 && l <= 0) {
            alertStatus.setText("لا يوجد تنبيه مفعّل");
            return;
        }
        boolean bank = Store.margin(this) > 0;
        StringBuilder sb = new StringBuilder("مفعّل على عيار " + Store.karat(this) + ":");
        if (u > 0) sb.append("\n▲ بيع: إذا ").append(bank ? "سعر البيع للبنك" : "السعر")
                .append(" ارتفع فوق ").append(Updater.fmt(u)).append(" ريال");
        if (l > 0) sb.append("\n▼ شراء: إذا ").append(bank ? "سعر الشراء من البنك" : "السعر")
                .append(" نزل تحت ").append(Updater.fmt(l)).append(" ريال");
        alertStatus.setText(sb.toString());
    }

    private void saveAlert() {
        double u = parse(up.getText().toString());
        double l = parse(low.getText().toString());
        if (u < 0 || l < 0) {
            toast("اكتب الرقم بشكل صحيح");
            return;
        }
        if (u > 0 && l > 0 && l >= u) {
            toast("حد النزول لازم يكون أقل من حد الارتفاع");
            return;
        }
        Store.saveAlerts(this, selectedKarat(), u, l);
        renderAlert();
        render();
        GoldWidget.updateAll(this);
        toast("تم حفظ التنبيه ✔");
        final double oz = Store.oz(this);
        new Thread(() -> Updater.checkAlerts(getApplicationContext(), oz)).start();
    }

    /** Accepts Arabic-Indic digits too. Returns 0 for empty, -1 for invalid. */
    private static double parse(String s) {
        s = s.trim();
        if (s.isEmpty()) return 0;
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch >= '٠' && ch <= '٩') sb.append((char) ('0' + (ch - '٠')));
            else if (ch >= '۰' && ch <= '۹') sb.append((char) ('0' + (ch - '۰')));
            else if (ch == '٫' || ch == ',') sb.append('.');
            else sb.append(ch);
        }
        try {
            double v = Double.parseDouble(sb.toString());
            return v >= 0 ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void pinWidget() {
        AppWidgetManager m = getSystemService(AppWidgetManager.class);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            m.requestPinAppWidget(new ComponentName(this, GoldWidget.class), null, null);
        } else {
            toast("اضغط مطولاً على الشاشة الرئيسية ← الأدوات (Widgets) ← مراقب الذهب");
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
