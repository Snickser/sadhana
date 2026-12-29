package ru.rolyc.sadhana;

import android.content.Context;
import android.content.SharedPreferences;

/** Пользовательские цели пунктирных линий на экране графиков. */
public final class StatsPrefs {

    private static final String NAME = "sadhana_settings";
    private static final String KEY_TARGET_ROUNDS = "stats_target_rounds";
    private static final String KEY_TARGET_SLEEP_MIN = "stats_target_sleep_min";
    private static final String KEY_TARGET_READING_MIN = "stats_target_reading_min";
    private static final String KEY_TARGET_BEDTIME_MIN = "stats_target_bedtime_min";
    private static final String KEY_TARGET_WAKE_MIN = "stats_target_wake_min";

    private StatsPrefs() {
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static int targetRounds(Context ctx) {
        return ChartTargets.rounds(prefs(ctx).getInt(
                KEY_TARGET_ROUNDS, ChartTargets.DEFAULT_ROUNDS));
    }

    public static int targetSleepMin(Context ctx) {
        return ChartTargets.sleepMinutes(prefs(ctx).getInt(
                KEY_TARGET_SLEEP_MIN, ChartTargets.DEFAULT_SLEEP_MINUTES));
    }

    public static int targetReadingMin(Context ctx) {
        return ChartTargets.readingMinutes(prefs(ctx).getInt(
                KEY_TARGET_READING_MIN, ChartTargets.DEFAULT_READING_MINUTES));
    }

    public static int targetBedtimeMinute(Context ctx) {
        return ChartTargets.bedtimeMinute(prefs(ctx).getInt(
                KEY_TARGET_BEDTIME_MIN, ChartTargets.DEFAULT_BEDTIME_MINUTE));
    }

    public static int targetWakeMinute(Context ctx) {
        return ChartTargets.wakeMinute(prefs(ctx).getInt(
                KEY_TARGET_WAKE_MIN, ChartTargets.DEFAULT_WAKE_MINUTE));
    }

    public static void saveTargets(Context ctx, int rounds, int sleepMin, int readingMin,
                                   int bedtimeMinute, int wakeMinute) {
        prefs(ctx).edit()
                .putInt(KEY_TARGET_ROUNDS, ChartTargets.rounds(rounds))
                .putInt(KEY_TARGET_SLEEP_MIN, ChartTargets.sleepMinutes(sleepMin))
                .putInt(KEY_TARGET_READING_MIN, ChartTargets.readingMinutes(readingMin))
                .putInt(KEY_TARGET_BEDTIME_MIN, ChartTargets.bedtimeMinute(bedtimeMinute))
                .putInt(KEY_TARGET_WAKE_MIN, ChartTargets.wakeMinute(wakeMinute))
                .apply();
    }
}
