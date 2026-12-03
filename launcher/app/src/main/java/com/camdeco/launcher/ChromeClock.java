package com.camdeco.launcher;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.TextClock;

/**
 * The time, as Nova draws its figures: polished silver, white at the top of the digits turning to a cool grey at
 * their foot. No glow.
 */
public class ChromeClock extends TextClock {
    public ChromeClock(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        Paint.FontMetrics fm = getPaint().getFontMetrics();
        float base = getBaseline(), capTop = base + fm.ascent * 0.78f;
        getPaint().setShader(new LinearGradient(0, capTop, 0, base, new int[]{0xFFFFFFFF, 0xFFE6EAF0, 0xFFA3ACB8},
                new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP));
    }
}
