package ru.rolyc.sadhana;

/**
 * Один отчёт по личной садхане за календарный день.
 * Чистый Java без зависимостей от Android — чтобы логику можно было тестировать на JVM.
 */
public class Report {

    public static final int TARGET_ROUNDS = 16;

    public String date = "";        // yyyy-MM-dd
    public int rounds = 0;          // круги джапы
    public int readingMin = 0;      // чтение, минут
    public boolean wakeEarly = false;    // подъём до 5:00
    public boolean sleepEarly = false;   // отбой до 22:00
    public int bedtimeMinute = -1;       // отбой в этот календарный день; -1 — не задан
    public int wakeMinute = -1;          // подъём в этот календарный день; -1 — не задан
    public int japaStartMinute = -1;     // начало джапы, минуты от полуночи; -1 — не задано
    public int japaEndMinute = -1;       // конец джапы, минуты от полуночи; -1 — не задано

    /**
     * Длительность джапы между началом и концом.
     * Если конец раньше начала, считается переход через полночь.
     * -1, если время не задано; 0, если начало и конец совпали.
     */
    public static int japaDurationMinutes(int startMinute, int endMinute) {
        if (startMinute < 0 || startMinute >= 1440
                || endMinute < 0 || endMinute >= 1440) return -1;
        int d = endMinute - startMinute;
        if (d < 0) d += 1440;
        return d;
    }

    /**
     * Длительность сна от отбоя до подъёма.
     * Если подъём по времени не позже отбоя, считается переход через полночь.
     * -1, если одно из значений не задано.
     */
    public static int sleepDurationMinutes(int bedtimeMinute, int wakeMinute) {
        if (bedtimeMinute < 0 || bedtimeMinute >= 1440
                || wakeMinute < 0 || wakeMinute >= 1440) return -1;
        int d = wakeMinute - bedtimeMinute;
        if (d <= 0) d += 1440;
        return d;
    }

    /**
     * Сон, закончившийся подъёмом в этот календарный день.
     * Отбой всегда берётся из предыдущего дня; если время отбоя позже полуночи
     * (например, 02:00 → 05:00), переход суток учитывается в длительности.
     */
    public static int daySleepDurationMinutes(int prevBedtimeMinute, int wakeMinute) {
        return sleepDurationMinutes(prevBedtimeMinute, wakeMinute);
    }

    /** Отбой до 22:00: вечернее время, а не ночные часы после полуночи. */
    public static boolean isEarlyBedtime(int bedtimeMinute) {
        return bedtimeMinute >= 12 * 60 && bedtimeMinute <= 22 * 60;
    }
    public boolean mangalaArati = false; // мангала-арати
    public boolean lecture = false;      // лекция / класс
    public boolean prasadam = false;     // только прасад
    public boolean serviceDone = false;  // служение (регулярный пункт)
    public String service = "";     // служение, подробности
    public String notes = "";       // заметки
    public long updatedAt = 0L;     // время последнего изменения, millis

    public Report() {
    }

    /** Сколько из шести регулярных пунктов отмечено. */
    public int checkedCount() {
        int n = 0;
        if (wakeEarly) n++;
        if (sleepEarly) n++;
        if (mangalaArati) n++;
        if (lecture) n++;
        if (prasadam) n++;
        if (serviceDone) n++;
        return n;
    }

    /** Простой балл дня: круги до цели + отмеченные пункты. */
    public int score() {
        int s = checkedCount();
        if (rounds >= TARGET_ROUNDS) s++;
        if (readingMin > 0) s++;
        return s; // максимум 8
    }

    public Report copy() {
        Report r = new Report();
        r.date = date;
        r.rounds = rounds;
        r.readingMin = readingMin;
        r.wakeEarly = wakeEarly;
        r.sleepEarly = sleepEarly;
        r.bedtimeMinute = bedtimeMinute;
        r.wakeMinute = wakeMinute;
        r.japaStartMinute = japaStartMinute;
        r.japaEndMinute = japaEndMinute;
        r.mangalaArati = mangalaArati;
        r.lecture = lecture;
        r.prasadam = prasadam;
        r.serviceDone = serviceDone;
        r.service = service;
        r.notes = notes;
        r.updatedAt = updatedAt;
        return r;
    }
}
