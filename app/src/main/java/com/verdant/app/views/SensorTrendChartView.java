package com.verdant.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.verdant.app.R;
import com.verdant.app.utils.FormatUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight native Canvas line chart for persisted historical sensor readings.
 * Preserves null/invalid sensor gaps without substituting zero values.
 */
public class SensorTrendChartView extends View {

    public static class DataPoint {
        public final long timestamp;
        @Nullable
        public final Double value;

        public DataPoint(long timestamp, @Nullable Double value) {
            this.timestamp = timestamp;
            this.value = value;
        }
    }

    private final List<DataPoint> points = new ArrayList<>();
    private String unit = "";

    private Paint linePaint;
    private Paint fillPaint;
    private Paint dotPaint;
    private Paint gridPaint;
    private Paint textPaint;
    private Paint emptyTextPaint;

    public SensorTrendChartView(Context context) {
        super(context);
        init(context);
    }

    public SensorTrendChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SensorTrendChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;

        linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.5f * density);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setColor(ContextCompat.getColor(context, R.color.verdant_blue));

        fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setStyle(Paint.Style.FILL);

        dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(ContextCompat.getColor(context, R.color.verdant_blue));

        gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f * density);
        gridPaint.setColor(ContextCompat.getColor(context, R.color.verdant_border));
        gridPaint.setPathEffect(new DashPathEffect(new float[]{4f * density, 4f * density}, 0));

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(ContextCompat.getColor(context, R.color.verdant_text_muted));
        textPaint.setTextSize(10.5f * density);

        emptyTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        emptyTextPaint.setColor(ContextCompat.getColor(context, R.color.verdant_text_muted));
        emptyTextPaint.setTextSize(12.5f * density);
        emptyTextPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(List<DataPoint> newPoints, String unitLabel) {
        this.points.clear();
        if (newPoints != null) {
            this.points.addAll(newPoints);
        }
        this.unit = unitLabel != null ? unitLabel : "";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float padLeft = 44f * density;
        float padRight = 14f * density;
        float padTop = 14f * density;
        float padBottom = 26f * density;

        float chartW = width - padLeft - padRight;
        float chartH = height - padTop - padBottom;
        if (chartW <= 0 || chartH <= 0) {
            return;
        }

        int validCount = 0;
        double minVal = Double.MAX_VALUE;
        double maxVal = -Double.MAX_VALUE;
        for (DataPoint p : points) {
            if (p.value != null && !Double.isNaN(p.value)) {
                validCount++;
                if (p.value < minVal) {
                    minVal = p.value;
                }
                if (p.value > maxVal) {
                    maxVal = p.value;
                }
            }
        }

        if (points.size() < 2 || validCount < 2) {
            canvas.drawText(
                    "Collecting readings for trend chart...",
                    width / 2f,
                    height / 2f,
                    emptyTextPaint
            );
            return;
        }

        if (Math.abs(maxVal - minVal) < 0.2) {
            minVal -= 0.5;
            maxVal += 0.5;
        } else {
            double padding = (maxVal - minVal) * 0.15;
            minVal -= padding;
            maxVal += padding;
        }

        // Draw 3 horizontal grid lines + Y-axis labels
        for (int i = 0; i <= 2; i++) {
            float frac = i / 2f;
            float y = padTop + chartH * (1f - frac);
            canvas.drawLine(padLeft, y, padLeft + chartW, y, gridPaint);
            double labelVal = minVal + (maxVal - minVal) * frac;
            String label = String.format(Locale.US, "%.1f", labelVal);
            canvas.drawText(label, 4f * density, y + 4f * density, textPaint);
        }

        fillPaint.setShader(new LinearGradient(
                0f, padTop, 0f, padTop + chartH,
                0x332563EB, 0x022563EB, Shader.TileMode.CLAMP));

        int n = points.size();
        Path linePath = new Path();
        Path fillPath = new Path();
        boolean inSegment = false;
        float segmentStartX = 0f;
        float lastX = 0f;

        for (int i = 0; i < n; i++) {
            DataPoint p = points.get(i);
            float x = padLeft + (chartW * i) / (float) Math.max(1, n - 1);
            if (p.value == null || Double.isNaN(p.value)) {
                if (inSegment) {
                    fillPath.lineTo(lastX, padTop + chartH);
                    fillPath.lineTo(segmentStartX, padTop + chartH);
                    fillPath.close();
                    canvas.drawPath(fillPath, fillPaint);
                    canvas.drawPath(linePath, linePaint);
                    inSegment = false;
                }
                continue;
            }
            float norm = (float) ((p.value - minVal) / (maxVal - minVal));
            float y = padTop + chartH * (1f - norm);

            if (!inSegment) {
                linePath = new Path();
                fillPath = new Path();
                linePath.moveTo(x, y);
                fillPath.moveTo(x, y);
                segmentStartX = x;
                inSegment = true;
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            lastX = x;
            canvas.drawCircle(x, y, 2.8f * density, dotPaint);
        }

        if (inSegment) {
            fillPath.lineTo(lastX, padTop + chartH);
            fillPath.lineTo(segmentStartX, padTop + chartH);
            fillPath.close();
            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(linePath, linePaint);
        }

        // X-axis start/end labels + unit label
        String startText = FormatUtils.formatShortTime(points.get(0).timestamp);
        String endText = FormatUtils.formatShortTime(points.get(n - 1).timestamp)
                + (unit.isEmpty() ? "" : " (" + unit + ")");
        canvas.drawText(startText, padLeft, height - 6f * density, textPaint);
        float endW = textPaint.measureText(endText);
        canvas.drawText(endText, Math.max(padLeft + 60f * density, width - padRight - endW),
                height - 6f * density, textPaint);
    }
}
