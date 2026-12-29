package ru.rolyc.sadhana;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Локальная база отчётов (SQLite, без сети). */
public class ReportsDb extends SQLiteOpenHelper {

    private static final String DB_NAME = "sadhana.db";
    private static final int DB_VERSION = 4;
    public static final String TABLE = "reports";

    public ReportsDb(Context ctx) {
        super(ctx.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " ("
                + "_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "date TEXT NOT NULL UNIQUE,"
                + "rounds INTEGER NOT NULL DEFAULT 0,"
                + "reading_min INTEGER NOT NULL DEFAULT 0,"
                + "wake_early INTEGER NOT NULL DEFAULT 0,"
                + "sleep_early INTEGER NOT NULL DEFAULT 0,"
                + "bedtime_minute INTEGER NOT NULL DEFAULT -1,"
                + "wake_minute INTEGER NOT NULL DEFAULT -1,"
                + "japa_start_minute INTEGER NOT NULL DEFAULT -1,"
                + "japa_end_minute INTEGER NOT NULL DEFAULT -1,"
                + "mangala_arati INTEGER NOT NULL DEFAULT 0,"
                + "lecture INTEGER NOT NULL DEFAULT 0,"
                + "prasadam INTEGER NOT NULL DEFAULT 0,"
                + "service_done INTEGER NOT NULL DEFAULT 0,"
                + "service TEXT NOT NULL DEFAULT '',"
                + "notes TEXT NOT NULL DEFAULT '',"
                + "updated_at INTEGER NOT NULL DEFAULT 0)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN bedtime_minute INTEGER NOT NULL DEFAULT -1");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN wake_minute INTEGER NOT NULL DEFAULT -1");
        }
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN service_done INTEGER NOT NULL DEFAULT 0");
            // Раньше служение отмечалось только текстом — считаем такие записи выполненными.
            db.execSQL("UPDATE " + TABLE + " SET service_done = 1 WHERE TRIM(service) <> ''");
        }
        if (oldVersion < 4) {
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN japa_start_minute INTEGER NOT NULL DEFAULT -1");
            db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN japa_end_minute INTEGER NOT NULL DEFAULT -1");
        }
    }

    /** Все отчёты, свежие сверху. */
    public List<Report> all() {
        List<Report> out = new ArrayList<Report>();
        Cursor c = getReadableDatabase().query(TABLE, null, null, null, null, null, "date DESC");
        try {
            while (c.moveToNext()) out.add(read(c));
        } finally {
            c.close();
        }
        return out;
    }

    public Report byDate(String date) {
        Cursor c = getReadableDatabase().query(TABLE, null, "date=?", new String[]{date}, null, null, null, "1");
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    /** Последний отчёт строго раньше указанной даты — из него заполняется новый день. */
    public Report previousBefore(String date) {
        Cursor c = getReadableDatabase().query(TABLE, null, "date<?", new String[]{date},
                null, null, "date DESC", "1");
        try {
            return c.moveToFirst() ? read(c) : null;
        } finally {
            c.close();
        }
    }

    public int count() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM " + TABLE, null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    /** Вставка или замена записи за ту же дату. */
    public void upsert(Report r) {
        if (r.updatedAt <= 0) r.updatedAt = System.currentTimeMillis();
        ContentValues cv = new ContentValues();
        cv.put("date", r.date);
        cv.put("rounds", r.rounds);
        cv.put("reading_min", r.readingMin);
        cv.put("wake_early", r.wakeEarly ? 1 : 0);
        cv.put("sleep_early", r.sleepEarly ? 1 : 0);
        cv.put("bedtime_minute", r.bedtimeMinute);
        cv.put("wake_minute", r.wakeMinute);
        cv.put("japa_start_minute", r.japaStartMinute);
        cv.put("japa_end_minute", r.japaEndMinute);
        cv.put("mangala_arati", r.mangalaArati ? 1 : 0);
        cv.put("lecture", r.lecture ? 1 : 0);
        cv.put("prasadam", r.prasadam ? 1 : 0);
        cv.put("service_done", r.serviceDone ? 1 : 0);
        cv.put("service", r.service == null ? "" : r.service);
        cv.put("notes", r.notes == null ? "" : r.notes);
        cv.put("updated_at", r.updatedAt);
        long id = getWritableDatabase().insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        if (id == -1) throw new IllegalStateException("Не удалось записать отчёт в базу");
    }

    /** Сохранение и перенос на другую дату — одной транзакцией. */
    public void saveReport(Report r, String sourceDate) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            upsert(r);
            if (byDate(r.date) == null) throw new IllegalStateException("Запись не сохранена");
            if (sourceDate != null && !sourceDate.equals(r.date)) delete(sourceDate);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Импорт одной записи: не затирает более свежую локальную версию.
     *
     * @return "new" — добавлено, "updated" — заменено, "skipped" — пропущено
     */
    public String importOne(Report r) {
        Report existing = byDate(r.date);
        if (existing == null) {
            upsert(r);
            return "new";
        }
        long incoming = r.updatedAt;
        if (incoming > 0 && existing.updatedAt > 0 && incoming < existing.updatedAt) {
            return "skipped";
        }
        upsert(r);
        return "updated";
    }

    /** Импорт целиком или откат при ошибке. */
    public int[] importAll(List<Report> reports) {
        SQLiteDatabase db = getWritableDatabase();
        int[] counts = new int[3];
        db.beginTransaction();
        try {
            for (Report r : reports) {
                if (r.updatedAt <= 0) r.updatedAt = System.currentTimeMillis();
                String result = importOne(r);
                if ("new".equals(result)) counts[0]++;
                else if ("updated".equals(result)) counts[1]++;
                else counts[2]++;
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return counts;
    }

    public void delete(String date) {
        getWritableDatabase().delete(TABLE, "date=?", new String[]{date});
    }

    /** Удаляет все отчёты. Возвращает число удалённых строк. */
    public int deleteAll() {
        return getWritableDatabase().delete(TABLE, "1", null);
    }

    private Report read(Cursor c) {
        Report r = new Report();
        r.date = c.getString(c.getColumnIndexOrThrow("date"));
        r.rounds = c.getInt(c.getColumnIndexOrThrow("rounds"));
        r.readingMin = c.getInt(c.getColumnIndexOrThrow("reading_min"));
        r.wakeEarly = c.getInt(c.getColumnIndexOrThrow("wake_early")) != 0;
        r.sleepEarly = c.getInt(c.getColumnIndexOrThrow("sleep_early")) != 0;
        r.bedtimeMinute = c.getColumnIndex("bedtime_minute") >= 0
                ? c.getInt(c.getColumnIndexOrThrow("bedtime_minute")) : -1;
        r.wakeMinute = c.getColumnIndex("wake_minute") >= 0
                ? c.getInt(c.getColumnIndexOrThrow("wake_minute")) : -1;
        r.japaStartMinute = c.getColumnIndex("japa_start_minute") >= 0
                ? c.getInt(c.getColumnIndexOrThrow("japa_start_minute")) : -1;
        r.japaEndMinute = c.getColumnIndex("japa_end_minute") >= 0
                ? c.getInt(c.getColumnIndexOrThrow("japa_end_minute")) : -1;
        r.mangalaArati = c.getInt(c.getColumnIndexOrThrow("mangala_arati")) != 0;
        r.lecture = c.getInt(c.getColumnIndexOrThrow("lecture")) != 0;
        r.prasadam = c.getInt(c.getColumnIndexOrThrow("prasadam")) != 0;
        r.service = c.getString(c.getColumnIndexOrThrow("service"));
        int serviceDoneIdx = c.getColumnIndex("service_done");
        if (serviceDoneIdx >= 0) {
            r.serviceDone = c.getInt(serviceDoneIdx) != 0;
        } else {
            r.serviceDone = r.service != null && r.service.trim().length() > 0;
        }
        r.notes = c.getString(c.getColumnIndexOrThrow("notes"));
        r.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return r;
    }
}
