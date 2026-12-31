package com.wififix.watch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Four-bar Wi-Fi signal strength icon. */
public final class SignalView extends View {

    private static final int ACTIVE = 0xFFE6EFEA;
    private static final int INACTIVE = 0xFF33413A;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int level;

    public SignalView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setLevel(int level) {
        this.level = Math.max(0, Math.min(4, level));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float gap = w * 0.07f;
        float barW = (w - gap * 3f) / 4f;
        float radius = barW * 0.45f;
        for (int i = 0; i < 4; i++) {
            float barH = h * (0.32f + 0.226f * i);
            float left = i * (barW + gap);
            float top = h - barH;
            paint.setColor(i < level ? ACTIVE : INACTIVE);
            canvas.drawRoundRect(left, top, left + barW, h, radius, radius, paint);
        }
    }
}
