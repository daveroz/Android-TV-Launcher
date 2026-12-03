package com.camdeco.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The launcher's chrome in Nova, Worldly's visual language (as LotoLab and SAB Monitor draw it):
 * <ul>
 * <li>{@link Card}: deep navy glass that reads by its edges ({@link Stage}): an icy rim brightest at the top left, a
 * bevel just inside it, one glint, a fine frost, and a hint of the scene's light towards the right. The tab pill, the
 * message pill and the menus.</li>
 * <li>{@link #lit}: what's on, here where the remote's focus is: solid in Nova's ice with a paler glass rim, its text
 * near black ({@link #INK}). It fills its bounds exactly, so the focused tab is never bigger than the others.</li>
 * <li>{@link #raised}: the current tab, as Nova's segmented control shows the chosen option: a pill a little lighter
 * than the glass, its top edge catching the light.</li>
 * <li>{@link #dark}: a key cap or a small tag: navy glass with an icy rim.</li>
 * </ul>
 * Only the light changes colour; everything else is fixed.
 */
final class Glass {
    private Glass() {}

    /** The ice edge the glass catches, Nova's #E2EEFF. */
    static final int ICE = Stage.ICE;
    /** Ink on lit things. */
    static final int INK = 0xFF0B0D12;
    /** Chosen and not chosen: white and a quiet slate. */
    static final int ON = 0xFFF4F7FA, OFF = 0xFF7D8899;
    /** The glass's black (before its opacity): Nova's deep navy. */
    static final int NAVY = 0xFF090B12;
    /** How opaque the chrome's glass is: the light show behind barely shows. */
    static final float OPACITY = 0.94f;

    // ---------------------------------------------------------------- the scene's light, as the glass picks it up

    /** Every card that takes the scene's light, to redraw when that light changes colour. */
    private static final Set<Card> CARDS = Collections.newSetFromMap(new WeakHashMap<>());
    private static Scene light = Scene.idle();

    /** The stage is now lit by this scene: every card takes a hint of it. */
    static void setLight(Scene scene) {
        if (scene.sameAs(light)) return;
        light = scene;
        for (Card c : new ArrayList<>(CARDS)) c.relight();
    }

    static Scene light() {
        return light;
    }

    // ---------------------------------------------------------------- glass

    /** A pane of Nova's navy glass, {@code radius} in pixels (a pill: anything at least half its height). */
    static final class Card extends Drawable {
        private final float radius, px;
        private Bitmap picture;

        Card(Context c, float radius) {
            this.radius = radius;
            px = c.getResources().getDisplayMetrics().density;
            CARDS.add(this);
        }

        void relight() {
            picture = null;
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect b) {
            picture = null;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            if (picture == null) {
                picture = Bitmap.createBitmap(b.width(), b.height(), Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(picture);
                float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
                RectF box = new RectF(0, 0, b.width(), b.height());
                Stage.fill(c, box, Stage.round(r), light, OPACITY, px, 0f, null);
                c.restore();
                Stage.rim(c, box, Stage.round(r), px);
            }
            canvas.drawBitmap(picture, b.left, b.top, null);
        }

        @Override
        public void getOutline(Outline outline) {
            Rect b = getBounds();
            outline.setRoundRect(b, Math.min(radius, Math.min(b.width(), b.height()) / 2f));
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    // ---------------------------------------------------------------- buttons

    /** How strong a glass rim is along its length: a dark button's, and a lit one's, fuller. */
    static final float[] DARK_RIM = {0.27f, 0.2f, 0.06f, 0.03f, 0.06f, 0.13f, 0.15f};
    static final float[] LIT_RIM = {0.8f, 0.66f, 0.36f, 0.28f, 0.34f, 0.5f, 0.56f};
    /** Where along the rim each strength is, from its top left (0) round to its bottom right (1). */
    private static final float[] RIM_AT = {0f, 0.2f, 0.35f, 0.5f, 0.65f, 0.8f, 1f};

    /**
     * A glass rim's colour along its length: light caught by the glass's edge, brightest at the top left, fading almost
     * to nothing across the middle and coming back, softer, at the bottom right.
     */
    static Shader glassEdge(RectF box, int colour, float[] alphas) {
        float cx = box.centerX(), cy = box.centerY(), q = (box.width() + box.height()) / 4f;
        int[] colours = new int[alphas.length];
        for (int i = 0; i < alphas.length; i++) colours[i] = Scene.alpha(colour, alphas[i]);
        return new LinearGradient(cx - q, cy - q, cx + q, cy + q, colours, RIM_AT, Shader.TileMode.CLAMP);
    }

    /** A fill as crystal: a touch lighter toward the top left, where the light is, a touch deeper toward the bottom right. */
    static Shader crystal(RectF box, int fill) {
        return new LinearGradient(box.left, box.top, box.right, box.bottom, Scene.mix(fill, ICE, 0.07f),
                Scene.mix(fill, 0xFF000000, 0.14f), Shader.TileMode.CLAMP);
    }

    private static float[] scaled(float[] a, float k) {
        float[] out = new float[a.length];
        for (int i = 0; i < a.length; i++) out[i] = a[i] * k;
        return out;
    }

    /** A button: a solid crystal fill in its rounded shape, with a glass rim and the bevel's fainter line inside it. */
    static final class Button extends Drawable {
        private final int fill, edge;
        private final float radius, stroke;
        private final float[] rim;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final RectF box = new RectF();

        Button(int fill, float radius, float stroke, int edge, float[] rim) {
            this.fill = fill;
            this.radius = radius;
            this.stroke = Math.max(1f, stroke);
            this.edge = edge;
            this.rim = rim;
        }

        /** Its colour, before the crystal's shading. */
        int colour() {
            return fill;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            box.set(b);
            float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(crystal(box, fill));
            canvas.drawRoundRect(box, r, r, paint);
            float in = stroke / 2;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setShader(glassEdge(box, edge, rim));
            box.inset(in, in);
            canvas.drawRoundRect(box, r - in, r - in, paint);
            float deep = stroke * 1.8f;
            paint.setStrokeWidth(Math.max(1f, stroke * 0.6f));
            paint.setShader(glassEdge(box, edge, scaled(rim, 0.35f)));
            box.inset(deep, deep);
            canvas.drawRoundRect(box, Math.max(0, r - in - deep), Math.max(0, r - in - deep), paint);
            paint.setShader(null);
        }

        @Override
        public void getOutline(Outline outline) {
            Rect b = getBounds();
            outline.setRoundRect(b, Math.min(radius, Math.min(b.width(), b.height()) / 2f));
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static float dp(Context c, float v) {
        return v * c.getResources().getDisplayMetrics().density;
    }

    /** Focus: solid in Nova's ice, a paler glass rim; {@code radius} in pixels. */
    static Drawable lit(Context c, float radius) {
        int fill = Scene.ICE;
        return new Button(fill, radius, dp(c, 1.2f), Scene.mix(fill, 0xFFFFF8EE, 0.6f), LIT_RIM);
    }

    /** A key cap or a tag: navy glass with an icy rim; {@code radius} in pixels. */
    static Drawable dark(Context c, float radius) {
        return new Button(Scene.mix(0xFF141823, Scene.ICE, 0.04f), radius, dp(c, 1f), ICE, DARK_RIM);
    }

    /** The current option, raised off the glass as on Nova's segmented control; {@code radius} in pixels. */
    static Drawable raised(Context c, float radius) {
        return new Raised(dp(c, 1), radius);
    }

    private static final class Raised extends Drawable {
        private static final int TOP = 0xFF2C313B, BOTTOM = 0xFF22262E;
        private final float px, radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        private final RectF box = new RectF();

        Raised(float px, float radius) {
            this.px = px;
            this.radius = radius;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            box.set(b);
            float r = Math.min(radius, Math.min(b.width(), b.height()) / 2f);
            // a soft shadow under it, the fill lighter than the glass, its top edge catching the light
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(null);
            paint.setColor(0x66000000);
            paint.setMaskFilter(new BlurMaskFilter(3 * px, BlurMaskFilter.Blur.NORMAL));
            canvas.save();
            canvas.translate(0, 1.5f * px);
            box.inset(1.5f * px, 1.5f * px);
            canvas.drawRoundRect(box, r, r, paint);
            canvas.restore();
            box.set(b);
            paint.setMaskFilter(null);
            paint.setShader(new LinearGradient(0, box.top, 0, box.bottom, TOP, BOTTOM, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(box, r, r, paint);
            paint.setShader(new LinearGradient(0, box.top, 0, box.top + box.height() * 0.5f,
                    new int[]{Scene.alpha(ICE, 0.2f), Scene.alpha(ICE, 0.05f), 0x00000000}, new float[]{0f, 0.4f, 1f},
                    Shader.TileMode.CLAMP));
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(1f, px));
            box.inset(px * 0.5f, px * 0.5f);
            canvas.drawRoundRect(box, r, r, paint);
            paint.setShader(null);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** The face's disc: dark glass, a faint icy line round it. */
    static Drawable disc(Context c) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Scene.mix(0xFF1E222A, ICE, 0.07f), Scene.mix(0xFF1E222A, 0xFF000000, 0.14f)});
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(Math.max(1, Math.round(dp(c, 0.8f))), Scene.alpha(ICE, 0.12f));
        return g;
    }

    /** How strong the crystal ring round the face is along its length. */
    private static final float[] RING_RIM = {0.75f, 0.55f, 0.28f, 0.2f, 0.26f, 0.42f, 0.5f};

    /** A ring of crystal round the face: just its rim, over the disc. */
    static Drawable ring(Context c) {
        float stroke = dp(c, 1.3f);
        return new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF box = new RectF();

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                if (b.isEmpty()) return;
                box.set(b);
                float r = Math.min(b.width(), b.height()) / 2f, in = stroke / 2;
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(stroke);
                paint.setShader(glassEdge(box, ICE, RING_RIM));
                box.inset(in, in);
                canvas.drawRoundRect(box, r - in, r - in, paint);
            }

            @Override public void setAlpha(int alpha) { }
            @Override public void setColorFilter(ColorFilter cf) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    // ---------------------------------------------------------------- the chrome's states

    /**
     * A control in the top bar or a menu: lit when focused, raised when it's the current one (the current tab), otherwise
     * nothing, so the glass behind it shows. {@code radius} in pixels.
     */
    static Drawable control(Context c, float radius, boolean raisedWhenSelected) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, lit(c, radius));
        if (raisedWhenSelected) s.addState(new int[]{android.R.attr.state_selected}, raised(c, radius));
        s.addState(new int[]{}, new ColorDrawable(0));
        return s;
    }
}
