package ru.rolyc.sadhana;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Данные для графиков: ряды по дням за период. Чистый Java — тестируется на JVM.
 *
 * Ряды идут от старого дня к новому, последний элемент — endIso.
 * Пропущенный день даёт 0 и present=false, чтобы на графике было видно пробел.
 */
public final class StatsData {

    public final String[] labels;      // "дд.ММ" для подписи под столбиком
    public final String[] isoDates;    // точные даты
    public final int[] rounds;         // круги джапы
    public final int[] readingMin;     // чтение, минут
    public final int[] points;         // отмечено регулярных пунктов, 0..6
    public final boolean[] present;    // был ли отчёт за день
    public final int[] sleepMin;       // сон, минут; 0 — нет данных
    public final int[] bedtimeMinute;  // отбой, минуты от полуночи; -1 — нет данных
    public final int[] wakeMinute;     // подъём, минуты от полуночи; -1 — нет данных
    public final int[] japaStartMinute; // начало джапы, минуты от полуночи; -1 — нет данных
    public final int[] japaEndMinute;   // конец джапы, минуты от полуночи; -1 — нет данных
    public final int[] japaMin;         // длительность джапы, минут; 0 — нет данных

    public final int days;             // длина периода
    public final int daysFilled;       // сколько дней с отчётом
    public final int totalRounds;      // сумма кругов за период
    public final int avgRounds;        // среднее по дням с отчётом
    public final int maxRounds;        // лучший день по кругам
    public final int streak;           // сколько дней подряд заполнено до последнего дня
    public final int avgPoints10;      // средний балл пунктов ×10 (для дробного среднего)
    public final int sleepDays;         // сколько дней с рассчитанной длительностью сна
    public final int avgSleepMin;       // средняя длительность сна, минут; 0 — нет данных
    public final int avgBedtimeMinute;  // средний отбой, минуты от полуночи; -1 — нет данных
    public final int avgWakeMinute;     // средний подъём, минуты от полуночи; -1 — нет данных
    public final int japaDays;          // сколько дней с рассчитанным временем джапы
    public final int avgJapaMin;        // средняя длительность джапы, минут; 0 — нет данных

    private StatsData(int days, String[] labels, String[] isoDates, int[] rounds,
                      int[] readingMin, int[] points, boolean[] present,
                      int[] sleepMin, int[] bedtimeMinute, int[] wakeMinute,
                      int[] japaStartMinute, int[] japaEndMinute, int[] japaMin) {
        this.days = days;
        this.labels = labels;
        this.isoDates = isoDates;
        this.rounds = rounds;
        this.readingMin = readingMin;
        this.points = points;
        this.present = present;
        this.sleepMin = sleepMin;
        this.bedtimeMinute = bedtimeMinute;
        this.wakeMinute = wakeMinute;
        this.japaStartMinute = japaStartMinute;
        this.japaEndMinute = japaEndMinute;
        this.japaMin = japaMin;

        int filled = 0;
        int sumRounds = 0;
        int best = 0;
        int sumPoints = 0;
        for (int i = 0; i < days; i++) {
            if (present[i]) {
                filled++;
                sumRounds += rounds[i];
                sumPoints += points[i];
            }
            if (rounds[i] > best) best = rounds[i];
        }
        this.daysFilled = filled;
        this.totalRounds = sumRounds;
        this.maxRounds = best;
        this.avgRounds = filled > 0 ? Math.round((float) sumRounds / filled) : 0;
        this.avgPoints10 = filled > 0 ? Math.round(10f * sumPoints / filled) : 0;

        int run = 0;
        for (int i = days - 1; i >= 0; i--) {
            if (present[i]) run++;
            else break;
        }
        this.streak = run;

        int sleepFilled = 0;
        int sumSleep = 0;
        for (int i = 0; i < days; i++) {
            if (present[i] && sleepMin[i] > 0) {
                sleepFilled++;
                sumSleep += sleepMin[i];
            }
        }
        this.sleepDays = sleepFilled;
        this.avgSleepMin = sleepFilled > 0 ? Math.round((float) sumSleep / sleepFilled) : 0;
        this.avgBedtimeMinute = averageClock(bedtimeMinute);
        this.avgWakeMinute = averageClock(wakeMinute);

        int japaFilled = 0;
        int sumJapa = 0;
        for (int i = 0; i < days; i++) {
            if (present[i] && japaMin[i] > 0) {
                japaFilled++;
                sumJapa += japaMin[i];
            }
        }
        this.japaDays = japaFilled;
        this.avgJapaMin = japaFilled > 0 ? Math.round((float) sumJapa / japaFilled) : 0;
    }

    /** Среднее время суток; смещение от полудня корректно усредняет отбой через полночь. */
    private static int averageClock(int[] values) {
        int sum = 0;
        int count = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] < 0) continue;
            int fromNoon = (values[i] - 720 + 1440) % 1440;
            sum += fromNoon;
            count++;
        }
        if (count == 0) return -1;
        int avg = Math.round((float) sum / count) % 1440;
        return (avg + 720) % 1440;
    }

    /**
     * Строит ряды за последние {@code days} дней включительно по {@code endIso}.
     */
    public static StatsData build(List<Report> reports, String endIso, int days) {
        if (days < 1) days = 1;
        Map<String, Report> byDate = new HashMap<String, Report>();
        if (reports != null) {
            for (int i = 0; i < reports.size(); i++) {
                Report r = reports.get(i);
                if (r != null && r.date != null) byDate.put(r.date, r);
            }
        }

        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat shortFmt = new SimpleDateFormat("dd.MM", Locale.US);
        Date end = parse(iso, endIso);

        String[] labels = new String[days];
        String[] isoDates = new String[days];
        int[] rounds = new int[days];
        int[] reading = new int[days];
        int[] points = new int[days];
        boolean[] present = new boolean[days];
        int[] sleepMin = new int[days];
        int[] bedtime = new int[days];
        int[] wake = new int[days];
        int[] japaStart = new int[days];
        int[] japaEnd = new int[days];
        int[] japaTime = new int[days];
        Arrays.fill(bedtime, -1);
        Arrays.fill(wake, -1);
        Arrays.fill(japaStart, -1);
        Arrays.fill(japaEnd, -1);

        Calendar c = Calendar.getInstance();
        c.setTime(end);
        c.add(Calendar.DAY_OF_YEAR, -(days - 1)); // самый старый день периода

        for (int i = 0; i < days; i++) {
            String d = iso.format(c.getTime());
            isoDates[i] = d;
            labels[i] = shortFmt.format(c.getTime());
            Report r = byDate.get(d);
            if (r != null) {
                present[i] = true;
                rounds[i] = r.rounds;
                reading[i] = r.readingMin;
                points[i] = r.checkedCount();
                if (r.bedtimeMinute >= 0 && r.bedtimeMinute < 1440) bedtime[i] = r.bedtimeMinute;
                if (r.wakeMinute >= 0 && r.wakeMinute < 1440) wake[i] = r.wakeMinute;
                if (r.japaStartMinute >= 0 && r.japaStartMinute < 1440) japaStart[i] = r.japaStartMinute;
                if (r.japaEndMinute >= 0 && r.japaEndMinute < 1440) japaEnd[i] = r.japaEndMinute;
                int japa = Report.japaDurationMinutes(r.japaStartMinute, r.japaEndMinute);
                if (japa > 0) japaTime[i] = japa;

                // Сон, закончившийся утром этого дня:
                // если сегодняшний отбой раньше подъёма (02:00 → 05:00) — он после полуночи,
                // иначе отбой предыдущего календарного дня → подъём текущего.
                Calendar prev = Calendar.getInstance();
                prev.setTime(c.getTime());
                prev.add(Calendar.DAY_OF_YEAR, -1);
                Report prevReport = byDate.get(iso.format(prev.getTime()));
                if (r.wakeMinute >= 0) {
                    int sleep = Report.daySleepDurationMinutes(
                            r.bedtimeMinute, r.wakeMinute,
                            prevReport != null ? prevReport.bedtimeMinute : -1,
                            prevReport != null ? prevReport.wakeMinute : -1);
                    if (sleep > 0) sleepMin[i] = sleep;
                }
            }
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return new StatsData(days, labels, isoDates, rounds, reading, points, present,
                sleepMin, bedtime, wake, japaStart, japaEnd, japaTime);
    }

    public static String todayIso() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    private static Date parse(SimpleDateFormat fmt, String s) {
        try {
            Date d = fmt.parse(s);
            if (d != null) return d;
        } catch (ParseException ignored) {
            // ниже — сегодняшний день
        }
        return new Date();
    }
}
