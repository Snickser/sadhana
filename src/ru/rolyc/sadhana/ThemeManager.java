package ru.rolyc.sadhana;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.TypedValue;

/** Выбор основного цвета оформления и применение соответствующей темы. */
public final class ThemeManager {

    private static final String NAME = "sadhana_settings";
    private static final String KEY_THEME = "theme_palette";

    public static final String[] THEME_NAMES = {
            "Шафран", "Туласи", "Павлин", "Бордо", "Куркума", "Баклажан"
    };

    private static final int[] THEME_STYLES = {
            R.style.AppTheme,
            R.style.AppTheme_Tulasi,
            R.style.AppTheme_Peacock,
            R.style.AppTheme_Bordeaux,
            R.style.AppTheme_Turmeric,
            R.style.AppTheme_Eggplant
    };

    private ThemeManager() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int theme(Context ctx) {
        int value = prefs(ctx).getInt(KEY_THEME, 0);
        return value >= 0 && value < THEME_STYLES.length ? value : 0;
    }

    public static void setTheme(Context ctx, int index) {
        int value = index >= 0 && index < THEME_STYLES.length ? index : 0;
        prefs(ctx).edit().putInt(KEY_THEME, value).apply();
    }

    /** Вызывать до super.onCreate(), чтобы все View и диалоги получили тему. */
    public static void apply(Activity activity) {
        activity.setTheme(THEME_STYLES[theme(activity)]);
    }

    /** Основной цвет текущей темы (для программно окрашиваемых элементов). */
    public static int primaryColor(Context ctx) {
        TypedValue tv = new TypedValue();
        if (ctx.getTheme().resolveAttribute(R.attr.themePrimary, tv, true)) {
            return tv.data;
        }
        return 0xFFC1440E;
    }
}
