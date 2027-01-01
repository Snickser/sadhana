package ru.rolyc.sadhana;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Заполнение отчёта за один день. */
public class EditActivity extends Activity {

    public static final String EXTRA_DATE = "date";

    private ReportsDb db;
    private String date;
    private String originalDate;

    private TextView dateView;
    private EditText inRounds;
    private EditText inReading;
    private EditText inService;
    private EditText inNotes;
    private Button btnBedtime;
    private Button btnWakeTime;
    private Button btnJapaStart;
    private Button btnJapaEnd;
    private Button btnClearJapa;
    private TextView sleepDuration;
    private TextView japaDuration;
    private CheckBox cbArati;
    private CheckBox cbLecture;
    private CheckBox cbPrasadam;
    private CheckBox cbService;
    private Button btnDelete;

    private final SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat human = new SimpleDateFormat("d MMMM yyyy, EEEE", new Locale("ru", "RU"));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit);

        db = new ReportsDb(this);
        String extra = getIntent().getStringExtra(EXTRA_DATE);
        date = (extra != null && ReportJson.isIsoDate(extra)) ? extra : iso.format(new Date());
        if (savedInstanceState != null) {
            date = savedInstanceState.getString("selectedDate", date);
            originalDate = savedInstanceState.getString("originalDate", date);
            editingExisting = savedInstanceState.getBoolean("editingExisting");
            bedtimeMinute = savedInstanceState.getInt("bedtimeMinute", -1);
            wakeMinute = savedInstanceState.getInt("wakeMinute", -1);
            japaStartMinute = savedInstanceState.getInt("japaStartMinute", -1);
            japaEndMinute = savedInstanceState.getInt("japaEndMinute", -1);
            legacySleepEarly = savedInstanceState.getBoolean("legacySleepEarly", false);
            legacyWakeEarly = savedInstanceState.getBoolean("legacyWakeEarly", false);
        } else {
            originalDate = date;
        }

        dateView = (TextView) findViewById(R.id.editDate);
        inRounds = (EditText) findViewById(R.id.inRounds);
        inReading = (EditText) findViewById(R.id.inReading);
        wireReadingButtons();
        btnJapaStart = (Button) findViewById(R.id.btnJapaStart);
        btnJapaEnd = (Button) findViewById(R.id.btnJapaEnd);
        japaDuration = (TextView) findViewById(R.id.japaDuration);
        btnClearJapa = (Button) findViewById(R.id.btnClearJapa);
        btnJapaStart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickJapaTime(true); }
        });
        btnJapaEnd.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickJapaTime(false); }
        });
        btnClearJapa.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                japaStartMinute = -1;
                japaEndMinute = -1;
                renderJapa();
            }
        });
        renderJapa();
        inService = (EditText) findViewById(R.id.inService);
        inNotes = (EditText) findViewById(R.id.inNotes);
        btnBedtime = (Button) findViewById(R.id.btnBedtime);
        btnWakeTime = (Button) findViewById(R.id.btnWakeTime);
        sleepDuration = (TextView) findViewById(R.id.sleepDuration);
        Button clearSleep = (Button) findViewById(R.id.btnClearSleep);
        btnBedtime.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSleepTime(true); }
        });
        btnWakeTime.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { pickSleepTime(false); }
        });
        clearSleep.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                bedtimeMinute = -1;
                wakeMinute = -1;
                legacySleepEarly = false;
                legacyWakeEarly = false;
                renderSleep();
            }
        });
        renderSleep();
        cbArati = (CheckBox) findViewById(R.id.cbArati);
        cbLecture = (CheckBox) findViewById(R.id.cbLecture);
        cbPrasadam = (CheckBox) findViewById(R.id.cbPrasadam);
        cbService = (CheckBox) findViewById(R.id.cbService);
        btnDelete = (Button) findViewById(R.id.btnDelete);

        Button pick = (Button) findViewById(R.id.btnPickDate);
        pick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickDate();
            }
        });

        View back = findViewById(R.id.btnBack);
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        Button save = (Button) findViewById(R.id.btnSave);
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });

        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmDelete();
            }
        });

        wireRoundsButtons();

        if (savedInstanceState == null) {
            editingExisting = db.byDate(originalDate) != null;
            load();
        } else {
            btnDelete.setVisibility(editingExisting ? View.VISIBLE : View.GONE);
            updateDateLabel();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("selectedDate", date);
        out.putString("originalDate", originalDate);
        out.putBoolean("editingExisting", editingExisting);
        out.putInt("bedtimeMinute", bedtimeMinute);
        out.putInt("wakeMinute", wakeMinute);
        out.putInt("japaStartMinute", japaStartMinute);
        out.putInt("japaEndMinute", japaEndMinute);
        out.putBoolean("legacySleepEarly", legacySleepEarly);
        out.putBoolean("legacyWakeEarly", legacyWakeEarly);
    }

    private boolean editingExisting;
    private int bedtimeMinute = -1;
    private int wakeMinute = -1;
    private int japaStartMinute = -1;
    private int japaEndMinute = -1;
    private boolean legacySleepEarly;
    private boolean legacyWakeEarly;

    /** Кнопки вокруг поля кругов. */
    private void wireRoundsButtons() {
        Button minus = (Button) findViewById(R.id.btnRoundsMinus);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepRounds(-1);
            }
        });

        Button plus = (Button) findViewById(R.id.btnRoundsPlus);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stepRounds(1);
            }
        });

        int[] ids = {R.id.btnR4, R.id.btnR8, R.id.btnR16, R.id.btnR20, R.id.btnR25};
        int[] values = {4, 8, 16, 20, 25};
        for (int i = 0; i < ids.length; i++) {
            final int value = values[i];
            findViewById(ids[i]).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setRounds(value);
                }
            });
        }
    }

    private void wireReadingButtons() {
        View minus = findViewById(R.id.btnReadingMinus);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stepReading(-1); }
        });
        View plus = findViewById(R.id.btnReadingPlus);
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { stepReading(1); }
        });
        int[] ids = {R.id.btnRead0, R.id.btnRead15, R.id.btnRead30, R.id.btnRead60, R.id.btnRead90, R.id.btnRead120};
        int[] values = {0, 15, 30, 60, 90, 120};
        for (int i = 0; i < ids.length; i++) {
            final int value = values[i];
            findViewById(ids[i]).setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    setReading(value);
                }
            });
        }
    }

    private void stepReading(int delta) {
        setReading(Num.minutes(inReading.getText().toString()) + delta);
    }

    private void setReading(int value) {
        int v = Num.clamp(value, 0, Num.MAX_MINUTES);
        inReading.setText(Num.field(v));
        inReading.setSelection(inReading.getText().length());
    }

    private void stepRounds(int delta) {
        setRounds(Num.rounds(inRounds.getText().toString()) + delta);
    }

    private void setRounds(int value) {
        int v = Num.clamp(value, 0, Num.MAX_ROUNDS);
        inRounds.setText(Num.field(v));
        inRounds.setSelection(inRounds.getText().length());
    }

    private void load() {
        Report r = db.byDate(date);
        if (r != null) {
            fillForm(r, true);
            btnDelete.setVisibility(View.VISIBLE);
        } else {
            // Новый день: берём данные последнего отчёта, чтобы не заполнять с нуля.
            Report prev = db.previousBefore(date);
            if (prev != null) {
                fillForm(prev, false);
                // Время сна относится к фактическому дню, поэтому из прошлого дня его не переносим.
                bedtimeMinute = -1;
                wakeMinute = -1;
                legacySleepEarly = false;
                legacyWakeEarly = false;
                renderSleep();
                japaStartMinute = -1;
                japaEndMinute = -1;
                renderJapa();
                if (prev.rounds <= 0) inRounds.setText(String.valueOf(Report.TARGET_ROUNDS));
                Toast.makeText(this, "Поля заполнены из отчёта за " + shortDate(prev.date),
                        Toast.LENGTH_LONG).show();
            } else {
                bedtimeMinute = -1;
                wakeMinute = -1;
                legacySleepEarly = false;
                legacyWakeEarly = false;
                renderSleep();
                japaStartMinute = -1;
                japaEndMinute = -1;
                renderJapa();
                // Самый первый отчёт: подставляем цель по кругам, чтобы «пусто» не значило 0.
                inRounds.setText(String.valueOf(Report.TARGET_ROUNDS));
                inReading.setText("60");
                cbArati.setChecked(false);
                cbLecture.setChecked(false);
                cbPrasadam.setChecked(false);
                cbService.setChecked(false);
                inService.setText("");
                inNotes.setText("");
            }
            btnDelete.setVisibility(View.GONE);
        }
        updateDateLabel();
    }

    /** Переносит значения отчёта в форму. Заметки — только когда это тот же день. */
    private void fillForm(Report r, boolean withNotes) {
        inRounds.setText(Num.field(r.rounds));
        inReading.setText(Num.field(r.readingMin));
        bedtimeMinute = r.bedtimeMinute;
        wakeMinute = r.wakeMinute;
        japaStartMinute = r.japaStartMinute;
        japaEndMinute = r.japaEndMinute;
        legacySleepEarly = r.sleepEarly && bedtimeMinute < 0;
        legacyWakeEarly = r.wakeEarly && wakeMinute < 0;
        renderSleep();
        renderJapa();
        cbArati.setChecked(r.mangalaArati);
        cbLecture.setChecked(r.lecture);
        cbPrasadam.setChecked(r.prasadam);
        cbService.setChecked(r.serviceDone);
        inService.setText(r.service);
        inNotes.setText(withNotes ? r.notes : "");
    }

    private String shortDate(String isoDate) {
        return new SimpleDateFormat("d MMMM", new Locale("ru", "RU")).format(parseIso(isoDate));
    }

    private void updateDateLabel() {
        dateView.setText(human.format(parseIso(date)));
    }

    private void pickSleepTime(final boolean bedtime) {
        int current = bedtime ? bedtimeMinute : wakeMinute;
        int hour = current >= 0 ? current / 60 : (bedtime ? 22 : 5);
        int minute = current >= 0 ? current % 60 : 0;
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minuteOfHour) {
                int value = hourOfDay * 60 + minuteOfHour;
                if (bedtime) {
                    bedtimeMinute = value;
                    legacySleepEarly = false;
                } else {
                    wakeMinute = value;
                    legacyWakeEarly = false;
                }
                renderSleep();
            }
        }, hour, minute, true).show();
    }

    private void pickJapaTime(final boolean start) {
        int current = start ? japaStartMinute : japaEndMinute;
        int hour, minute;
        if (current >= 0) {
            hour = current / 60;
            minute = current % 60;
        } else if (start) {
            Calendar now = Calendar.getInstance();
            hour = now.get(Calendar.HOUR_OF_DAY);
            minute = (now.get(Calendar.MINUTE) / 5) * 5;
        } else if (japaStartMinute >= 0) {
            int suggested = (japaStartMinute + 90) % 1440;
            hour = suggested / 60;
            minute = suggested % 60;
        } else {
            hour = 6;
            minute = 30;
        }
        new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minuteOfHour) {
                int value = hourOfDay * 60 + minuteOfHour;
                if (start) japaStartMinute = value;
                else japaEndMinute = value;
                renderJapa();
            }
        }, hour, minute, true).show();
    }

    private void renderJapa() {
        if (btnJapaStart == null || btnJapaEnd == null || japaDuration == null) return;
        btnJapaStart.setText("Начало: " + (japaStartMinute < 0 ? "—" : timeLabel(japaStartMinute)));
        btnJapaEnd.setText("Конец: " + (japaEndMinute < 0 ? "—" : timeLabel(japaEndMinute)));
        int duration = Report.japaDurationMinutes(japaStartMinute, japaEndMinute);
        if (duration <= 0) japaDuration.setText("Время джапы: —");
        else japaDuration.setText("Время джапы: " + japaSpanLabel(duration));
        if (btnClearJapa != null) {
            btnClearJapa.setVisibility(japaStartMinute >= 0 || japaEndMinute >= 0
                    ? View.VISIBLE : View.GONE);
        }
    }

    private String japaSpanLabel(int totalMinutes) {
        if (totalMinutes < 60) return totalMinutes + " мин";
        return (totalMinutes / 60) + " ч " + String.format(Locale.US, "%02d", totalMinutes % 60) + " мин";
    }

    private void renderSleep() {
        if (btnBedtime == null || btnWakeTime == null || sleepDuration == null) return;
        btnBedtime.setText("Отбой: " + (bedtimeMinute < 0 ? "—" : timeLabel(bedtimeMinute)));
        btnWakeTime.setText("Подъём: " + (wakeMinute < 0 ? "—" : timeLabel(wakeMinute)));
        int duration = previousNightSleepMinutes();
        if (duration < 0) sleepDuration.setText("Сон за прошедшую ночь: —");
        else sleepDuration.setText("Сон за прошедшую ночь: " + (duration / 60) + " ч "
                + String.format(Locale.US, "%02d", duration % 60) + " мин");
    }

    /** Сон, закончившийся утром этого дня: свой отбой после полуночи или отбой прошлого дня. */
    private int previousNightSleepMinutes() {
        Calendar prev = Calendar.getInstance();
        prev.setTime(parseIso(date));
        prev.add(Calendar.DAY_OF_YEAR, -1);
        Report r = db.byDate(iso.format(prev.getTime()));
        return Report.daySleepDurationMinutes(bedtimeMinute, wakeMinute,
                r != null ? r.bedtimeMinute : -1,
                r != null ? r.wakeMinute : -1);
    }

    private String timeLabel(int minuteOfDay) {
        return String.format(Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        c.setTime(parseIso(date));
        DatePickerDialog dlg = new DatePickerDialog(this, new DatePickerDialog.OnDateSetListener() {
            @Override
            public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                Calendar picked = Calendar.getInstance();
                picked.set(year, month, dayOfMonth);
                date = iso.format(picked.getTime());
                updateDateLabel();
                renderSleep();
            }
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dlg.show();
    }

    private void save() {
        final Report r = collect();
        if (!date.equals(originalDate) && db.byDate(date) != null) {
            new AlertDialog.Builder(this)
                    .setTitle("Запись уже есть")
                    .setMessage("За " + human.format(parseIso(date)) + " отчёт уже существует. Заменить его?")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Заменить", new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            persist(r);
                        }
                    })
                    .show();
            return;
        }
        persist(r);
    }

    private void persist(Report r) {
        r.updatedAt = System.currentTimeMillis();
        try {
            db.saveReport(r, editingExisting ? originalDate : null);
        } catch (RuntimeException e) {
            new AlertDialog.Builder(this).setTitle("Не удалось сохранить")
                    .setMessage(e.getMessage()).setPositiveButton("ОК", null).show();
            return;
        }

        // Проверяем не форму, а то, что реально легло в базу.
        Report stored = db.byDate(r.date);
        if (stored == null) {
            new AlertDialog.Builder(this)
                    .setTitle("Не сохранилось")
                    .setMessage("Запись не найдена в базе после сохранения. Попробуйте ещё раз.")
                    .setPositiveButton("ОК", null)
                    .show();
            return;
        }
        Toast.makeText(this,
                "Сохранено: " + stored.rounds + " кругов, " + stored.readingMin + " мин · "
                        + human.format(parseIso(stored.date)),
                Toast.LENGTH_LONG).show();
        finish();
    }

    private Report collect() {
        Report r = new Report();
        r.date = date;
        r.rounds = Num.rounds(inRounds.getText().toString());
        r.readingMin = Num.minutes(inReading.getText().toString());
        r.bedtimeMinute = bedtimeMinute;
        r.wakeMinute = wakeMinute;
        r.japaStartMinute = japaStartMinute;
        r.japaEndMinute = japaEndMinute;
        r.wakeEarly = wakeMinute >= 0 && wakeMinute <= 300;
        r.sleepEarly = Report.isEarlyBedtime(bedtimeMinute);
        if (legacyWakeEarly) r.wakeEarly = true;
        if (legacySleepEarly) r.sleepEarly = true;
        r.mangalaArati = cbArati.isChecked();
        r.lecture = cbLecture.isChecked();
        r.prasadam = cbPrasadam.isChecked();
        r.serviceDone = cbService.isChecked();
        r.service = inService.getText().toString().trim();
        r.notes = inNotes.getText().toString().trim();
        return r;
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle("Удалить отчёт?")
                .setMessage(human.format(parseIso(originalDate)))
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        db.delete(originalDate);
                        finish();
                    }
                })
                .show();
    }

    private Date parseIso(String s) {
        try {
            Date d = iso.parse(s);
            return d != null ? d : new Date();
        } catch (Exception e) {
            return new Date();
        }
    }
}
