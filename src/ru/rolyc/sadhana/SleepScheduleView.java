package ru.rolyc.sadhana;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * График времени отбоя и подъёма по дням.
 * Шкала идёт от полудня до следующего полудня, чтобы ночной сон читался без разрыва в полночь.
 */
public class SleepScheduleView extends View {

    private int[] bedtime = new int[0];
    private int[] wake = new int[0];
    private String[] labels = new String[0];
    private String title = "";
    private int targetBedtime = -1;
    private int targetWake = -1;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final int WAKE_COLOR = 0xFF2E6E6A;
    private static final int TEXT_COLOR = 0xFF8A6A52;
    private int bedColor = 0xFFC1440E;

    private float density;

    public SleepScheduleView(Context ctx) {
        super(ctx);
        init();
    }

    public SleepScheduleView(Context ctx, AttributeSet attrs) {
        super(ctx, attrs);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        text.setColor(TEXT_COLOR);
        text.setTextSize(sp(9));
        grid.setColor(0xFFF2E7D3);
        grid.setStrokeWidth(dp(1));
        titlePaint.setColor(0xFF6B1F1F);
        titlePaint.setTextSize(sp(13));
        titlePaint.setFakeBoldText(true);
        linePaint.setStrokeWidth(dp(1.6f));
        linePaint.setStyle(Paint.Style.STROKE);
        targetPaint.setStrokeWidth(dp(1.3f));
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{dp(5), dp(4)}, 0));
    }

    public void setBedColor(int color) {
        this.bedColor = color;
        invalidate();
    }

    /** Пунктирные линии целей: время отбоя и подъёма; -1 — не рисовать. */
    public void setTargets(int bedtimeMinute, int wakeMinute) {
        this.targetBedtime = (bedtimeMinute >= 0 && bedtimeMinute < 1440) ? bedtimeMinute : -1;
        this.targetWake = (wakeMinute >= 0 && wakeMinute < 1440) ? wakeMinute : -1;
        invalidate();
    }

    public void setData(int[] bedtime, int[] wake, String[] labels, String title) {
        this.bedtime = bedtime != null ? bedtime : new int[0];
        this.wake = wake != null ? wake : new int[0];
        this.labels = labels != null ? labels : new String[0];
        this.title = title != null ? title : "";
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = resolveSize((int) dp(320), widthMeasureSpec);
        int h = resolveSize((int) dp(200), heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();

        canvas.drawText(title, dp(4), dp(16), titlePaint);
        drawLegend(canvas);

        int n = labels.length;
        if (n == 0 || !hasAnyTime()) {
            text.setColor(TEXT_COLOR);
            text.setTextSize(sp(9));
            canvas.drawText("нет данных о времени сна", dp(4), h / 2f, text);
            return;
        }

        float left = dp(38);
        float right = w - dp(6);
        float top = dp(30);
        float bottom = h - dp(24);
        float plotW = Math.max(1f, right - left);
        float plotH = Math.max(1f, bottom - top);

        // По умолчанию шкала от 20:00 до 08:00; если данные выходят за неё — расширяем.
        int minRel = 0;
        int maxRel = 720;
        for (int v : bedtime) {
            if (v < 0 || v >= 1440) continue;
            int rel = relativeTo20(v);
            if (rel < minRel) minRel = rel;
            if (rel > maxRel) maxRel = rel;
        }
        for (int v : wake) {
            if (v < 0 || v >= 1440) continue;
            int rel = relativeTo20(v);
            if (rel < minRel) minRel = rel;
            if (rel > maxRel) maxRel = rel;
        }
        if (targetBedtime >= 0) {
            int rel = relativeTo20(targetBedtime);
            if (rel < minRel) minRel = rel;
            if (rel > maxRel) maxRel = rel;
        }
        if (targetWake >= 0) {
            int rel = relativeTo20(targetWake);
            if (rel < minRel) minRel = rel;
            if (rel > maxRel) maxRel = rel;
        }
        int span = Math.max(1, maxRel - minRel);

        List<Integer> ticks = new ArrayList<Integer>();
        ticks.add(Integer.valueOf(minRel));
        int firstTick = (int) Math.ceil(minRel / 180.0) * 180;
        for (int t = firstTick; t < maxRel; t += 180) {
            if (t > minRel) ticks.add(Integer.valueOf(t));
        }
        ticks.add(Integer.valueOf(maxRel));
        for (int k = 0; k < ticks.size(); k++) {
            int rel = ticks.get(k).intValue();
            float y = bottom - plotH * (rel - minRel) / span;
            canvas.drawLine(left, y, right, y, grid);
            String s = clockLabel(clockFromRelative(rel));
            text.setColor(TEXT_COLOR);
            text.setTextSize(sp(9));
            float tw = text.measureText(s);
            float baseline = rel == minRel ? y - sp(1) : y + sp(3);
            canvas.drawText(s, left - dp(4) - tw, baseline, text);
        }

        float slot = plotW / n;
        float dotRadius = Math.max(dp(1.3f), Math.min(dp(2.4f), slot * 0.25f));
        drawSeries(canvas, bedtime, bedColor, left, slot, bottom, plotH,
                minRel, maxRel, dotRadius);
        drawSeries(canvas, wake, WAKE_COLOR, left, slot, bottom, plotH,
                minRel, maxRel, dotRadius);
        drawTargetLine(canvas, targetBedtime, bedColor, left, right, bottom, plotH,
                minRel, maxRel);
        drawTargetLine(canvas, targetWake, WAKE_COLOR, left, right, bottom, plotH,
                minRel, maxRel);

        int step = Math.max(1, (int) Math.ceil(n / 6.0));
        text.setColor(TEXT_COLOR);
        text.setTextSize(sp(9));
        for (int i = 0; i < n; i += step) {
            float cx = left + slot * i + slot / 2f;
            String s = i < labels.length && labels[i] != null ? labels[i] : "";
            float tw = text.measureText(s);
            canvas.drawText(s, cx - tw / 2f, bottom + sp(13), text);
        }
    }

    private void drawSeries(Canvas canvas, int[] values, int color, float left, float slot,
                            float bottom, float plotH, int minRel, int maxRel, float dotRadius) {
        boolean hasPrev = false;
        float prevX = 0f;
        float prevY = 0f;
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
        linePaint.setColor(color);
        for (int i = 0; i < values.length; i++) {
            int v = values[i];
            if (v < 0 || v >= 1440) {
                // Пропущенный день не рисуем, но линию тянем к следующей точке,
                // чтобы график оставался непрерывным линейным графиком.
                continue;
            }
            float cx = left + slot * i + slot / 2f;
            int rel = relativeTo20(v);
            float cy = bottom - plotH * (rel - minRel) / Math.max(1, maxRel - minRel);
            if (hasPrev) canvas.drawLine(prevX, prevY, cx, cy, linePaint);
            canvas.drawCircle(cx, cy, dotRadius, paint);
            prevX = cx;
            prevY = cy;
            hasPrev = true;
        }
    }

    private void drawTargetLine(Canvas canvas, int targetMinute, int color,
                                float left, float right, float bottom, float plotH,
                                int minRel, int maxRel) {
        if (targetMinute < 0 || targetMinute >= 1440) return;
        int rel = relativeTo20(targetMinute);
        if (rel < minRel || rel > maxRel) return;
        float y = bottom - plotH * (rel - minRel) / Math.max(1, maxRel - minRel);
        targetPaint.setColor(color);
        targetPaint.setAlpha(185);
        canvas.drawLine(left, y, right, y, targetPaint);
        text.setColor(color);
        text.setTextSize(sp(9));
        String s = "цель " + clockLabel(targetMinute);
        float tw = text.measureText(s);
        float ty = y - dp(3);
        if (ty < dp(30)) ty = y + sp(10);
        canvas.drawText(s, right - tw, ty, text);
        text.setColor(TEXT_COLOR);
        text.setTextSize(sp(9));
    }

    private void drawLegend(Canvas canvas) {
        float right = getWidth() - dp(6);
        text.setColor(TEXT_COLOR);
        text.setTextSize(sp(9));
        String bedLabel = "отбой";
        String wakeLabel = "подъём";
        float dot = dp(5);
        float gap = dp(4);
        float itemGap = dp(10);
        float total = dot + gap + text.measureText(bedLabel) + itemGap
                + dot + gap + text.measureText(wakeLabel);
        float x = right - total;
        float cy = dp(11);
        paint.setColor(bedColor);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawCircle(x + dot / 2f, cy, dot / 2f, paint);
        x += dot + gap;
        canvas.drawText(bedLabel, x, dp(14), text);
        x += text.measureText(bedLabel) + itemGap;
        paint.setColor(WAKE_COLOR);
        canvas.drawCircle(x + dot / 2f, cy, dot / 2f, paint);
        x += dot + gap;
        canvas.drawText(wakeLabel, x, dp(14), text);
    }

    private boolean hasAnyTime() {
        for (int v : bedtime) if (v >= 0 && v < 1440) return true;
        for (int v : wake) if (v >= 0 && v < 1440) return true;
        return false;
    }

    /** Минуты относительно 20:00: 20:00 → 0, 08:00 → 720, 19:00 → -60. */
    private int relativeTo20(int minuteOfDay) {
        if (minuteOfDay >= 720) return minuteOfDay - 1200;
        return minuteOfDay + 240;
    }

    private int clockFromRelative(int relativeMinutes) {
        int minute = (relativeMinutes + 1200) % 1440;
        return minute < 0 ? minute + 1440 : minute;
    }

    private String clockLabel(int minuteOfDay) {
        return String.format(Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60);
    }

    private float dp(float v) {
        return v * density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
