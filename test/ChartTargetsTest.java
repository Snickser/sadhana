import ru.rolyc.sadhana.ChartTargets;

/** JVM-тесты целей пунктирных линий графиков. */
public class ChartTargetsTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        defaults();
        rounds();
        sleep();
        reading();
        sleepScheduleTargets();
        sleepFromSchedule();

        System.out.println("\n=== passed: " + passed + ", failed: " + failed + " ===");
        if (failed > 0) System.exit(1);
    }

    static void defaults() {
        check("круги по умолчанию 16", ChartTargets.DEFAULT_ROUNDS == 16);
        check("сон по умолчанию 7 часов", ChartTargets.DEFAULT_SLEEP_MINUTES == 420);
        check("чтение по умолчанию 2 часа", ChartTargets.DEFAULT_READING_MINUTES == 120);
        check("пустые круги → 16", ChartTargets.rounds(0) == 16);
        check("пустой сон → 420", ChartTargets.sleepMinutes(0) == 420);
        check("пустое чтение → 120", ChartTargets.readingMinutes(0) == 120);
    }

    static void rounds() {
        check("20 кругов", ChartTargets.rounds(20) == 20);
        check("слишком много кругов → 999", ChartTargets.rounds(5000) == 999);
        check("отрицательные круги → 16", ChartTargets.rounds(-5) == 16);
    }

    static void sleep() {
        check("6 ч 30 мин → 390", ChartTargets.sleepMinutes(6, 30) == 390);
        check("0 ч 30 мин → 30", ChartTargets.sleepMinutes(0, 30) == 30);
        check("0 ч 0 мин → 420", ChartTargets.sleepMinutes(0, 0) == 420);
        check("24 ч → 1440", ChartTargets.sleepMinutes(24, 0) == 1440);
        check("слишком большой сон → 1440", ChartTargets.sleepMinutes(25, 70) == 1440);
    }

    static void reading() {
        check("120 минут", ChartTargets.readingMinutes(120) == 120);
        check("90 минут", ChartTargets.readingMinutes(90) == 90);
        check("пустое чтение → 120", ChartTargets.readingMinutes(0) == 120);
        check("слишком долгое чтение → 1440", ChartTargets.readingMinutes(5000) == 1440);
    }

    static void sleepScheduleTargets() {
        check("отбой по умолчанию 22:00", ChartTargets.DEFAULT_BEDTIME_MINUTE == 1320);
        check("подъём по умолчанию 05:00", ChartTargets.DEFAULT_WAKE_MINUTE == 300);
        check("отбой 23:30", ChartTargets.bedtimeMinute(23 * 60 + 30) == 1410);
        check("отбой 00:00 допустим", ChartTargets.bedtimeMinute(0) == 0);
        check("отбой вне суток → 22:00", ChartTargets.bedtimeMinute(1440) == 1320
                && ChartTargets.bedtimeMinute(-1) == 1320);
        check("подъём 06:15", ChartTargets.wakeMinute(6 * 60 + 15) == 375);
        check("подъём 00:00 допустим", ChartTargets.wakeMinute(0) == 0);
        check("подъём вне суток → 05:00", ChartTargets.wakeMinute(1500) == 300
                && ChartTargets.wakeMinute(-5) == 300);
    }

    static void sleepFromSchedule() {
        check("сон 22:00–05:00 = 420", ChartTargets.sleepMinutesForTargets(22 * 60, 5 * 60) == 420);
        check("сон 23:00–06:00 = 420", ChartTargets.sleepMinutesForTargets(23 * 60, 6 * 60) == 420);
        check("сон 02:00–05:00 = 180", ChartTargets.sleepMinutesForTargets(2 * 60, 5 * 60) == 180);
        check("сон 21:00–05:30 = 510", ChartTargets.sleepMinutesForTargets(21 * 60, 5 * 60 + 30) == 510);
        check("сон 23:50–00:20 = 30", ChartTargets.sleepMinutesForTargets(23 * 60 + 50, 20) == 30);
        check("сон из невалидных → 7 ч", ChartTargets.sleepMinutesForTargets(-1, 1440) == 420);
    }

    static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  ok   " + name);
        } else {
            failed++;
            System.out.println("  FAIL " + name);
        }
    }
}
