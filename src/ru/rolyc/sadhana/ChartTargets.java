package ru.rolyc.sadhana;

/** Значения пунктирных линий на графиках: круги джапы и длительность сна. */
public final class ChartTargets {

    public static final int DEFAULT_ROUNDS = 16;
    public static final int DEFAULT_SLEEP_MINUTES = 6 * 60;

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
}
