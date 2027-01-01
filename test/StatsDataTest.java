import ru.rolyc.sadhana.Report;
import ru.rolyc.sadhana.StatsData;

import java.util.ArrayList;
import java.util.List;

/** JVM-тесты построения рядов для графиков. */
public class StatsDataTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        order();
        gaps();
        aggregates();
        streak();
        emptyInput();
        singleDay();
        sleepSeries();
        sleepAfterMidnight();
        servicePoint();
        japaSeries();

        System.out.println("\n=== passed: " + passed + ", failed: " + failed + " ===");
        if (failed > 0) System.exit(1);
    }

    static Report r(String date, int rounds, int reading, boolean... flags) {
        Report rep = new Report();
        rep.date = date;
        rep.rounds = rounds;
        rep.readingMin = reading;
        rep.wakeEarly = flags.length > 0 && flags[0];
        rep.mangalaArati = flags.length > 1 && flags[1];
        rep.lecture = flags.length > 2 && flags[2];
        rep.prasadam = flags.length > 3 && flags[3];
        rep.sleepEarly = flags.length > 4 && flags[4];
        return rep;
    }

    static void order() {
        List<Report> list = new ArrayList<Report>();
        list.add(r("2026-11-21", 10, 15, true, true));
        list.add(r("2026-11-23", 16, 30, true, true, true));

        StatsData d = StatsData.build(list, "2026-11-23", 3);
        check("период 3 дня", d.days == 3);
        check("порядок: старый первым", "2026-11-21".equals(d.isoDates[0]));
        check("порядок: новый последним", "2026-11-23".equals(d.isoDates[2]));
        check("круги по дням", d.rounds[0] == 10 && d.rounds[2] == 16);
        check("чтение по дням", d.readingMin[0] == 15 && d.readingMin[2] == 30);
        check("пункты считаются", d.points[0] == 2 && d.points[2] == 3);
        check("подписи в формате дд.ММ", "21.11".equals(d.labels[0]) && "23.11".equals(d.labels[2]));
        check("present там, где есть отчёт", d.present[0] && d.present[2]);
    }

    static void gaps() {
        List<Report> list = new ArrayList<Report>();
        list.add(r("2026-11-21", 8, 0));
        list.add(r("2026-11-23", 12, 5));

        StatsData d = StatsData.build(list, "2026-11-23", 3);
        check("пропуск: нулевые круги", d.rounds[1] == 0);
        check("пропуск: present=false", !d.present[1]);
        check("заполнено 2 из 3", d.daysFilled == 2);
    }

    static void aggregates() {
        List<Report> list = new ArrayList<Report>();
        list.add(r("2026-11-20", 10, 0));
        list.add(r("2026-11-21", 20, 0));
        list.add(r("2026-11-22", 30, 0));

        StatsData d = StatsData.build(list, "2026-11-22", 5); // +2 пустых дня в начале
        check("всего кругов 60", d.totalRounds == 60);
        check("среднее по заполненным = 20", d.avgRounds == 20);
        check("максимум 30", d.maxRounds == 30);
        check("заполнено 3", d.daysFilled == 3);
        check("период 5 дней", d.days == 5);
    }

    static void streak() {
        List<Report> list = new ArrayList<Report>();
        list.add(r("2026-11-21", 5, 0));
        list.add(r("2026-11-22", 5, 0));
        list.add(r("2026-11-23", 5, 0));

        StatsData d = StatsData.build(list, "2026-11-23", 7);
        check("серия 3 дня", d.streak == 3);

        // сегодня пусто — серия обрывается
        StatsData d2 = StatsData.build(list, "2026-11-24", 7);
        check("серия обрывается на пустом дне", d2.streak == 0);

        // пропуск в середине не мешает серии в конце
        List<Report> list2 = new ArrayList<Report>();
        list2.add(r("2026-11-19", 5, 0));
        list2.add(r("2026-11-22", 5, 0));
        list2.add(r("2026-11-23", 5, 0));
        StatsData d3 = StatsData.build(list2, "2026-11-23", 7);
        check("серия 2 (считается от конца)", d3.streak == 2);
    }

    static void emptyInput() {
        StatsData d = StatsData.build(new ArrayList<Report>(), "2026-11-23", 7);
        check("пустой вход: период есть", d.days == 7);
        check("пустой вход: заполнено 0", d.daysFilled == 0);
        check("пустой вход: среднее 0", d.avgRounds == 0);
        check("пустой вход: серия 0", d.streak == 0);
        check("пустой вход: все present=false", !d.present[0] && !d.present[6]);

        StatsData n = StatsData.build(null, "2026-11-23", 7);
        check("null-вход не падает", n.days == 7 && n.daysFilled == 0);
    }

    static void singleDay() {
        List<Report> list = new ArrayList<Report>();
        list.add(r("2026-11-23", 16, 20));
        StatsData d = StatsData.build(list, "2026-11-23", 1);
        check("период 1 день", d.days == 1 && d.isoDates[0].equals("2026-11-23"));
        check("один день: круги", d.rounds[0] == 16 && d.streak == 1);
    }

    static Report withSleep(String date, int bedtime, int wake) {
        Report rep = new Report();
        rep.date = date;
        rep.bedtimeMinute = bedtime;
        rep.wakeMinute = wake;
        return rep;
    }

    static void sleepSeries() {
        List<Report> list = new ArrayList<Report>();
        // 19 ноября вне периода задаёт отбой для ночи, закончившейся 20-го.
        list.add(withSleep("2026-11-19", 23 * 60 + 30, 6 * 60));
        list.add(withSleep("2026-11-20", 22 * 60 + 30, 6 * 60));
        list.add(withSleep("2026-11-21", 23 * 60, 7 * 60));
        Report noSleep = new Report();
        noSleep.date = "2026-11-22";
        noSleep.sleepEarly = true; // старая отметка не должна выдумывать время
        list.add(noSleep);
        list.add(withSleep("2026-11-23", 22 * 60 + 30, 5 * 60 + 30));

        StatsData d = StatsData.build(list, "2026-11-23", 4);
        check("сон: длительности по фактическим переходам",
                d.sleepMin[0] == 390 && d.sleepMin[1] == 510
                        && d.sleepMin[2] == 0 && d.sleepMin[3] == 0);
        check("сон: отбой фактического дня", d.bedtimeMinute[0] == 1350
                && d.bedtimeMinute[1] == 1380 && d.bedtimeMinute[2] == -1
                && d.bedtimeMinute[3] == 1350);
        check("сон: подъём фактического дня", d.wakeMinute[0] == 360
                && d.wakeMinute[1] == 420 && d.wakeMinute[2] == -1
                && d.wakeMinute[3] == 330);
        check("сон: дней с длительностью 2", d.sleepDays == 2);
        check("сон: средняя длительность 450", d.avgSleepMin == 450);
        check("сон: средний отбой 22:40", d.avgBedtimeMinute == 1360);
        check("сон: средний подъём 06:10", d.avgWakeMinute == 370);

        StatsData empty = StatsData.build(new ArrayList<Report>(), "2026-11-23", 7);
        check("сон: пустой вход без данных", empty.sleepDays == 0 && empty.avgSleepMin == 0
                && empty.avgBedtimeMinute == -1 && empty.avgWakeMinute == -1);
        check("сон: массивы без данных", empty.sleepMin[0] == 0
                && empty.bedtimeMinute[0] == -1 && empty.wakeMinute[0] == -1);
    }

    static void sleepAfterMidnight() {
        List<Report> list = new ArrayList<Report>();
        list.add(withSleep("2026-11-19", 22 * 60, 6 * 60));
        list.add(withSleep("2026-11-20", 2 * 60, 5 * 60));  // отбой после полуночи этого дня
        list.add(withSleep("2026-11-21", -1, 5 * 60));      // отбой 02:00 прошлого дня не переносится
        StatsData d = StatsData.build(list, "2026-11-21", 3);
        check("сон после полуночи: 02:00 → 05:00 = 3 ч",
                d.sleepMin[1] == 180);
        check("сон после полуночи: прошлый 02:00 не даёт 27 ч",
                d.sleepMin[2] == 0);
        check("сон после полуночи: дней со сном 1", d.sleepDays == 1);
    }

    static void servicePoint() {
        Report rep = new Report();
        rep.date = "2026-11-23";
        rep.serviceDone = true;
        check("служение считается регулярным пунктом", rep.checkedCount() == 1);
        rep.serviceDone = false;
        check("без служения — ноль пунктов", rep.checkedCount() == 0);
    }

    static Report withJapa(String date, int start, int end) {
        Report rep = new Report();
        rep.date = date;
        rep.japaStartMinute = start;
        rep.japaEndMinute = end;
        return rep;
    }

    static void japaSeries() {
        List<Report> list = new ArrayList<Report>();
        list.add(withJapa("2026-11-20", 5 * 60, 6 * 60 + 30));      // 90 мин
        list.add(withJapa("2026-11-21", 5 * 60 + 30, 7 * 60 + 30)); // 120 мин
        Report missing = new Report();
        missing.date = "2026-11-22";
        list.add(missing);
        list.add(withJapa("2026-11-23", 5 * 60, -1));             // только начало

        StatsData d = StatsData.build(list, "2026-11-23", 4);
        check("джапа: длительности по дням",
                d.japaMin[0] == 90 && d.japaMin[1] == 120
                        && d.japaMin[2] == 0 && d.japaMin[3] == 0);
        check("джапа: начало по дням",
                d.japaStartMinute[0] == 300 && d.japaStartMinute[1] == 330
                        && d.japaStartMinute[2] == -1 && d.japaStartMinute[3] == 300);
        check("джапа: конец по дням",
                d.japaEndMinute[0] == 390 && d.japaEndMinute[1] == 450
                        && d.japaEndMinute[2] == -1 && d.japaEndMinute[3] == -1);
        check("джапа: дней с временем 2", d.japaDays == 2);
        check("джапа: среднее время 105", d.avgJapaMin == 105);

        StatsData empty = StatsData.build(new ArrayList<Report>(), "2026-11-23", 7);
        check("джапа: пустой вход", empty.japaDays == 0 && empty.avgJapaMin == 0
                && empty.japaMin[0] == 0 && empty.japaStartMinute[0] == -1
                && empty.japaEndMinute[0] == -1);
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
