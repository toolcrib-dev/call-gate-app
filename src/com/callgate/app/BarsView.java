package com.callgate.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** A bar chart of counts. Tapping or sliding over it picks a bar. */
final class BarsView extends View {
    interface OnPick { void picked(int index); }

    private final int[] values;
    private final String[] axis;
    private final int markColor, inkColor;
    private final OnPick onPick;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private int picked;

    /** Axis labels may be null for bars that should go unlabeled. */
    BarsView(Context c, int[] values, String[] axis, int markColor, int inkColor, OnPick onPick) {
        super(c);
        this.values = values;
        this.axis = axis;
        this.markColor = markColor;
        this.inkColor = inkColor;
        this.onPick = onPick;
        picked = values.length - 1;
        d = c.getResources().getDisplayMetrics().density;
        paint.setTextSize(12 * c.getResources().getDisplayMetrics().scaledDensity);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float slot = (float) getWidth() / values.length, line = paint.getFontSpacing();
        float base = getHeight() - line - 6 * d, top = line + 4 * d;
        int max = 1, peak = 0;
        for (int i = 0; i < values.length; i++) if (values[i] > values[peak]) peak = i;
        max = Math.max(max, values[peak]);
        float w = Math.min(slot - 2 * d, 24 * d), r = 4 * d;
        for (int i = 0; i < values.length; i++) {
            float mid = slot * (i + 0.5f);
            if (values[i] > 0) {
                float h = Math.max((base - top) * values[i] / max, 3 * d);
                paint.setColor(markColor);
                paint.setAlpha(i == picked ? 255 : 150);
                Path bar = new Path();
                float rr = Math.min(r, h);
                bar.addRoundRect(new RectF(mid - w / 2, base - h, mid + w / 2, base),
                        new float[] {rr, rr, rr, rr, 0, 0, 0, 0}, Path.Direction.CW);
                cv.drawPath(bar, paint);
            }
            paint.setColor(inkColor);
            if (i == peak && values[i] > 0) label(cv, String.valueOf(values[i]), mid, base - (base - top) * values[i] / max - 4 * d);
            paint.setAlpha(190);
            if (axis[i] != null) label(cv, axis[i], mid, getHeight() - paint.descent());
        }
        paint.setColor(inkColor);
        paint.setAlpha(90);
        cv.drawRect(0, base, getWidth(), base + d, paint);
        if (picked >= 0) {
            paint.setAlpha(255);
            cv.drawRect(slot * picked + d, base, slot * (picked + 1) - d, base + 2 * d, paint);
        }
    }

    /** Draws centered text, nudged inward so it never runs off an edge. */
    private void label(Canvas cv, String s, float mid, float y) {
        float w = paint.measureText(s);
        cv.drawText(s, Math.max(0, Math.min(mid - w / 2, getWidth() - w)), y, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a != MotionEvent.ACTION_DOWN && a != MotionEvent.ACTION_MOVE) return true;
        int i = (int) (e.getX() * values.length / Math.max(1, getWidth()));
        i = Math.max(0, Math.min(values.length - 1, i));
        if (i != picked) {
            picked = i;
            invalidate();
        }
        onPick.picked(i);
        return true;
    }
}
