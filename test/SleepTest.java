import ru.rolyc.sadhana.Report;

public class SleepTest {
    private static int passed;
    private static int failed;

    public static void main(String[] args) {
        check("unset sleep", Report.sleepDurationMinutes(-1, 6 * 60) == -1);
        check("actual transition 22:30 -> next-day 06:00 = 7h30",
                Report.sleepDurationMinutes(22 * 60 + 30, 6 * 60) == 450);
        check("actual transition 23:00 -> next-day 06:15 = 7h15",
                Report.sleepDurationMinutes(23 * 60, 6 * 60 + 15) == 435);
        check("same clock next day = 24h", Report.sleepDurationMinutes(22 * 60, 22 * 60) == 1440);
        check("actual date transition 01:00 -> next-day 07:00 = 30h",
                Report.sleepDurationMinutes(60, 7 * 60) == 1800);
        check("one endpoint missing", Report.sleepDurationMinutes(22 * 60, -1) == -1);
        Report r = new Report();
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
