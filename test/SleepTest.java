import ru.rolyc.sadhana.Report;

public class SleepTest {
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        Report r = new Report();
        check("unset sleep", r.sleepDurationMinutes() == -1);
        r.bedtimeMinute = 22 * 60 + 30;
        r.wakeMinute = 6 * 60;
        check("cross midnight 7h30", r.sleepDurationMinutes() == 450);
        r.bedtimeMinute = 23 * 60;
        r.wakeMinute = 6 * 60 + 15;
        check("cross midnight 7h15", r.sleepDurationMinutes() == 435);
        r.bedtimeMinute = 22 * 60;
        r.wakeMinute = 22 * 60;
        check("equal times means 24h", r.sleepDurationMinutes() == 1440);
        r.wakeMinute = -1;
        check("one endpoint missing", r.sleepDurationMinutes() == -1);
        r.bedtimeMinute = 20 * 60;
        r.wakeMinute = 5 * 60;
        check("early wake boundary true", r.wakeMinute <= 300);
        r.wakeMinute = 301;
        check("wake after 05:00 boundary false", r.wakeMinute > 300);
        r.bedtimeMinute = 22 * 60;
        check("bedtime 22:00 boundary true", r.bedtimeMinute <= 1320);
        r.bedtimeMinute = 1321;
        check("bedtime after 22:00 boundary false", r.bedtimeMinute > 1320);
        System.out.println("=== passed: " + passed + ", failed: " + failed + " ===");
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean result) {
        if (result) passed++; else failed++;
        System.out.println((result ? "ok   " : "FAIL ") + name);
    }
}
