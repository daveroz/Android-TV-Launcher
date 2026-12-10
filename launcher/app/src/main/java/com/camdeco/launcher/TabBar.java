package com.camdeco.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

/**
 * The tab bar at the top, in Nova (the Nova_Visuals repository): a flat #111 bar with a 1.5 dp #333 line round it
 * (its background, {@link Glass.Card}). The chosen tab's word is ink and Bold, the others label grey and Medium; no
 * line rests under it. Changing tab, a light glides along the bar's foot, the line facing the page, from the old tab
 * to the new one ({@link #glide}): white, clay at its middle, fading at its ends, as along the top line of Nova's
 * phone tab bar ({@code GlassBar}).
 * <p>
 * When focus comes up from the cards it always lands on the current tab, not on whichever tab happens to be closest,
 * so it never switches pages by accident.
 */
public class TabBar extends LinearLayout {
    /** How long the light takes from the old tab to the new one: in over the first 15%, across by 70%, out by the end. */
    static final long GLIDE_MS = 900;

    private View selectedTab;
    private final Paint glidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private ValueAnimator gliding;
    /** The light: its left and right edges now (px) and how bright it is (0 to 1). */
    private float glideLeft, glideRight, glideAlpha;
    private Typeface medium, bold;

    public TabBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
    }

    void setSelectedTab(View tab) {
        View old = selectedTab;
        selectedTab = tab;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            boolean chosen = child == tab;
            child.setSelected(chosen);
            if (child instanceof TextView) weigh((TextView) child, chosen);
        }
        if (old != null && old != tab) glide(old, tab);
    }

    /** The chosen tab's word in Bold, the others in Medium (Futura 100's Text Medium). */
    private void weigh(TextView tab, boolean chosen) {
        if (medium == null) {
            Typeface family = tab.getTypeface();
            medium = Typeface.create(family, Typeface.NORMAL);
            bold = Typeface.create(family, Typeface.BOLD);
        }
        tab.setTypeface(chosen ? bold : medium);
    }

    /** The light gliding along the bar's foot from tab {@code from} to tab {@code to}, {@link #GLIDE_MS} in all. */
    private void glide(View from, View to) {
        if (gliding != null) gliding.cancel();
        if (!isLaidOut() || from.getWidth() == 0 || to.getWidth() == 0) return;
        float fromLeft = from.getLeft(), fromRight = from.getRight();
        float toLeft = to.getLeft(), toRight = to.getRight();
        gliding = ValueAnimator.ofFloat(0f, 1f);
        gliding.setDuration(GLIDE_MS);
        gliding.setInterpolator(new AccelerateDecelerateInterpolator());
        gliding.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float move = Math.min(1f, t / 0.7f);
            glideLeft = fromLeft + (toLeft - fromLeft) * move;
            glideRight = fromRight + (toRight - fromRight) * move;
            glideAlpha = t < 0.15f ? t / 0.15f : t > 0.7f ? 1f - (t - 0.7f) / 0.3f : 1f;
            invalidate();
        });
        gliding.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                glideAlpha = 0;
                invalidate();
            }
        });
        gliding.start();
    }

    /** How bright the gliding light is now (for tests): 0 when it isn't running. */
    float glideForTests() {
        return glideAlpha;
    }

    /** The light's animation, or null before the first change (for tests, to step it). */
    ValueAnimator glidingForTests() {
        return gliding;
    }

    @Override
    protected void onDetachedFromWindow() {
        if (gliding != null) gliding.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (glideAlpha <= 0 || glideRight <= glideLeft) return;
        // over the bar's own line at its foot (1.5 dp, as Glass draws it) and as much again inside it
        float line = Math.max(1f, Math.round(1.5f * getResources().getDisplayMetrics().density));
        float h = getHeight();
        glidePaint.setShader(new LinearGradient(glideLeft, 0, glideRight, 0,
                new int[]{0x00FFFFFF, 0xFFFFFFFF, Glass.CLAY, 0xFFFFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.3f, 0.5f, 0.7f, 1f}, Shader.TileMode.CLAMP));
        glidePaint.setAlpha(Math.round(255 * glideAlpha));
        canvas.drawRect(glideLeft, h - 2 * line, glideRight, h, glidePaint);
    }

    @Override
    public void addFocusables(ArrayList<View> views, int direction, int focusableMode) {
        if (!hasFocus() && selectedTab != null && selectedTab.getVisibility() == VISIBLE
                && direction != FOCUS_FORWARD && direction != FOCUS_BACKWARD) {
            views.add(selectedTab);
            return;
        }
        super.addFocusables(views, direction, focusableMode);
    }
}
