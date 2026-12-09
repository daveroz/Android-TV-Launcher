package com.camdeco.launcher;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.TextClock;

/**
 * The time, as Nova draws its figures: plain ink (the layout's colour), Bold, tabular, a touch tighter. No glow. (The
 * name is from when it was polished silver, until 4.0.)
 */
public class ChromeClock extends TextClock {
    public ChromeClock(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFontFeatureSettings("tnum");
    }
}
