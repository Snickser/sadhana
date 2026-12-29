package ru.rolyc.sadhana;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

/** Экран графиков: круги джапы, регулярные пункты, чтение — по дням за период. */
public class StatsActivity extends Activity {

    private static final int PERIOD_DEFAULT = 30;

    private int period = PERIOD_DEFAULT;

    private ReportsDb db;
    private TextView summary;
    private BarChartView chartRounds;
    private BarChartView chartJapaTime;
    private BarChartView chartPoints;
    private BarChartView chartReading;
    private BarChartView chartSleep;
    private SleepScheduleView chartSleepSchedule;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);

        db = new ReportsDb(this);
        summary = (TextView) findViewById(R.id.statsSummary);
        chartRounds = (BarChartView) findViewById(R.id.chartRounds);
        chartJapaTime = (BarChartView) findViewById(R.id.chartJapaTime);
        chartPoints = (BarChartView) findViewById(R.id.chartPoints);
        chartReading = (BarChartView) findViewById(R.id.chartReading);
        chartSleep = (BarChartView) findViewById(R.id.chartSleep);
        chartSleepSchedule = (SleepScheduleView) findViewById(R.id.chartSleepSchedule);

        findViewById(R.id.btnStatsBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnChartTargets).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTargetsDialog();
            }
        });

        wirePeriod(R.id.btnPeriod7, 7);
        wirePeriod(R.id.btnPeriod30, 30);
        wirePeriod(R.id.btnPeriod90, 90);

        render();
    }

    private void wirePeriod(int id, final int days) {
        Button b = (Button) findViewById(id);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                period = days;
                render();
            }
        });
    }

    private void render() {
        StatsData d = StatsData.build(db.all(), StatsData.todayIso(), period);
        int targetRounds = StatsPrefs.targetRounds(this);
        int targetSleepMin = StatsPrefs.targetSleepMin(this);
        int targetReadingMin = StatsPrefs.targetReadingMin(this);
        int targetBedtime = StatsPrefs.targetBedtimeMinute(this);
        int targetWake = StatsPrefs.targetWakeMinute(this);

        chartRounds.setData(d.rounds, d.labels, d.present, targetRounds,
                "Круги джапы", "");
        chartRounds.setBarColor(ThemeManager.primaryColor(this));
        chartJapaTime.setData(d.japaMin, d.labels, d.present, 0,
                "Время джапы", "мин");
        chartJapaTime.setBarColor(0xFFA65E2E);
        chartPoints.setData(d.points, d.labels, d.present, 6,
                "Регулярные пункты", "из 6");
        chartReading.setData(d.readingMin, d.labels, d.present, targetReadingMin,
                "Чтение, минут", "мин");
        chartPoints.setBarColor(0xFF4F6B3A);
        chartReading.setBarColor(0xFF2E6E6A);
        chartSleep.setData(d.sleepMin, d.labels, d.present, targetSleepMin,
                "Сон", "ч:мин");
        chartSleep.setBarColor(0xFF5B4A8B);
        chartSleep.setDurationFormat(true);
        chartSleepSchedule.setBedColor(ThemeManager.primaryColor(this));
        chartSleepSchedule.setTargets(targetBedtime, targetWake);
        chartSleepSchedule.setData(d.bedtimeMinute, d.wakeMinute, d.labels, "Режим сна");

        highlightPeriodButtons();

        int avgPointsWhole = d.avgPoints10 / 10;
        int avgPointsFrac = d.avgPoints10 % 10;
        String avgPoints = d.daysFilled > 0
                ? avgPointsWhole + (avgPointsFrac > 0 ? "." + avgPointsFrac : "")
                : "—";

        StringBuilder sb = new StringBuilder();
        sb.append("Период: ").append(d.days).append(" дн. · заполнено ").append(d.daysFilled);
        sb.append("\nСреднее кругов: ").append(d.daysFilled > 0 ? String.valueOf(d.avgRounds) : "—");
        sb.append(" · всего: ").append(d.totalRounds);
        sb.append("\nЛучший день: ").append(d.maxRounds).append(" круг.");
        sb.append("\nСредний балл пунктов: ").append(avgPoints).append(" из 6");
        sb.append("\nПодряд до сегодня: ").append(d.streak).append(" дн.");
        if (d.sleepDays > 0) {
            sb.append("\nСредний сон: ").append(formatDuration(d.avgSleepMin))
                    .append(" · дней со сном ").append(d.sleepDays);
        } else {
            sb.append("\nСредний сон: —");
        }
        if (d.avgBedtimeMinute >= 0 || d.avgWakeMinute >= 0) {
            sb.append("\nРежим сна:");
            if (d.avgBedtimeMinute >= 0) sb.append(" отбой ").append(clockLabel(d.avgBedtimeMinute));
            if (d.avgWakeMinute >= 0) sb.append(" · подъём ").append(clockLabel(d.avgWakeMinute));
        }
        if (d.japaDays > 0) {
            sb.append("\nСреднее время джапы: ").append(formatDuration(d.avgJapaMin))
                    .append(" · дней ").append(d.japaDays);
        }
        summary.setText(sb.toString());
    }

    private void showTargetsDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_chart_targets, null);
        final EditText inRounds = (EditText) content.findViewById(R.id.inTargetRounds);
        final EditText inHours = (EditText) content.findViewById(R.id.inTargetSleepHours);
        final EditText inMinutes = (EditText) content.findViewById(R.id.inTargetSleepMinutes);
        final EditText inReadMin = (EditText) content.findViewById(R.id.inTargetReadingMin);
        final Button btnTargetBedtime = (Button) content.findViewById(R.id.btnTargetBedtime);
        final Button btnTargetWake = (Button) content.findViewById(R.id.btnTargetWake);

        int rounds = StatsPrefs.targetRounds(this);
        int sleepMin = StatsPrefs.targetSleepMin(this);
        int readingMin = StatsPrefs.targetReadingMin(this);
        final int[] targetTimes = {
                StatsPrefs.targetBedtimeMinute(this),
                StatsPrefs.targetWakeMinute(this)
        };
        inRounds.setText(String.valueOf(rounds));
        inHours.setText(String.valueOf(sleepMin / 60));
        inMinutes.setText(String.valueOf(sleepMin % 60));
        inReadMin.setText(String.valueOf(readingMin));
        btnTargetBedtime.setText("Отбой: " + clockLabel(targetTimes[0]));
        btnTargetWake.setText("Подъём: " + clockLabel(targetTimes[1]));

        btnTargetBedtime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new TimePickerDialog(StatsActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minuteOfHour) {
                        targetTimes[0] = hourOfDay * 60 + minuteOfHour;
                        btnTargetBedtime.setText("Отбой: " + clockLabel(targetTimes[0]));
                    }
                }, targetTimes[0] / 60, targetTimes[0] % 60, true).show();
            }
        });
        btnTargetWake.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new TimePickerDialog(StatsActivity.this, new TimePickerDialog.OnTimeSetListener() {
                    @Override
                    public void onTimeSet(android.widget.TimePicker view, int hourOfDay, int minuteOfHour) {
                        targetTimes[1] = hourOfDay * 60 + minuteOfHour;
                        btnTargetWake.setText("Подъём: " + clockLabel(targetTimes[1]));
                    }
                }, targetTimes[1] / 60, targetTimes[1] % 60, true).show();
            }
        });

        new AlertDialog.Builder(this)
                .setTitle("Цели")
                .setView(content)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int newRounds = ChartTargets.rounds(
                                Num.parse(inRounds.getText().toString()));
                        int hours = Num.clamp(Num.parse(inHours.getText().toString()), 0, 24);
                        int minutes = Num.clamp(Num.parse(inMinutes.getText().toString()), 0, 59);
                        int newSleep = ChartTargets.sleepMinutes(hours, minutes);
                        int newReading = ChartTargets.readingMinutes(
                                Num.parse(inReadMin.getText().toString()));
                        int newBedtime = ChartTargets.bedtimeMinute(targetTimes[0]);
                        int newWake = ChartTargets.wakeMinute(targetTimes[1]);
                        StatsPrefs.saveTargets(StatsActivity.this, newRounds, newSleep, newReading,
                                newBedtime, newWake);
                        render();
                    }
                })
                .show();
    }

    private String formatDuration(int totalMinutes) {
        if (totalMinutes < 60) return totalMinutes + " мин";
        return (totalMinutes / 60) + " ч "
                + String.format(java.util.Locale.US, "%02d", totalMinutes % 60) + " мин";
    }

    private String clockLabel(int minuteOfDay) {
        return String.format(java.util.Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    private void highlightPeriodButtons() {
        int[] ids = {R.id.btnPeriod7, R.id.btnPeriod30, R.id.btnPeriod90};
        int[] days = {7, 30, 90};
        int activeColor = ThemeManager.primaryColor(this);
        int inactiveColor = 0xFFF7E9CE;
        for (int i = 0; i < ids.length; i++) {
            Button b = (Button) findViewById(ids[i]);
            boolean active = days[i] == period;
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    active ? activeColor : inactiveColor));
            b.setTextColor(active ? 0xFFFFFFFF : 0xFF6B1F1F);
        }
    }
}
