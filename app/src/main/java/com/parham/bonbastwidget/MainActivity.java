package com.parham.bonbastwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

/** Big-number view of the same prices, plus the widget's settings. */
public class MainActivity extends Activity {

    /** bonbast's own page polls every 30 seconds; do the same while the app is open. */
    private static final long LIVE_INTERVAL_MS = 30_000;
    private static final int[] INTERVALS = {1, 5, 15, 30};
    private static final int[] INTERVAL_IDS = {R.id.interval_1, R.id.interval_5, R.id.interval_15, R.id.interval_30};

    private static final int COLOR_UP = 0xFF34D399;
    private static final int COLOR_DOWN = 0xFFF87171;
    private static final int COLOR_FLAT = 0xFF94A3B8;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PriceStore store;
    private boolean resumed;
    private TextView status;
    private Button refreshButton;

    private final Runnable liveTick = new Runnable() {
        @Override
        public void run() {
            refresh(false);
            handler.postDelayed(this, LIVE_INTERVAL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new PriceStore(this);
        status = findViewById(R.id.status);
        refreshButton = findViewById(R.id.refresh);

        // targetSdk 35 draws edge-to-edge; keep content clear of the status and navigation bars.
        View root = findViewById(R.id.root);
        final int pad = root.getPaddingTop();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(pad + l, pad + t, pad + r, pad + b);
            return insets;
        });

        refreshButton.setOnClickListener(v -> refresh(true));
        findViewById(R.id.add_widget).setOnClickListener(v -> pinWidget());
        findViewById(R.id.source).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://bonbast.com/"))));

        RadioGroup group = findViewById(R.id.interval_group);
        int current = store.intervalMinutes();
        for (int i = 0; i < INTERVALS.length; i++) {
            RadioButton rb = findViewById(INTERVAL_IDS[i]);
            rb.setText(getString(R.string.interval_minutes,
                    Format.maybeDigits(String.valueOf(INTERVALS[i]), true)));
            if (INTERVALS[i] == current) rb.setChecked(true);
        }
        group.setOnCheckedChangeListener((g, checkedId) -> {
            for (int i = 0; i < INTERVAL_IDS.length; i++) {
                if (INTERVAL_IDS[i] == checkedId) {
                    store.setIntervalMinutes(INTERVALS[i]);
                    UpdateScheduler.schedule(this);
                }
            }
        });

        CompoundButton digits = findViewById(R.id.persian_digits);
        digits.setChecked(store.persianDigits());
        digits.setOnCheckedChangeListener((b, on) -> {
            store.setPersianDigits(on);
            render();
            PriceWidgetProvider.renderAll(this);
        });

        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        UpdateScheduler.schedule(this);
        handler.removeCallbacks(liveTick);
        handler.post(liveTick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(liveTick);
    }

    private void refresh(boolean manual) {
        refreshButton.setEnabled(false);
        status.setText(R.string.status_loading);
        status.setTextColor(COLOR_FLAT);
        PriceRepository.refresh(this, manual, error -> {
            if (isFinishing() || isDestroyed()) return;
            refreshButton.setEnabled(true);
            render();
            if (error != null && manual && resumed) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void render() {
        Prices p = store.prices();
        boolean fa = store.persianDigits();
        card(R.id.usd_sell, R.id.usd_buy, R.id.usd_delta, PriceStore.USD,
                p == null ? 0 : p.usdSell, p == null ? 0 : p.usdBuy, fa);
        card(R.id.cad_sell, R.id.cad_buy, R.id.cad_delta, PriceStore.CAD,
                p == null ? 0 : p.cadSell, p == null ? 0 : p.cadBuy, fa);
        card(R.id.gold_sell, 0, R.id.gold_delta, PriceStore.GOLD,
                p == null ? 0 : p.goldGram, 0, fa);

        String error = store.error();
        if (error != null) {
            status.setText("⚠ " + error);
            status.setTextColor(0xFFFBBF24);
        } else if (p == null) {
            status.setText(R.string.status_empty);
            status.setTextColor(COLOR_FLAT);
        } else {
            String clock = Format.maybeDigits(p.updateClock(), fa);
            status.setText(clock.isEmpty() ? getString(R.string.status_source)
                    : getString(R.string.status_updated_long, clock));
            status.setTextColor(COLOR_FLAT);
        }
    }

    private void card(int sellId, int buyId, int deltaId, String key, long sell, long buy, boolean fa) {
        ((TextView) findViewById(sellId)).setText(Format.price(sell, fa));
        if (buyId != 0) {
            ((TextView) findViewById(buyId)).setText(
                    getString(R.string.buy_price, Format.price(buy, fa)));
        }
        TextView delta = findViewById(deltaId);
        int dir = store.direction(key);
        String change = Format.delta(store.delta(key), fa);
        delta.setText(dir == 0 ? "" : (dir > 0 ? "▲ " : "▼ ") + change);
        delta.setTextColor(dir > 0 ? COLOR_UP : dir < 0 ? COLOR_DOWN : COLOR_FLAT);
    }

    private void pinWidget() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (manager != null && manager.isRequestPinAppWidgetSupported()) {
            manager.requestPinAppWidget(new ComponentName(this, PriceWidgetProvider.class), null, null);
        } else {
            Toast.makeText(this, R.string.add_widget_manual, Toast.LENGTH_LONG).show();
        }
    }
}
