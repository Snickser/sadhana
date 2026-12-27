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

        System.out.println("\n=== passed: " + passed + ", failed: " + failed + " ===");
        if (failed > 0) System.exit(1);
    }

    static void defaults() {
        check("круги по умолчанию 16", ChartTargets.DEFAULT_ROUNDS == 16);
        check("сон по умолчанию 6 часов", ChartTargets.DEFAULT_SLEEP_MINUTES == 360);
        check("чтение по умолчанию 2 часа", ChartTargets.DEFAULT_READING_MINUTES == 120);
        check("пустые круги → 16", ChartTargets.rounds(0) == 16);
        check("пустой сон → 360", ChartTargets.sleepMinutes(0) == 360);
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
        check("0 ч 0 мин → 360", ChartTargets.sleepMinutes(0, 0) == 360);
        check("24 ч → 1440", ChartTargets.sleepMinutes(24, 0) == 1440);
        check("слишком большой сон → 1440", ChartTargets.sleepMinutes(25, 70) == 1440);
    }

    static void reading() {
        check("2 ч → 120", ChartTargets.readingMinutes(2, 0) == 120);
        check("1 ч 30 мин → 90", ChartTargets.readingMinutes(1, 30) == 90);
        check("0 ч 0 мин → 120", ChartTargets.readingMinutes(0, 0) == 120);
        check("слишком долгое чтение → 1440", ChartTargets.readingMinutes(25, 70) == 1440);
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
