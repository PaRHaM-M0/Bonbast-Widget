package com.parham.bonbastwidget;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Big-number view of the selected prices, plus all settings of the widget. */
public class MainActivity extends Activity {

    /** bonbast's own page polls every 30 seconds; do the same while the app is open. */
    private static final long LIVE_INTERVAL_MS = 30_000;

    private static final int[] TEXT_SIZE_LABELS = {R.string.text_size_0, R.string.text_size_1,
            R.string.text_size_2, R.string.text_size_3, R.string.text_size_4};
    private static final int[] INTERVAL_LABELS = {R.string.interval_15, R.string.interval_30,
            R.string.interval_60, R.string.interval_120, R.string.interval_240,
            R.string.interval_720, R.string.interval_1440};
    private static final int[] LANGUAGE_LABELS = {R.string.lang_fa, R.string.lang_en, R.string.lang_system};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Settings settings;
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

    /** The whole screen (strings, RTL/LTR) uses the in-app language. */
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        settings = new Settings(this);
        store = new PriceStore(this);
        status = findViewById(R.id.status);
        refreshButton = findViewById(R.id.refresh);
        applyInsets(findViewById(R.id.root));

        refreshButton.setOnClickListener(v -> refresh(true));
        findViewById(R.id.add_widget).setOnClickListener(v -> pinWidget());
        findViewById(R.id.source).setOnClickListener(v ->
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://bonbast.com/"))));
        findViewById(R.id.set_items).setOnClickListener(v -> chooseItems());
        findViewById(R.id.choose_items).setOnClickListener(v -> chooseItems());
        findViewById(R.id.set_language).setOnClickListener(v -> chooseLanguage());
        findViewById(R.id.set_text_size).setOnClickListener(v -> chooseTextSize());
        findViewById(R.id.set_interval).setOnClickListener(v -> chooseInterval());

        CompoundButton digits = findViewById(R.id.persian_digits);
        // The setting is the source of truth: don't let recreate() restore a stale checked state
        // (that would fire the listener and undo the digit change that comes with a new language).
        digits.setSaveEnabled(false);
        digits.setChecked(settings.persianDigits());
        digits.setOnCheckedChangeListener((b, on) -> {
            settings.setPersianDigits(on);
            render();
            PriceWidgetProvider.renderAll(this);
        });

        ((TextView) findViewById(R.id.version)).setText(getString(R.string.version, BuildConfig.VERSION_NAME));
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

    /** targetSdk 35 draws edge-to-edge; keep content clear of the status and navigation bars. */
    private static void applyInsets(View root) {
        final int pad = root.getPaddingTop();
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                l = bars.left;
                t = bars.top;
                r = bars.right;
                b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(pad + l, pad + t, pad + r, pad + b);
            return insets;
        });
    }

    // ------------------------------------------------------------------ prices

    private void refresh(boolean manual) {
        refreshButton.setEnabled(false);
        status.setText(R.string.status_loading);
        status.setTextColor(WidgetRenderer.COLOR_FLAT);
        PriceRepository.refresh(this, manual ? PriceRepository.Mode.MANUAL : PriceRepository.Mode.LIVE,
                error -> {
                    if (isFinishing() || isDestroyed()) return;
                    refreshButton.setEnabled(true);
                    render();
                    if (error != null && manual && resumed) {
                        Toast.makeText(this, PriceStore.errorText(this, error, false), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void render() {
        renderCards();
        renderSettings();
    }

    private boolean persian() {
        return Lang.isPersian(this);
    }

    private void renderCards() {
        Prices p = store.prices();
        boolean digits = settings.persianDigits();
        boolean fa = persian();
        ViewGroup cards = findViewById(R.id.cards);
        cards.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        for (Catalog.Item item : settings.items()) {
            View card = inflater.inflate(R.layout.item_price_card, cards, false);
            ((TextView) card.findViewById(R.id.card_flag)).setText(WidgetRenderer.flag(item.flag));
            ((TextView) card.findViewById(R.id.card_name)).setText(item.name(fa));
            ((TextView) card.findViewById(R.id.card_sell)).setText(
                    Format.money(p == null ? 0 : p.sell(item), item.unit, digits));
            ((TextView) card.findViewById(R.id.card_unit)).setText(
                    item.unit == Catalog.Unit.USD ? R.string.dollar_unit : R.string.toman);
            TextView buy = card.findViewById(R.id.card_buy);
            buy.setText(item.hasBuyPrice()
                    ? getString(R.string.buy_price, Format.money(p == null ? 0 : p.buy(item), item.unit, digits))
                    : "");
            TextView delta = card.findViewById(R.id.card_delta);
            int dir = store.direction(item);
            String change = Format.delta(store.change(item), item.unit, digits);
            delta.setText(dir == 0 ? "" : (dir > 0 ? "▲ " : "▼ ") + change);
            delta.setTextColor(dir > 0 ? WidgetRenderer.COLOR_UP
                    : dir < 0 ? WidgetRenderer.COLOR_DOWN : WidgetRenderer.COLOR_FLAT);
            cards.addView(card);
        }

        String error = store.error();
        if (error != null) {
            status.setText("⚠ " + PriceStore.errorText(this, error, false));
            status.setTextColor(WidgetRenderer.COLOR_ERROR);
        } else if (p == null) {
            status.setText(R.string.status_empty);
            status.setTextColor(WidgetRenderer.COLOR_FLAT);
        } else {
            String clock = Format.maybeDigits(p.updateClock(), digits);
            status.setText(clock.isEmpty() ? getString(R.string.status_source)
                    : getString(R.string.status_updated_long, clock));
            status.setTextColor(WidgetRenderer.COLOR_FLAT);
        }
    }

    // ------------------------------------------------------------------ settings

    private void renderSettings() {
        boolean digits = settings.persianDigits();
        List<String> ids = settings.itemIds();
        setValue(R.id.set_items_value, getString(R.string.items_count,
                Format.maybeDigits(String.valueOf(ids.size()), digits),
                Format.maybeDigits(String.valueOf(Settings.MAX_ITEMS), digits)));
        setValue(R.id.set_language_value, getString(LANGUAGE_LABELS[indexOf(Settings.LANGUAGES, settings.language())]));
        setValue(R.id.set_text_size_value, getString(TEXT_SIZE_LABELS[settings.textScaleIndex()]));
        setValue(R.id.set_interval_value, getString(INTERVAL_LABELS[indexOf(Settings.INTERVALS, settings.intervalMinutes())]));

        ViewGroup list = findViewById(R.id.selected_items);
        list.removeAllViews();
        LayoutInflater inflater = getLayoutInflater();
        boolean fa = persian();
        for (int i = 0; i < ids.size(); i++) {
            Catalog.Item item = Catalog.get(ids.get(i));
            View row = inflater.inflate(R.layout.item_selected, list, false);
            ((TextView) row.findViewById(R.id.sel_position)).setText(Format.maybeDigits(String.valueOf(i + 1), digits));
            ((TextView) row.findViewById(R.id.sel_flag)).setText(WidgetRenderer.flag(item.flag));
            ((TextView) row.findViewById(R.id.sel_name)).setText(item.name(fa));
            final int index = i;
            enable(row.findViewById(R.id.sel_up), i > 0, v -> move(index, index - 1));
            enable(row.findViewById(R.id.sel_down), i < ids.size() - 1, v -> move(index, index + 1));
            enable(row.findViewById(R.id.sel_remove), ids.size() > 1, v -> remove(index));
            list.addView(row);
        }
    }

    private void setValue(int id, String text) {
        ((TextView) findViewById(id)).setText(text);
    }

    private static void enable(View view, boolean enabled, View.OnClickListener listener) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.25f);
        view.setOnClickListener(enabled ? listener : null);
    }

    private void move(int from, int to) {
        List<String> ids = new ArrayList<>(settings.itemIds());
        if (from < 0 || to < 0 || from >= ids.size() || to >= ids.size()) return;
        ids.add(to, ids.remove(from));
        saveItems(ids);
    }

    private void remove(int index) {
        List<String> ids = new ArrayList<>(settings.itemIds());
        if (ids.size() <= 1) {
            Toast.makeText(this, R.string.items_min, Toast.LENGTH_SHORT).show();
            return;
        }
        ids.remove(index);
        saveItems(ids);
    }

    private void saveItems(List<String> ids) {
        settings.setItemIds(ids);
        render();
        PriceWidgetProvider.renderAll(this);
        // Prices saved by version 1 only contain USD, CAD and gold: fetch once if something is missing.
        Prices p = store.prices();
        for (Catalog.Item item : settings.items()) {
            if (p == null || !p.has(item)) {
                refresh(false);
                break;
            }
        }
    }

    /** Multi-choice list of everything bonbast publishes, limited to {@link Settings#MAX_ITEMS}. */
    private void chooseItems() {
        final List<Catalog.Item> all = Catalog.all();
        final List<String> current = settings.itemIds();
        final boolean fa = persian();
        final boolean digits = settings.persianDigits();
        CharSequence[] labels = new CharSequence[all.size()];
        final boolean[] checked = new boolean[all.size()];
        for (int i = 0; i < all.size(); i++) {
            Catalog.Item item = all.get(i);
            String code = item.kind == Catalog.Kind.CURRENCY ? "  (" + item.code + ")" : "";
            labels[i] = WidgetRenderer.flag(item.flag) + "  " + item.name(fa) + code;
            checked[i] = current.contains(item.id);
        }
        final String max = Format.maybeDigits(String.valueOf(Settings.MAX_ITEMS), digits);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(chooserTitle(checked, max, digits))
                .setMultiChoiceItems(labels, checked, null)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.done, (d, w) -> {
                    List<String> ids = new ArrayList<>();
                    for (String id : current) { // keep the user's order…
                        int i = indexOfItem(all, id);
                        if (i >= 0 && checked[i]) ids.add(id);
                    }
                    for (int i = 0; i < all.size(); i++) { // …and append new choices
                        if (checked[i] && !ids.contains(all.get(i).id)) ids.add(all.get(i).id);
                    }
                    if (ids.isEmpty()) {
                        Toast.makeText(this, R.string.items_min, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    saveItems(ids);
                })
                .create();
        // The listener is set after create() so it can reach the dialog's list and title.
        dialog.setOnShowListener(d -> dialog.getListView().setOnItemClickListener((parent, view, which, id) -> {
            boolean on = dialog.getListView().isItemChecked(which);
            if (on && count(checked) >= Settings.MAX_ITEMS) {
                dialog.getListView().setItemChecked(which, false);
                Toast.makeText(this, getString(R.string.items_limit, max), Toast.LENGTH_SHORT).show();
                return;
            }
            checked[which] = on;
            dialog.setTitle(chooserTitle(checked, max, digits));
        }));
        dialog.show();
    }

    private String chooserTitle(boolean[] checked, String max, boolean digits) {
        return getString(R.string.items_choose_title, max) + "  ("
                + Format.maybeDigits(String.valueOf(count(checked)), digits) + "/" + max + ")";
    }

    private static int count(boolean[] values) {
        int n = 0;
        for (boolean v : values) if (v) n++;
        return n;
    }

    private static int indexOfItem(List<Catalog.Item> items, String id) {
        for (int i = 0; i < items.size(); i++) if (items.get(i).id.equals(id)) return i;
        return -1;
    }

    private void chooseLanguage() {
        int current = indexOf(Settings.LANGUAGES, settings.language());
        singleChoice(R.string.settings_language, LANGUAGE_LABELS, current, which -> {
            String language = Settings.LANGUAGES[which];
            if (language.equals(settings.language())) return;
            settings.setLanguage(language);
            // Digits follow the language; the switch below can still override it.
            settings.setPersianDigits(Lang.resolvesToPersian(language));
            PriceWidgetProvider.renderAll(this);
            recreate();
        });
    }

    private void chooseTextSize() {
        singleChoice(R.string.settings_text_size, TEXT_SIZE_LABELS, settings.textScaleIndex(), which -> {
            settings.setTextScaleIndex(which);
            renderSettings();
            PriceWidgetProvider.renderAll(this);
        });
    }

    private void chooseInterval() {
        int current = indexOf(Settings.INTERVALS, settings.intervalMinutes());
        singleChoice(R.string.settings_interval, INTERVAL_LABELS, current, which -> {
            settings.setIntervalMinutes(Settings.INTERVALS[which]);
            renderSettings();
            UpdateScheduler.schedule(this);
        });
    }

    private interface Choice {
        void onChoice(int which);
    }

    private void singleChoice(int title, int[] labels, int checked, Choice choice) {
        CharSequence[] items = new CharSequence[labels.length];
        for (int i = 0; i < labels.length; i++) items[i] = getString(labels[i]);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(items, checked, (dialog, which) -> {
                    dialog.dismiss();
                    choice.onChoice(which);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private static int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return 0;
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
        return 0;
    }

    // ------------------------------------------------------------------ widget

    private void pinWidget() {
        AppWidgetManager manager = getSystemService(AppWidgetManager.class);
        if (manager != null && manager.isRequestPinAppWidgetSupported()) {
            manager.requestPinAppWidget(new ComponentName(this, PriceWidgetProvider.class), null, null);
        } else {
            Toast.makeText(this, R.string.add_widget_manual, Toast.LENGTH_LONG).show();
        }
    }
}
