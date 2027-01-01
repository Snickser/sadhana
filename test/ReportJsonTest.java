import ru.rolyc.sadhana.MiniJson;
import ru.rolyc.sadhana.Report;
import ru.rolyc.sadhana.ReportJson;

import java.util.ArrayList;
import java.util.List;

/** JVM-тесты чистой логики экспорта/импорта (без Android). */
public class ReportJsonTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        testRoundTrip();
        testJapaTimes();
        testBareArray();
        testSingleObject();
        testForeignApp();
        testBadDate();
        testDedupeInsideFile();
        testTolerantTypes();
        testBrokenJson();
        testEscapes();
        testAuditRegressions();
        testSleepDuration();

        System.out.println("\n=== passed: " + passed + ", failed: " + failed + " ===");
        if (failed > 0) System.exit(1);
    }

    // ---------- tests ----------

    static void testRoundTrip() {
        List<Report> in = new ArrayList<Report>();
        in.add(report("2026-11-23", 16, 30, true, true, true, true, true, "пуджа, уборка", "Харе Кришна!\nДжапа шла хорошо"));
        in.add(report("2026-11-22", 8, 0, false, true, false, true, false, "", ""));
        in.add(report("2026-11-21", 0, 120, false, false, false, false, false, "кафе \"Гаура\"", "цитата: «ШБ 1.2.6»"));
        in.get(0).bedtimeMinute = 22 * 60 + 30;
        in.get(0).wakeMinute = 6 * 60;
        in.get(0).japaStartMinute = 5 * 60 + 15;
        in.get(0).japaEndMinute = 7 * 60;
        in.get(1).bedtimeMinute = 21 * 60;

        String json = ReportJson.toJson(in, 1732300000000L);
        List<Report> out = ReportJson.fromJson(json);

        check("roundtrip: count", out.size() == 3);
        for (int i = 0; i < in.size(); i++) {
            Report a = in.get(i);
            Report b = out.get(i);
            check("roundtrip date #" + i, a.date.equals(b.date));
            check("roundtrip rounds #" + i, a.rounds == b.rounds);
            check("roundtrip reading #" + i, a.readingMin == b.readingMin);
            check("roundtrip flags #" + i, a.mangalaArati == b.mangalaArati && a.lecture == b.lecture && a.prasadam == b.prasadam && a.serviceDone == b.serviceDone);
            check("roundtrip sleep times #" + i, a.bedtimeMinute == b.bedtimeMinute && a.wakeMinute == b.wakeMinute);
            check("roundtrip japa times #" + i, a.japaStartMinute == b.japaStartMinute && a.japaEndMinute == b.japaEndMinute);
            check("roundtrip service #" + i, a.service.equals(b.service));
            check("roundtrip notes #" + i, a.notes.equals(b.notes));
            check("roundtrip updated #" + i, a.updatedAt == b.updatedAt);
        }
    }

    static void testJapaTimes() {
        check("japa duration 90", Report.japaDurationMinutes(5 * 60, 6 * 60 + 30) == 90);
        check("japa overnight 30", Report.japaDurationMinutes(23 * 60 + 50, 20) == 30);
        check("japa unset", Report.japaDurationMinutes(-1, 420) == -1
                && Report.japaDurationMinutes(300, -1) == -1);
        check("japa same times = 0", Report.japaDurationMinutes(300, 300) == 0);
        Report camel = ReportJson.fromJson("{\"date\":\"2026-01-05\",\"japaStartMinute\":305,"
                + "\"japaEndMinute\":420}").get(0);
        check("japa camelCase import", camel.japaStartMinute == 305 && camel.japaEndMinute == 420);
        Report invalid = ReportJson.fromJson("{\"date\":\"2026-01-06\",\"japa_start_minute\":1440,"
                + "\"japa_end_minute\":-5}").get(0);
        check("japa invalid ignored", invalid.japaStartMinute == -1 && invalid.japaEndMinute == -1);
        Report old = ReportJson.fromJson("{\"date\":\"2026-01-07\"}").get(0);
        check("japa missing defaults", old.japaStartMinute == -1 && old.japaEndMinute == -1);
    }

    static void testBareArray() {
        String json = "[{\"date\":\"2026-01-05\",\"rounds\":16},{\"date\":\"2026-01-06\",\"rounds\":17}]";
        List<Report> out = ReportJson.fromJson(json);
        check("bare array: count", out.size() == 2);
        check("bare array: rounds", out.get(1).rounds == 17);
    }

    static void testSingleObject() {
        String json = "{\"date\":\"2026-02-01\",\"rounds\":4,\"notes\":\"один день\"}";
        List<Report> out = ReportJson.fromJson(json);
        check("single object: count", out.size() == 1);
        check("single object: notes", "один день".equals(out.get(0).notes));
    }

    static void testForeignApp() {
        try {
            ReportJson.fromJson("{\"app\":\"other-app\",\"reports\":[]}");
            check("foreign app: должен был упасть", false);
        } catch (IllegalArgumentException e) {
            check("foreign app: отказ", e.getMessage().contains("другого приложения"));
        }
    }

    static void testBadDate() {
        try {
            ReportJson.fromJson("{\"reports\":[{\"date\":\"23.11.2026\"}]}");
            check("bad date: должен был упасть", false);
        } catch (IllegalArgumentException e) {
            check("bad date: отказ", e.getMessage().contains("ГГГГ-ММ-ДД"));
        }
        try {
            ReportJson.fromJson("{\"reports\":[{\"rounds\":16}]}");
            check("missing date: должен был упасть", false);
        } catch (IllegalArgumentException e) {
            check("missing date: отказ", e.getMessage().contains("date"));
        }
        try {
            ReportJson.fromJson("{\"reports\":[{\"date\":\"2026-13-40\"}]}");
            check("bad month: должен был упасть", false);
        } catch (IllegalArgumentException e) {
            check("bad month: отказ", e.getMessage().contains("ГГГГ-ММ-ДД"));
        }
    }

    static void testDedupeInsideFile() {
        String json = "{\"reports\":["
                + "{\"date\":\"2026-03-01\",\"rounds\":5,\"updated_at\":100},"
                + "{\"date\":\"2026-03-01\",\"rounds\":16,\"updated_at\":200}]}";
        List<Report> out = ReportJson.fromJson(json);
        check("dedupe: одна запись", out.size() == 1);
        check("dedupe: свежая победила", out.get(0).rounds == 16);

        String json2 = "{\"reports\":["
                + "{\"date\":\"2026-03-01\",\"rounds\":5,\"updated_at\":300},"
                + "{\"date\":\"2026-03-01\",\"rounds\":16,\"updated_at\":200}]}";
        List<Report> out2 = ReportJson.fromJson(json2);
        check("dedupe: старая не перебила", out2.get(0).rounds == 5);
    }

    static void testTolerantTypes() {
        String json = "{\"reports\":[{\"date\":\"2026-04-01\",\"rounds\":\"16\",\"readingMin\":\"45\","
                + "\"wake_early\":\"да\",\"sleepEarly\":1,\"mangala_arati\":\"true\",\"notes\":\"текст\"}]}";
        List<Report> out = ReportJson.fromJson(json);
        Report r = out.get(0);
        check("tolerant: rounds из строки", r.rounds == 16);
        check("tolerant: readingMin camelCase", r.readingMin == 45);
        check("tolerant: 'да' как boolean", r.wakeEarly);
        check("tolerant: 1 как boolean", r.sleepEarly);
        check("tolerant: 'true' как boolean", r.mangalaArati);
        Report legacy = ReportJson.fromJson("{\"date\":\"2026-04-02\",\"service\":\"уборка\"}").get(0);
        check("старый импорт: служение из текста", legacy.serviceDone);
        Report explicit = ReportJson.fromJson("{\"date\":\"2026-04-03\",\"service\":\"уборка\",\"service_done\":false}").get(0);
        check("явный service_done=false уважается", !explicit.serviceDone);
    }

    static void testBrokenJson() {
        String[] bad = {
                "{\"reports\":[{\"date\":\"2026-01-01\"}",
                "{\"reports\":}",
                "не json вообще",
                "",
        };
        for (int i = 0; i < bad.length; i++) {
            try {
                ReportJson.fromJson(bad[i]);
                check("broken #" + i + ": должен был упасть", false);
            } catch (RuntimeException e) {
                check("broken #" + i + ": отказ", true);
            }
        }
    }

    static void testEscapes() {
        Report r = report("2026-05-05", 16, 10, true, false, false, false, true,
                "строка с \"кавычками\" и \\ обратным слэшем", "таб\tздесь\nновая строка, юникод: ॐ Кришна");
        List<Report> in = new ArrayList<Report>();
        in.add(r);
        List<Report> out = ReportJson.fromJson(ReportJson.toJson(in, 1L));
        check("escapes: service", r.service.equals(out.get(0).service));
        check("escapes: notes", r.notes.equals(out.get(0).notes));
        // unicode-escape в файле тоже должно разбирать
        List<Report> u = ReportJson.fromJson("{\"reports\":[{\"date\":\"2026-05-06\",\"notes\":\"\\u0915\\u0943\"}]}");
        check("escapes: \\u разобран", "कृ".equals(u.get(0).notes));
    }

    static void testAuditRegressions() {
        check("невозможная дата", !ReportJson.isIsoDate("2026-02-30") && !ReportJson.isIsoDate("2026-04-31"));
        check("високосный год", ReportJson.isIsoDate("2024-02-29") && !ReportJson.isIsoDate("1900-02-29") && ReportJson.isIsoDate("2000-02-29"));
        check("нулевой год", !ReportJson.isIsoDate("0000-01-01"));
        Report r = ReportJson.fromJson("{\"date\":\"2026-01-01\",\"rounds\":99999,\"reading_min\":99999,\"updated_at\":9007199254740993}").get(0);
        check("пределы импорта", r.rounds == 999 && r.readingMin == 1440);
        check("точный timestamp", r.updatedAt == 9007199254740993L);
        for (String bad : new String[]{"01", "1.", "1e", "[\"line\nbreak\"]"}) {
            try { MiniJson.parse(bad); check("отклонить JSON: " + bad, false); }
            catch (IllegalArgumentException expected) { check("отклонить JSON: " + bad, true); }
        }
    }

    static void testSleepDuration() {
        check("sleep unset", Report.sleepDurationMinutes(-1, 6 * 60) == -1);
        check("sleep actual day transition 7h30", Report.sleepDurationMinutes(22 * 60 + 30, 6 * 60) == 450);
        check("same times next day means 24h", Report.sleepDurationMinutes(22 * 60, 22 * 60) == 1440);
        check("bedtime 01:00 → next-day 07:00 = 6h с учётом перехода суток",
                Report.sleepDurationMinutes(60, 7 * 60) == 360);
        Report early = ReportJson.fromJson("{\"date\":\"2026-01-02\",\"bedtime_minute\":120,"
                + "\"wake_minute\":300}").get(0);
        check("02:00 не считается ранним отбоем при импорте", !early.sleepEarly);
        Report earlyEvening = ReportJson.fromJson("{\"date\":\"2026-01-03\",\"bedtime_minute\":1290,"
                + "\"wake_minute\":300}").get(0);
        check("21:30 считается ранним отбоем при импорте", earlyEvening.sleepEarly);
        Report imported = ReportJson.fromJson("{\"date\":\"2026-01-01\",\"wake_minute\":1440}").get(0);
        check("invalid wake ignored by importer", imported.wakeMinute == -1);
    }

    // ---------- helpers ----------

    static Report report(String date, int rounds, int reading, boolean wake, boolean sleep,
                         boolean arati, boolean lecture, boolean prasadam, String service, String notes) {
        Report r = new Report();
        r.date = date;
        r.rounds = rounds;
        r.readingMin = reading;
        r.wakeEarly = wake;
        r.sleepEarly = sleep;
        r.mangalaArati = arati;
        r.lecture = lecture;
        r.prasadam = prasadam;
        r.serviceDone = service != null && !service.isEmpty();
        r.service = service;
        r.notes = notes;
        r.updatedAt = 1732300000000L;
        return r;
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
