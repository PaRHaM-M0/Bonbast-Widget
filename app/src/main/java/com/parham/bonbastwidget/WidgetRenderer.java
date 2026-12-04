package com.parham.bonbastwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the widget's RemoteViews for any size.
 *
 * <p><b>Resizing.</b> On Android 12+ the widget hands the launcher a map of layouts for many sizes
 * ({@link RemoteViews#RemoteViews(Map)}): the launcher itself picks the closest one at every step
 * of a resize, so the content adapts immediately, like the system's own widgets. The map holds
 * the widget's exact current sizes (from {@link AppWidgetManager#OPTION_APPWIDGET_SIZES}) plus a
 * grid of breakpoints, within the framework limit of 16 layouts. Android 8–11 get a portrait and
 * a landscape layout from the min/max size options, re-rendered after every resize.
 */
final class WidgetRenderer {

    static final int COLOR_UP = 0xFF34D399;
    static final int COLOR_DOWN = 0xFFF87171;
    static final int COLOR_FLAT = 0xFF94A3B8;
    static final int COLOR_ERROR = 0xFFFBBF24;

    /** Breakpoints (dp) for the responsive map: 1 to 4+ cells wide, 1 to 3+ cells tall. */
    private static final float[] BUCKET_W = {50, 110, 180, 260};
    private static final float[] BUCKET_H = {50, 100, 160};
    private static final int MAX_LAYOUTS = 16;
    private static final int MAX_EXACT = MAX_LAYOUTS - BUCKET_W.length * BUCKET_H.length;
    /** Used when the launcher has not reported a size yet: the default 2×2 placement. */
    private static final float DEFAULT_W = 130, DEFAULT_H = 130;

    private static final int[] COLUMNS = {R.id.col_1, R.id.col_2, R.id.col_3};

    private WidgetRenderer() {
    }

    /** Everything that does not depend on the size, computed once per redraw. */
    static final class Model {
        final Context app;
        final String pkg;
        final boolean persian, rtl;
        final float scale, density;
        final List<WidgetPlanner.Row> rows = new ArrayList<>();
        final List<Integer> directions = new ArrayList<>();
        final String status, statusShort;
        final int statusColor;
        final WidgetPlanner.Measurer measurer;
        final PendingIntent refreshIntent, openIntent;

        Model(Context context) {
            app = context.getApplicationContext();
            pkg = app.getPackageName();
            Context lc = Lang.wrap(app);
            Settings settings = new Settings(app);
            PriceStore store = new PriceStore(app);
            persian = Lang.isPersian(app);
            rtl = TextUtils.getLayoutDirectionFromLocale(Lang.locale(app)) == View.LAYOUT_DIRECTION_RTL;
            scale = settings.textScale();
            density = app.getResources().getDisplayMetrics().density;
            measurer = new PaintMeasurer(density, app.getResources().getConfiguration().fontScale);

            boolean digits = settings.persianDigits();
            Prices prices = store.prices();
            for (Catalog.Item item : settings.items()) {
                double sell = prices == null ? 0 : prices.sell(item);
                rows.add(new WidgetPlanner.Row(flag(item.flag), item.label(persian),
                        item.shortLabel(persian), flag(item.tag(persian)),
                        Format.money(sell, item.unit, digits),
                        Format.compact(sell, item.unit, digits, persian)));
                directions.add(store.direction(item));
            }

            String clock = prices == null ? "" : Format.maybeDigits(prices.updateClock(), digits);
            String error = store.error();
            if (store.loading()) {
                status = lc.getString(R.string.status_loading);
                statusShort = "…";
                statusColor = COLOR_FLAT;
            } else if (error != null) {
                status = "⚠ " + PriceStore.errorText(lc, error, false);
                statusShort = "⚠ " + PriceStore.errorText(lc, error, true);
                statusColor = COLOR_ERROR;
            } else if (prices == null) {
                status = lc.getString(R.string.status_empty);
                statusShort = "↻";
                statusColor = COLOR_FLAT;
            } else if (clock.isEmpty()) {
                status = lc.getString(R.string.status_source);
                statusShort = lc.getString(R.string.source_name);
                statusColor = COLOR_FLAT;
            } else {
                status = lc.getString(R.string.status_updated, clock);
                statusShort = clock;
                statusColor = COLOR_FLAT;
            }

            Intent refresh = new Intent(app, PriceWidgetProvider.class)
                    .setAction(PriceWidgetProvider.ACTION_REFRESH);
            refreshIntent = PendingIntent.getBroadcast(app, 0, refresh,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Intent open = new Intent(app, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            openIntent = PendingIntent.getActivity(app, 0, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
    }

    /** Redraw every placed widget with its own size. */
    static void updateAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, PriceWidgetProvider.class));
        if (ids == null || ids.length == 0) return;
        Model model = new Model(context);
        for (int id : ids) manager.updateAppWidget(id, views(model, manager.getAppWidgetOptions(id)));
    }

    static void update(Context context, AppWidgetManager manager, int id, Bundle options) {
        manager.updateAppWidget(id, views(new Model(context), options));
    }

    static RemoteViews views(Model model, Bundle options) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Map<SizeF, RemoteViews> map = new LinkedHashMap<>();
            for (SizeF size : exactSizes(options)) {
                if (map.size() >= MAX_EXACT) break;
                if (!map.containsKey(size)) map.put(size, build(model, size.getWidth(), size.getHeight()));
            }
            for (float w : BUCKET_W) {
                for (float h : BUCKET_H) {
                    SizeF size = new SizeF(w, h);
                    if (map.size() < MAX_LAYOUTS && !map.containsKey(size)) map.put(size, build(model, w, h));
                }
            }
            return new RemoteViews(map);
        }
        int minW = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH);
        int maxW = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int minH = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT);
        int maxH = options == null ? 0 : options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (minW <= 0 || minH <= 0) return build(model, DEFAULT_W, DEFAULT_H);
        // Launchers report portrait as min width × max height and landscape as max width × min height.
        RemoteViews portrait = build(model, minW, Math.max(minH, maxH));
        RemoteViews landscape = build(model, Math.max(minW, maxW), minH);
        return new RemoteViews(landscape, portrait);
    }

    @SuppressWarnings("deprecation")
    private static List<SizeF> exactSizes(Bundle options) {
        List<SizeF> sizes = new ArrayList<>();
        if (options == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return sizes;
        ArrayList<SizeF> reported;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            reported = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF.class);
        } else {
            reported = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
        }
        if (reported != null) {
            for (SizeF s : reported) if (s != null && s.getWidth() > 0 && s.getHeight() > 0) sizes.add(s);
        }
        return sizes;
    }

    /** One layout for a widget of {@code width} × {@code height} dp. */
    static RemoteViews build(Model model, float width, float height) {
        WidgetPlanner.Plan plan = WidgetPlanner.plan(width, height, model.rows, model.scale,
                model.persian, model.measurer);
        RemoteViews v = new RemoteViews(model.pkg, R.layout.widget_root);
        int root = android.R.id.background;
        v.setInt(root, "setLayoutDirection", model.rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        int padH = px(model, plan.padH), padV = px(model, plan.padV);
        v.setViewPadding(root, padH, padV, padH, padV);

        int rowLayout = plan.stacked ? R.layout.widget_row_stacked : R.layout.widget_row;
        for (int c = 0; c < COLUMNS.length; c++) {
            v.removeAllViews(COLUMNS[c]);
            boolean used = c < plan.columns;
            v.setViewVisibility(COLUMNS[c], used ? View.VISIBLE : View.GONE);
            if (!used) continue;
            for (int r = 0; r < plan.rowsPerColumn; r++) {
                int index = c * plan.rowsPerColumn + r;
                RemoteViews row = new RemoteViews(model.pkg, rowLayout);
                // Columns are padded with empty rows so every row has the same height.
                if (index < plan.visible) fillRow(row, model, plan, index);
                v.addView(COLUMNS[c], row);
            }
        }

        v.setViewVisibility(R.id.footer, plan.footer ? View.VISIBLE : View.GONE);
        if (plan.footer) {
            v.setTextViewText(R.id.status_text, plan.narrowFooter ? model.statusShort : model.status);
            v.setTextColor(R.id.status_text, model.statusColor);
            v.setTextViewTextSize(R.id.status_text, TypedValue.COMPLEX_UNIT_SP, plan.statusSp);
            v.setOnClickPendingIntent(R.id.refresh_button, model.refreshIntent);
        }
        v.setOnClickPendingIntent(root, model.openIntent);
        return v;
    }

    private static void fillRow(RemoteViews row, Model model, WidgetPlanner.Plan plan, int index) {
        WidgetPlanner.Row r = model.rows.get(index);
        boolean flag = plan.label == WidgetPlanner.Label.FLAG_AND_NAME && !r.flag.isEmpty();
        row.setViewVisibility(R.id.row_flag, flag ? View.VISIBLE : View.GONE);
        if (flag) {
            row.setTextViewText(R.id.row_flag, r.flag);
            row.setTextViewTextSize(R.id.row_flag, TypedValue.COMPLEX_UNIT_SP, plan.labelSp);
        }
        row.setTextViewText(R.id.row_label, r.label(plan.label));
        row.setTextViewTextSize(R.id.row_label, TypedValue.COMPLEX_UNIT_SP, plan.labelSp);

        boolean compact = WidgetPlanner.compactFor(plan, r, model.measurer);
        row.setTextViewText(R.id.row_price, compact ? r.priceCompact : r.price);
        row.setTextViewTextSize(R.id.row_price, TypedValue.COMPLEX_UNIT_SP, plan.priceSp);

        int dir = model.directions.get(index);
        row.setTextViewText(R.id.row_trend, dir > 0 ? "▲" : dir < 0 ? "▼" : "•");
        row.setTextColor(R.id.row_trend, dir > 0 ? COLOR_UP : dir < 0 ? COLOR_DOWN : COLOR_FLAT);
        row.setTextViewTextSize(R.id.row_trend, TypedValue.COMPLEX_UNIT_SP, plan.trendSp);
    }

    private static int px(Model model, float dp) {
        return Math.round(dp * model.density);
    }

    /** 🪙 (Emoji 13) is missing on Android 8–10; fall back to a plain symbol there. */
    static String flag(String text) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && "🪙".equals(text)) return "◉";
        return text;
    }

    /** Measures with the same fonts the widget uses: sans-serif and sans-serif-medium. */
    static final class PaintMeasurer implements WidgetPlanner.Measurer {
        private final Paint regular = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint medium = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density, fontScale;

        PaintMeasurer(float density, float fontScale) {
            this.density = density;
            this.fontScale = fontScale > 0 ? fontScale : 1f;
            regular.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            medium.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        @Override
        public float width(String text, float sp, boolean isMedium) {
            if (text == null || text.isEmpty()) return 0;
            Paint p = isMedium ? medium : regular;
            p.setTextSize(sp * fontScale * density);
            return p.measureText(text) / density;
        }

        @Override
        public float lineHeight(float sp) {
            regular.setTextSize(sp * fontScale * density);
            Paint.FontMetrics fm = regular.getFontMetrics();
            return (fm.bottom - fm.top) / density; // TextView's height with font padding
        }
    }
}
