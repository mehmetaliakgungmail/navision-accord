package com.navisun.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;
import java.util.Calendar;

public class AnalogClockView extends View {

    private static final String[] ROMAN = {
        "XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"
    };

    private final Paint facePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint numPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hourPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint minPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Calendar cal = Calendar.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            invalidate();
            handler.postDelayed(this, 1000);
        }
    };

    public AnalogClockView(Context c) {
        super(c);
        init();
    }

    public AnalogClockView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        setLayerType(LAYER_TYPE_SOFTWARE, null);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setShadowLayer(20f, 0f, 0f, 0xFFE53935);

        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        tickPaint.setColor(0xFFDDDDDD);

        numPaint.setColor(0xFFF5F5F5);
        numPaint.setTextAlign(Paint.Align.CENTER);
        numPaint.setTypeface(Typeface.create("serif", Typeface.BOLD));

        hourPaint.setColor(0xFFFFFFFF);
        hourPaint.setStrokeCap(Paint.Cap.ROUND);
        hourPaint.setShadowLayer(10f, 4f, 4f, 0xAA000000);

        minPaint.setColor(0xFFFFFFFF);
        minPaint.setStrokeCap(Paint.Cap.ROUND);
        minPaint.setShadowLayer(10f, 4f, 4f, 0xAA000000);

        secPaint.setColor(0xFFE53935);
        secPaint.setStrokeCap(Paint.Cap.ROUND);
        secPaint.setShadowLayer(10f, 4f, 4f, 0xAA000000);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(cx, cy) * 0.92f;

        facePaint.setShader(new RadialGradient(
                cx, cy, r,
                new int[]{0xFF3A0808, 0xFF0B0B0B, 0xFF000000},
                new float[]{0f, 0.65f, 1f},
                Shader.TileMode.CLAMP));

        ringPaint.setStrokeWidth(r * 0.06f);
        ringPaint.setShader(new SweepGradient(
                cx, cy,
                new int[]{0xFFFFFFFF, 0xFF7A7A7A, 0xFFFFFFFF, 0xFF4A4A4A, 0xFFFFFFFF},
                null));
    }

    private static float px(float c, float rad, float a) {
        return c + rad * (float) Math.sin(a);
    }

    private static float py(float c, float rad, float a) {
        return c - rad * (float) Math.cos(a);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(cx, cy) * 0.92f;

        canvas.drawCircle(cx, cy, r, facePaint);
        canvas.drawCircle(cx, cy, r - ringPaint.getStrokeWidth() / 2f, ringPaint);

        for (int i = 0; i < 60; i++) {
            float a = (float) Math.toRadians(i * 6);
            boolean major = i % 5 == 0;
            tickPaint.setStrokeWidth(major ? r * 0.025f : r * 0.008f);
            float inner = major ? r * 0.74f : r * 0.82f;
            canvas.drawLine(
                    px(cx, inner, a), py(cy, inner, a),
                    px(cx, r * 0.86f, a), py(cy, r * 0.86f, a),
                    tickPaint);
        }

        numPaint.setTextSize(r * 0.15f);
        float dy = -(numPaint.ascent() + numPaint.descent()) / 2f;
        for (int i = 0; i < 12; i++) {
            float a = (float) Math.toRadians(i * 30);
            float nr = r * 0.62f;
            canvas.drawText(ROMAN[i], px(cx, nr, a), py(cy, nr, a) + dy, numPaint);
        }

        cal.setTimeInMillis(System.currentTimeMillis());
        int h = cal.get(Calendar.HOUR);
        int m = cal.get(Calendar.MINUTE);
        int s = cal.get(Calendar.SECOND);
        float hourA = (float) Math.toRadians((h + m / 60f) * 30);
        float minA = (float) Math.toRadians((m + s / 60f) * 6);
        float secA = (float) Math.toRadians(s * 6);

        hourPaint.setStrokeWidth(r * 0.045f);
        canvas.drawLine(cx, cy, px(cx, r * 0.45f, hourA), py(cy, r * 0.45f, hourA), hourPaint);

        minPaint.setStrokeWidth(r * 0.028f);
        canvas.drawLine(cx, cy, px(cx, r * 0.66f, minA), py(cy, r * 0.66f, minA), minPaint);

        secPaint.setStrokeWidth(r * 0.01f);
        canvas.drawLine(
                px(cx, -r * 0.15f, secA), py(cy, -r * 0.15f, secA),
                px(cx, r * 0.76f, secA), py(cy, r * 0.76f, secA),
                secPaint);
        canvas.drawCircle(cx, cy, r * 0.04f, secPaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }
}
