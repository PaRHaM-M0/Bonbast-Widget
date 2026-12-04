package com.parham.bonbastwidget;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.LocaleList;

import java.util.Locale;

/**
 * In-app language (Persian, English or the phone's language), independent of the system setting.
 *
 * <p>The app screen wraps its base context ({@link #wrap}). The widget cannot rely on resource
 * qualifiers because the launcher inflates it with the launcher's own locale, so every text on
 * the widget is set from code with strings resolved through {@link #wrap} as well.
 */
public final class Lang {

    private static final Locale PERSIAN = new Locale("fa");

    private Lang() {
    }

    public static Locale locale(Context context) {
        switch (new Settings(context).language()) {
            case Settings.LANG_EN:
                return Locale.ENGLISH;
            case Settings.LANG_SYSTEM:
                return systemLocale();
            default:
                return PERSIAN;
        }
    }

    /** True when labels should be Persian (Persian chosen, or "system" on a Persian phone). */
    public static boolean isPersian(Context context) {
        return "fa".equals(locale(context).getLanguage());
    }

    /** True when the chosen language resolves to Persian; used for the digit default. */
    public static boolean resolvesToPersian(String language) {
        if (Settings.LANG_FA.equals(language)) return true;
        if (Settings.LANG_EN.equals(language)) return false;
        return "fa".equals(systemLocale().getLanguage());
    }

    public static Locale systemLocale() {
        LocaleList list = Resources.getSystem().getConfiguration().getLocales();
        return list.isEmpty() ? Locale.getDefault() : list.get(0);
    }

    /** A context whose resources (strings, layout direction) use the in-app language. */
    public static Context wrap(Context base) {
        Locale locale = locale(base);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        return base.createConfigurationContext(config);
    }
}
