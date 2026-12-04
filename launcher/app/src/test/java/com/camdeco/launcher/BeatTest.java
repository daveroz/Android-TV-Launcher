package com.camdeco.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

/**
 * The beat Nova's face nods to (3.02): found from the frames of sound the TV's visualizer gives, 20 a second, as three
 * bands (bass, middle, treble), the frames a little late as callbacks are, and each scaled to fill the visualizer's
 * range as Android does (3.03), so a frame's loudness says nothing.
 */
public class BeatTest {
    /** The first band is the bass. */
    private static final int BASS = 1;
    private static final long T0 = 1_000_000;

    /** A frame as the TV's visualizer hands it over: scaled so its loudest band fills the range. */
    private static float[] tv(float[] levels) {
        float loudest = 0;
        for (float l : levels) loudest = Math.max(loudest, l);
        float[] out = new float[levels.length];
        for (int i = 0; i < levels.length; i++) out[i] = loudest > 0 ? Math.max(0, levels[i]) * 100 / loudest : 0;
        return out;
    }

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
            beat.hear(last, tv(levels(t, bpm, pattern, 0.137, r)), BASS);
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

    /**
     * The tempo found is the song's, or half of it: with the kick on beats 1 and 3 only, the thumps come every other
     * beat (the snare between doesn't add bass), and a head nods as happily to that.
     */
    private static void assertTempo(double bpm, Beat beat) {
        double found = beat.bpm();
        assertTrue(bpm + " BPM, found " + found, Math.abs(found - bpm) < 1.5 || Math.abs(found - bpm / 2) < 1);
    }

    @Test
    public void aKickGivesTheTempoOrHalfItAndWhereTheBeatFalls() {
        for (double bpm : new double[]{72, 92, 120, 140}) {
            Beat beat = new Beat();
            long now = play(beat, 0, 15, bpm, KICK_ON_1_AND_3, new Random(1));
            assertTrue(bpm + ": steady", beat.steady(now));
            assertTempo(bpm, beat);
            // The clock's beats fall on the song's (every one, or every other one at half the tempo), within a frame or
            // so: these kicks are loudest the instant they start, where a real kick's bass goes on swelling a moment,
            // which Beat.LAG_MS allows for, so here the clock runs a little early.
            assertTrue(bpm + ": the beat is off by " + offBy(beat, now, bpm) + " ms", offBy(beat, now, bpm) < 60);
        }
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
                beat.hear(now, tv(new float[]{8 + 2 * r.nextFloat(), voice, voice * 0.3f}), BASS);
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
        for (int i = 1; i <= 30; i++) beat.hear(now + i * 50, new float[]{0, 0, 0}, BASS);
        assertFalse("1.5 s of silence", beat.steady(now + 30 * 50));
    }

    @Test
    public void afterAGapInTheFramesItStartsAfresh() {
        Beat beat = new Beat();
        Random r = new Random(8);
        long now = play(beat, 0, 12, 120, KICK_ON_EVERY_BEAT, r);
        assertTrue(beat.steady(now));
        // the TV stalls for three seconds, then the song goes on: not nodded to until it's sure again
        now = play(beat, 15, 3, 120, KICK_ON_EVERY_BEAT, r);
        assertFalse(beat.steady(now));
        now = play(beat, 18, 8, 120, KICK_ON_EVERY_BEAT, r);
        assertTrue(beat.steady(now));
        assertEquals(120, beat.bpm(), 1.5);
    }

    @Test
    public void aNewTempoIsFollowed() {
        Beat beat = new Beat();
        Random r = new Random(5);
        play(beat, 0, 15, 120, KICK_ON_1_AND_3, r);
        assertTempo(120, beat);
        long now = play(beat, 15, 15, 96, KICK_ON_1_AND_3, r);
        assertTempo(96, beat);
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
