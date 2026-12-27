package ru.rolyc.sadhana;

import android.app.Activity;
import android.app.AlertDialog;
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
    private BarChartView chartPoints;
    private BarChartView chartReading;
    private BarChartView chartSleep;
    private SleepScheduleView chartSleepSchedule;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);

        db = new ReportsDb(this);
        summary = (TextView) findViewById(R.id.statsSummary);
        chartRounds = (BarChartView) findViewById(R.id.chartRounds);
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

        chartRounds.setData(d.rounds, d.labels, d.present, targetRounds,
                "Круги джапы", "");
        chartPoints.setData(d.points, d.labels, d.present, 5,
                "Регулярные пункты", "из 5");
        chartReading.setData(d.readingMin, d.labels, d.present, targetReadingMin,
                "Чтение, минут", "мин");
        chartPoints.setBarColor(0xFF4F6B3A);
        chartReading.setBarColor(0xFF2E6E6A);
        chartSleep.setData(d.sleepMin, d.labels, d.present, targetSleepMin,
                "Сон", "ч:мин");
        chartSleep.setBarColor(0xFF5B4A8B);
        chartSleep.setDurationFormat(true);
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
        sb.append("\nСредний балл пунктов: ").append(avgPoints).append(" из 5");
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
        summary.setText(sb.toString());
    }

    private void showTargetsDialog() {
        View content = getLayoutInflater().inflate(R.layout.dialog_chart_targets, null);
        final EditText inRounds = (EditText) content.findViewById(R.id.inTargetRounds);
        final EditText inHours = (EditText) content.findViewById(R.id.inTargetSleepHours);
        final EditText inMinutes = (EditText) content.findViewById(R.id.inTargetSleepMinutes);
        final EditText inReadHours = (EditText) content.findViewById(R.id.inTargetReadingHours);
        final EditText inReadMinutes = (EditText) content.findViewById(R.id.inTargetReadingMinutes);

        int rounds = StatsPrefs.targetRounds(this);
        int sleepMin = StatsPrefs.targetSleepMin(this);
        int readingMin = StatsPrefs.targetReadingMin(this);
        inRounds.setText(String.valueOf(rounds));
        inHours.setText(String.valueOf(sleepMin / 60));
        inMinutes.setText(String.valueOf(sleepMin % 60));
        inReadHours.setText(String.valueOf(readingMin / 60));
        inReadMinutes.setText(String.valueOf(readingMin % 60));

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
                        int readHours = Num.clamp(Num.parse(inReadHours.getText().toString()), 0, 24);
                        int readMinutes = Num.clamp(Num.parse(inReadMinutes.getText().toString()), 0, 59);
                        int newReading = ChartTargets.readingMinutes(readHours, readMinutes);
                        StatsPrefs.saveTargets(StatsActivity.this, newRounds, newSleep, newReading);
                        render();
                    }
                })
                .show();
    }

    private String formatDuration(int totalMinutes) {
        return (totalMinutes / 60) + " ч "
                + String.format(java.util.Locale.US, "%02d", totalMinutes % 60) + " мин";
    }

    private String clockLabel(int minuteOfDay) {
        return String.format(java.util.Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    private void highlightPeriodButtons() {
        int[] ids = {R.id.btnPeriod7, R.id.btnPeriod30, R.id.btnPeriod90};
        int[] days = {7, 30, 90};
        for (int i = 0; i < ids.length; i++) {
            Button b = (Button) findViewById(ids[i]);
            boolean active = days[i] == period;
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                    active ? 0xFFC1440E : 0xFFF7E9CE));
            b.setTextColor(active ? 0xFFFFFFFF : 0xFF6B1F1F);
        }
    }
}
