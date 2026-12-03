package com.camdeco.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

/**
 * The beat Nova's face nods to (3.02): found from the frames of sound the TV's visualizer gives, 20 a second, as three
 * bands (bass, middle, treble), the frames a little late as callbacks are.
 */
public class BeatTest {
    private static final float[] WEIGHTS = {1f, 0.45f, 0.2f};
    private static final long T0 = 1_000_000;

    /** A drum pattern: which of the four beats of a bar have a kick or a snare; hi-hats on every half beat. */
    private static final int KICK_ON_1_AND_3 = 0, KICK_ON_EVERY_BEAT = 1;

    /** How loud each band is at {@code t} seconds into a song at {@code bpm} (hits decaying), plus a little noise. */
    private static float[] levels(double t, double bpm, int pattern, double first, Random r) {
        double b = 60 / bpm;
        double kick = 0, snare = 0, hat = 0;
        for (int k = 0; k * b + first <= t; k++) {
            double since = t - (k * b + first);
            if (since > 0.6) continue;
            int pos = k % 4;
            boolean kicks = pattern == KICK_ON_EVERY_BEAT || pos == 0 || pos == 2;
            if (kicks) kick += Math.exp(-since / 0.15);
            if (pos == 1 || pos == 3) snare += Math.exp(-since / 0.08);
            hat += Math.exp(-since / 0.02);
            double off = since - b / 2;
            if (off >= 0) hat += Math.exp(-off / 0.02);
        }
        return new float[]{
                (float) (90 * kick + 20 + 4 * r.nextGaussian()),
                (float) (60 * snare + 30 + 4 * r.nextGaussian()),
                (float) (30 * hat + 10 + 3 * r.nextGaussian())};
    }

    /** Plays {@code seconds} of a song into {@code beat}, starting {@code from} seconds in; returns the last frame's time. */
    private static long play(Beat beat, double from, double seconds, double bpm, int pattern, Random r) {
        long last = 0;
        for (double t = from; t < from + seconds; t += 0.05) {
            last = T0 + Math.round(t * 1000) + r.nextInt(17); // the callback comes a little late
            beat.hear(last, levels(t, bpm, pattern, 0.137, r), WEIGHTS);
        }
        return last;
    }

    /** How far (ms) the clock's next beat is from the song's nearest real one. */
    private static double offBy(Beat beat, long now, double bpm) {
        double real = 60000 / bpm;
        double next = now + beat.msToNextBeat(now) - T0 - 137;
        double beats = next / real;
        return Math.abs(beats - Math.round(beats)) * real;
    }

    @Test
    public void aKickAndASnareGiveTheTempoAndWhereTheBeatFalls() {
        for (double bpm : new double[]{72, 92, 120}) {
            Beat beat = new Beat();
            long now = play(beat, 0, 15, bpm, KICK_ON_1_AND_3, new Random(1));
            assertTrue(bpm + ": steady", beat.steady(now));
            assertEquals(bpm + " BPM", bpm, beat.bpm(), 1.5);
            assertTrue(bpm + ": the beat is off by " + offBy(beat, now, bpm) + " ms", offBy(beat, now, bpm) < 50);
        }
    }

    @Test
    public void aFastSongMayBeNoddedToAtHalfItsTempoButStillOnItsBeats() {
        // the kick at 140 falls every other beat, 70 times a minute, and a head nods as happily to that
        Beat beat = new Beat();
        long now = play(beat, 0, 15, 140, KICK_ON_1_AND_3, new Random(1));
        assertTrue(beat.steady(now));
        double bpm = beat.bpm();
        assertTrue("found " + bpm, Math.abs(bpm - 140) < 2 || Math.abs(bpm - 70) < 1);
        assertTrue("the beat is off by " + offBy(beat, now, 140) + " ms", offBy(beat, now, 140) < 40);
    }

    @Test
    public void aKickOnEveryBeatIsntTakenAtHalfItsTempo() {
        // two beats apart it repeats as well, but lined up at half the tempo, every other kick cancels the one before
        Beat beat = new Beat();
        long now = play(beat, 0, 15, 160, KICK_ON_EVERY_BEAT, new Random(2));
        assertTrue(beat.steady(now));
        assertEquals(160, beat.bpm(), 2);
    }

    @Test
    public void itTakesAFewSecondsToBeSure() {
        // three heard before it looks, three for the tempo to hold, two and a half for the beat to be kept
        Beat beat = new Beat();
        Random r = new Random(3);
        long now = play(beat, 0, 6, 120, KICK_ON_1_AND_3, r);
        assertFalse("not after 6 s", beat.steady(now));
        now = play(beat, 6, 4, 120, KICK_ON_1_AND_3, r);
        assertTrue("by 10 s", beat.steady(now));
    }

    @Test
    public void talkIsHardlyEverABeat() {
        // Ten minutes of talk, as 20 half minutes: syllables at random, a burst in the middle, now and then a pause.
        // Talk this regular (every syllable as loud, none longer than a third of a second) now and then falls in step
        // for a few seconds; recorded speech through the visualizer doesn't, but this is the harder case.
        int frames = 0, steady = 0;
        for (int seed = 0; seed < 20; seed++) {
            Random r = new Random(seed);
            Beat beat = new Beat();
            double next = 0.2, end = 0;
            for (double t = 0; t < 30; t += 0.05) {
                if (t >= next) {
                    end = t + 0.08 + r.nextDouble() * 0.25;
                    next = end + r.nextDouble() * 0.35 + (r.nextDouble() < 0.15 ? 0.6 : 0);
                }
                float voice = t < end ? (float) (50 + 30 * r.nextDouble()) : 5f;
                long now = T0 + Math.round(t * 1000) + r.nextInt(17);
                beat.hear(now, new float[]{8 + 2 * r.nextFloat(), voice, voice * 0.3f}, WEIGHTS);
                frames++;
                if (beat.steady(now)) steady++;
            }
        }
        assertTrue("nodded to talk for " + steady * 0.05 + " s of " + frames * 0.05, steady < frames / 100);
    }

    @Test
    public void silenceLetsTheBeatGo() {
        Beat beat = new Beat();
        Random r = new Random(4);
        long now = play(beat, 0, 12, 120, KICK_ON_1_AND_3, r);
        assertTrue(beat.steady(now));
        for (int i = 1; i <= 30; i++) beat.hear(now + i * 50, new float[]{0, 0, 0}, WEIGHTS);
        assertFalse("1.5 s of silence", beat.steady(now + 30 * 50));
    }

    @Test
    public void aNewTempoIsFollowed() {
        Beat beat = new Beat();
        Random r = new Random(5);
        play(beat, 0, 15, 120, KICK_ON_1_AND_3, r);
        assertEquals(120, beat.bpm(), 1.5);
        long now = play(beat, 15, 15, 96, KICK_ON_1_AND_3, r);
        assertEquals(96, beat.bpm(), 1.5);
        assertTrue(beat.steady(now));
    }

    @Test
    public void theClockCountsBeatsAtTheTempo() {
        Beat beat = new Beat();
        long now = play(beat, 0, 12, 120, KICK_ON_1_AND_3, new Random(6));
        double p = 60000 / beat.bpm();
        assertEquals(2.0, beat.beatsAt(now + Math.round(2 * p)) - beat.beatsAt(now), 0.01);
        long toNext = beat.msToNextBeat(now);
        assertTrue(toNext >= 0 && toNext <= p + 1);
        double at = beat.beatsAt(now + toNext);
        assertEquals(Math.round(at), at, 0.01);
        beat.reset();
        assertFalse(beat.steady(now));
        assertEquals(0, beat.bpm(), 0);
    }
}
