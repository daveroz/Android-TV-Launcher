package com.camdeco.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowChoreographer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Nova nodding along (3.02): a song through the sound wave's visualizer frames, the beat it finds, and the eyes drawn
 * on that beat.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w960dp-h540dp-land-television-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NodTest {
    /** The face's size (px), and so the robot's head width, which its nod is measured in. */
    private static final int SIZE = 160;
    private static final float HEAD = SIZE * Face.HEAD_TO_CIRCLE;
    /** The song: 120 beats a minute (a beat every 10 frames), its first beat 100 ms in. */
    static final double BPM = 120, FIRST_S = 0.1;

    private SoundWave wave;
    private Random r;
    private long start;

    @Before
    public void setUp() {
        // Frames drawn as the clock reaches them, rather than the clock jumped ahead to finish an animation (a blink),
        // so the visualizer's frames stay 50 ms apart as on a TV.
        ShadowChoreographer.setPaused(true);
        wave = new SoundWave(Robolectric.buildActivity(Activity.class).get());
        r = new Random(11);
        start = SystemClock.uptimeMillis();
    }

    /**
     * A frame as Android's visualizer gives it, 1024 bytes for 512 frequency steps of 43 Hz: a kick (below 130 Hz) on
     * every beat as in most pop and dance music, a snare (200 Hz to 1 kHz) on 2 and 4, a hi-hat (6 to 10 kHz) on every half beat, over a little hiss,
     * scaled so its loudest step fills the range.
     */
    static byte[] frame(double t, Random r) {
        double b = 60 / BPM, kick = 0, snare = 0, hat = 0;
        for (int k = 0; k * b + FIRST_S <= t; k++) {
            double since = t - (k * b + FIRST_S);
            if (since > 0.6) continue;
            kick += Math.exp(-since / 0.15);
            if (k % 2 == 1) snare += Math.exp(-since / 0.08);
            hat += Math.exp(-since / 0.02);
            double off = since - b / 2;
            if (off >= 0) hat += Math.exp(-off / 0.02);
        }
        double[] level = new double[512];
        double loudest = 0;
        for (int k = 1; k < level.length; k++) {
            level[k] = 4 + 2 * r.nextDouble();
            if (k <= 3) level[k] += 100 * kick;
            else if (k >= 5 && k <= 23) level[k] += 50 * snare;
            else if (k >= 140 && k <= 230) level[k] += 30 * hat;
            loudest = Math.max(loudest, level[k]);
        }
        // as Android hands it over: scaled to fill the range, however loud the moment is
        byte[] fft = new byte[1024];
        for (int k = 1; k < level.length; k++) fft[2 * k] = (byte) Math.round(level[k] * 120 / loudest);
        return fft;
    }

    /** Plays the song for {@code seconds} more, a frame every 50 ms as the visualizer would; calls {@code each} per frame. */
    private void play(double seconds, Runnable each) {
        for (int i = 0; i < Math.round(seconds * 20); i++) {
            wave.onFftDataCapture(null, frame(songTime(), r), 44_100_000);
            if (each != null) each.run();
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));
        }
    }

    /** Silence: the frames the visualizer gives with nothing playing. */
    private void hush(double seconds) {
        for (int i = 0; i < Math.round(seconds * 20); i++) {
            wave.onFftDataCapture(null, new byte[1024], 44_100_000);
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));
        }
    }

    private double songTime() {
        return (SystemClock.uptimeMillis() - start) / 1000.0;
    }

    /** How far through the song's own beat it is now, 0 on the beat. */
    private double songPhase() {
        double beats = (songTime() - FIRST_S) * BPM / 60;
        return beats - Math.floor(beats);
    }

    private Face face() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        activity.setContentView(root);
        Face face = new Face(activity);
        root.addView(face, new FrameLayout.LayoutParams(SIZE, SIZE));
        face.measure(View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(SIZE, View.MeasureSpec.EXACTLY));
        face.layout(0, 0, SIZE, SIZE);
        face.setBeat(wave.beat());
        return face;
    }

    /** The eyes as drawn now: where their middle is (x, y, px) and how much of the face they cover (px). */
    private static double[] eyes(Face face) {
        Bitmap bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        face.draw(new Canvas(bmp));
        int[] px = new int[SIZE * SIZE];
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE);
        double sx = 0, sy = 0, area = 0;
        for (int i = 0; i < px.length; i++) {
            double a = (px[i] >>> 24) / 255.0;
            sx += a * (i % SIZE);
            sy += a * (i / SIZE);
            area += a;
        }
        return new double[]{sx / area, sy / area, area};
    }

    private static double median(List<Double> v) {
        double[] a = new double[v.size()];
        for (int i = 0; i < a.length; i++) a[i] = v.get(i);
        Arrays.sort(a);
        return a[a.length / 2];
    }

    @Test
    public void aSongThroughTheVisualizerGivesItsBeat() {
        play(4, null);
        assertFalse("too soon to say", wave.beat().steady(SystemClock.uptimeMillis()));
        play(8, null);
        long now = SystemClock.uptimeMillis();
        assertTrue("found by 12 s", wave.beat().steady(now));
        assertEquals(BPM, wave.beat().bpm(), 1.5);
        // Its clock's next beat falls on the song's, within a frame or so: these kicks are all bass the instant they
        // start, where a real kick sweeps down into the bass over its first few tens of ms, which Beat.LAG_MS allows
        // for, so here the clock runs a little early.
        double next = (now + wave.beat().msToNextBeat(now) - start) / 1000.0 - FIRST_S;
        double beats = next * BPM / 60;
        assertEquals("off by (in beats)", 0, beats - Math.round(beats), 0.12);

        wave.stop(); // the launcher stops listening: the beat is forgotten
        assertFalse(wave.beat().steady(SystemClock.uptimeMillis()));
        assertEquals(0, wave.beat().bpm(), 0);
    }

    @Test
    public void theEyesDipOnTheSongsBeatsAndStepAsideOnAlternateOnes() {
        Face face = face();
        play(4, null);
        assertEquals("no nodding before there's a beat", 0f, face.noddingForTests(), 0f);
        play(10, null);
        assertEquals("nodding along by 14 s", 1f, face.noddingForTests(), 0f);

        // Ten seconds of the song, the eyes drawn each frame.
        List<Double> onBeat = new ArrayList<>(), between = new ArrayList<>(), areas = new ArrayList<>();
        List<double[]> frames = new ArrayList<>();
        play(10, () -> {
            double[] e = eyes(face);
            double q = songPhase();
            frames.add(new double[]{e[0], e[1], e[2], q, Math.floor((songTime() - FIRST_S) * BPM / 60)});
            areas.add(e[2]);
        });
        double open = median(areas);
        for (double[] f : frames) {
            if (f[2] < 0.8 * open) continue; // a blink
            if (f[3] < 0.02 || f[3] > 0.98) onBeat.add(f[1]);
            else if (f[3] >= 0.5 && f[3] <= 0.7) between.add(f[1]);
        }
        double dip = median(onBeat) - median(between);
        // down by the nod's depth on the beat (0.035 of the head, 10 px here), back up between beats
        assertEquals("the eyes dip on the beat by " + dip + " px", Face.NOD * HEAD, dip, 0.3 * Face.NOD * HEAD);

        // across: each beat's eyes (once stepped, from 0.4 to 0.9 of the way through) to the other side of the last's
        List<Double> sides = new ArrayList<>();
        double beat = -1;
        List<Double> xs = new ArrayList<>();
        for (double[] f : frames) {
            if (f[4] != beat) {
                if (xs.size() >= 3) sides.add(median(xs));
                xs.clear();
                beat = f[4];
            }
            if (f[3] >= 0.4 && f[3] <= 0.9) xs.add(f[0]);
        }
        double step = 2 * Face.STEP * 0.045 * HEAD; // from one side to the other
        for (int k = 1; k < sides.size(); k++) {
            double moved = sides.get(k) - sides.get(k - 1);
            assertEquals("beat " + k + " moved " + moved + " px", step, Math.abs(moved), 0.3 * step);
            if (k > 1) assertTrue("and back", Math.signum(moved) != Math.signum(sides.get(k - 1) - sides.get(k - 2)));
        }
        assertTrue(sides.size() >= 15);
    }

    @Test
    public void whenTheMusicStopsSoDoesTheNodding() {
        Face face = face();
        play(14, null);
        assertEquals(1f, face.noddingForTests(), 0f);
        hush(2.5);
        assertFalse(wave.beat().steady(SystemClock.uptimeMillis()));
        assertEquals("still again", 0f, face.noddingForTests(), 0f);
    }

    @Test
    public void itHoldsStillWhileTheLauncherIsntShowing() {
        Face face = face();
        face.setRunning(false);
        play(14, null);
        assertTrue(wave.beat().steady(SystemClock.uptimeMillis()));
        assertEquals("no nodding off screen", 0f, face.noddingForTests(), 0f);
        face.setRunning(true);
        play(2, null);
        assertEquals("back on screen, it nods along", 1f, face.noddingForTests(), 0f);
    }
}
