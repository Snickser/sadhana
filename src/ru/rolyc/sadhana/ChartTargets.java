package ru.rolyc.sadhana;

/** Цели пунктирных линий на графиках: круги джапы, сон, режим сна и чтение. */
public final class ChartTargets {

    public static final int DEFAULT_ROUNDS = 16;
    public static final int DEFAULT_SLEEP_MINUTES = 7 * 60;
    public static final int DEFAULT_READING_MINUTES = 2 * 60;
    public static final int DEFAULT_BEDTIME_MINUTE = 22 * 60;
    public static final int DEFAULT_WAKE_MINUTE = 5 * 60;

    private ChartTargets() {
    }

    /** Круги для пунктира: пусто/ноль → значение по умолчанию. */
    public static int rounds(int value) {
        return value > 0 ? Num.clamp(value, 1, Num.MAX_ROUNDS) : DEFAULT_ROUNDS;
    }

    /** Сон для пунктира в минутах: пусто/ноль → значение по умолчанию. */
    public static int sleepMinutes(int value) {
        return value > 0 ? Num.clamp(value, 1, Num.MAX_MINUTES) : DEFAULT_SLEEP_MINUTES;
    }

    /** Сон, заданный часами и минутами. */
    public static int sleepMinutes(int hours, int minutes) {
        int h = Num.clamp(hours, 0, 24);
        int m = Num.clamp(minutes, 0, 59);
        return sleepMinutes(h * 60 + m);
    }

    /** Чтение для пунктира в минутах: пусто/ноль → значение по умолчанию. */
    public static int readingMinutes(int value) {
        return value > 0 ? Num.clamp(value, 1, Num.MAX_MINUTES) : DEFAULT_READING_MINUTES;
    }

    /** Время отбоя для пунктира на графике режима сна; вне суток → значение по умолчанию. */
    public static int bedtimeMinute(int value) {
        return (value >= 0 && value < 1440) ? value : DEFAULT_BEDTIME_MINUTE;
    }

    /** Время подъёма для пунктира на графике режима сна; вне суток → значение по умолчанию. */
    public static int wakeMinute(int value) {
        return (value >= 0 && value < 1440) ? value : DEFAULT_WAKE_MINUTE;
    }

    /** Цель сна в минутах, вычисленная из времени отбоя и подъёма. */
    public static int sleepMinutesForTargets(int bedtimeMinute, int wakeMinute) {
        int b = bedtimeMinute(bedtimeMinute);
        int w = wakeMinute(wakeMinute);
        // Если отбой раньше подъёма (02:00 → 05:00), сон в пределах одних суток.
        int duration = b < w ? w - b : Report.sleepDurationMinutes(b, w);
        return sleepMinutes(duration);
    }
}
