package com.camdeco.launcher;

/**
 * The beat of what's playing, for Nova's face to nod to (3.02).
 * <p>
 * {@link SoundWave} hands it each frame of the TV's sound as band levels, about 20 a second. Android hands the visualizer
 * every few milliseconds of sound scaled up or down to fill its range, so how loud a frame is says nothing about the
 * music; what does is how much of it is bass (3.03). A kick's thump makes the bass's share of the sound jump. For each
 * frame it keeps that jump, and a little of the share itself, over the last {@link #SPAN_MS}. Twice a second it looks
 * again: the tempo is where those rises repeat best (their autocorrelation,
 * a beat and two beats apart, leaning towards {@link #LIKELY_BPM} when a tempo and its double are about as good), then
 * pinned down to a tenth of a BPM, and the beat's place found, by lining the rises up against that tempo (their phase).
 * Songs with a kick on the beat (pop, dance, rock) are found; ones whose beat is carried by a snare or chords (much
 * hip-hop, ballads) mostly aren't, and the face then holds still rather than nod off the beat.
 * A beat clock runs at the tempo and is nudged part of the way towards each new finding, so a nod stays smooth while it
 * locks on, and a new tempo is only taken when it's found three times running (a song's change, not a fill).
 * <p>
 * It's {@link #steady} once the tempo has held for three seconds and the beat been kept for two and a half more (about
 * eight seconds into a song); when the rises don't repeat (talk,
 * a quiet passage, silence), or nothing has been heard for a second, it isn't. Pure Java and fed with times, so it's
 * tested away from a TV.
 */
final class Beat {
    static final double SLOWEST_BPM = 60, FASTEST_BPM = 180;
    /** The tempo it leans towards when a tempo and its half or double are about as good. */
    static final double LIKELY_BPM = 115;
    /** How quickly the lean falls away from it (in octaves). */
    static final double LEAN_OCTAVES = 0.75;
    /** How quickly a rise counts for less as it ages, when the beat's place is found. */
    static final double RECENT_MS = 8000;
    /** How much of the past it looks at. */
    static final long SPAN_MS = 12000;
    /** How often it looks again. */
    static final long EVERY_MS = 500;
    /**
     * A beat shows, on average, about this long after it sounded: frames come 50 ms apart, and a kick's share of the sound
     * goes on rising a little after its thump.
     */
    static final long LAG_MS = 65;
    /** How much the bass's share of a frame counts beside its jumps. */
    static final double SHARE_COUNTS = 1.0;
    /**
     * How well the rises must line up with the beat (0 to 1) for it to count, and below which it lets go. Songs with
     * drums measure 0.45 to 0.85; talk stays under 0.25, and only now and then reaches 0.4 for a few seconds.
     */
    static final double STEADY_AT = 0.38, LOST_AT = 0.28;
    /**
     * How well the rises repeat a beat or two beats apart (their autocorrelation) for it to count fully: two, for a song
     * whose kick falls on every other beat and the snare between is soft.
     */
    static final double REPEATS_FULLY = 0.5;
    /** A beat falling within this much of a beat of where the clock said counts as kept. */
    static final double KEPT_WITHIN = 0.12;
    /**
     * Looks running (half a second apart) that must find a steady beat before it counts: five, as talk now and then falls
     * in step for two seconds, hardly ever for two and a half.
     */
    static final int LOOKS_TO_START = 5;
    /** How far apart (a share of the tempo) the last six looks' tempos may be for it to have held. */
    static final double HOLDS_WITHIN = 0.02;
    /** Nothing heard for this long: no beat. */
    static final long DEAF_AFTER_MS = 1200;

    private static final int CAP = 320; // 16 s of frames at 20 a second
    private final long[] at = new long[CAP];
    private final float[] rise = new float[CAP];
    private int count, next;
    /** The last frame's bass share (its log), if there was one. */
    private double lastShare = Double.NaN;
    private long lastLook = Long.MIN_VALUE, lastHeard = Long.MIN_VALUE;

    /** The beat clock: {@code clockBeats} beats counted at {@code clockAt}, a beat {@code period} ms long. */
    private double clockBeats, period;
    private long clockAt;
    private boolean clockRunning, steady;
    /** How well the rises line up with the beat, smoothed (0 to 1). */
    private double strength;
    /** How often, lately, the beat has fallen where the clock said it would (0 to 1). */
    private double keeping;
    /** Looks running that found a steady beat. */
    private int run;
    /** The tempos the last few looks found (folded into one octave), and how many looks there have been. */
    private final double[] tempos = new double[6];
    private int looks;
    /** A different tempo found, and how many looks running have found it. */
    private double rival;
    private int rivalVotes;

    void reset() {
        count = next = 0;
        lastShare = Double.NaN;
        lastLook = lastHeard = Long.MIN_VALUE;
        clockRunning = steady = false;
        strength = keeping = 0;
        run = looks = 0;
        rivalVotes = 0;
    }

    /**
     * A frame of sound heard at {@code timeMs}: each band's level, lowest first, the first {@code bass} of them the bass
     * (below 150 Hz).
     */
    void hear(long timeMs, float[] levels, int bass) {
        double low = 0, all = 0;
        for (int c = 0; c < levels.length; c++) {
            double v = Math.max(0f, levels[c]);
            all += v;
            if (c < bass) low += v;
        }
        if (all <= 0) { // silence
            lastShare = Double.NaN;
            add(timeMs, 0f);
            return;
        }
        double share = (low + 1e-3) / (all + 1e-3), l = Math.log(share);
        double r = SHARE_COUNTS * share;
        if (!Double.isNaN(lastShare) && l > lastShare) r += l - lastShare; // the bass jumped: a kick
        lastShare = l;
        add(timeMs, (float) Math.max(r, 1e-6));
    }

    /** A frame's rise directly (for tests). */
    void add(long timeMs, float r) {
        // after a gap in the frames (the TV stalled), what came before can't be lined up with what comes now: start afresh
        if (count > 0 && timeMs - at[(next - 1 + CAP) % CAP] > DEAF_AFTER_MS) count = next = 0;
        at[next] = timeMs;
        rise[next] = r;
        next = (next + 1) % CAP;
        count = Math.min(count + 1, CAP);
        if (r > 0f) lastHeard = timeMs;
        if (lastLook == Long.MIN_VALUE || timeMs - lastLook >= EVERY_MS) {
            lastLook = timeMs;
            look(timeMs);
        }
    }

    /** Whether there's a beat to nod to at {@code nowMs}. */
    boolean steady(long nowMs) {
        return steady && clockRunning && nowMs - lastHeard < DEAF_AFTER_MS;
    }

    /** The tempo (beats a minute), or 0 before one is found. */
    double bpm() {
        return clockRunning ? 60000.0 / period : 0;
    }

    /** How well the rises line up with the beat, 0 to 1. */
    double strength() {
        return strength;
    }

    /** Beats counted at {@code nowMs}: whole on a beat, so its fraction is how far into the beat it is. */
    double beatsAt(long nowMs) {
        return clockRunning ? clockBeats + (nowMs - clockAt) / period : 0;
    }

    /** How long until the next beat. */
    long msToNextBeat(long nowMs) {
        if (!clockRunning) return 0;
        double b = beatsAt(nowMs);
        return Math.round((Math.ceil(b) - b) * period);
    }

    private void look(long now) {
        // the frames in the span, oldest first
        int m = 0;
        long[] t = new long[count];
        double[] s = new double[count];
        for (int k = 0; k < count; k++) {
            int i = (next - count + k + CAP) % CAP;
            if (at[i] > now - SPAN_MS) {
                t[m] = at[i];
                s[m] = rise[i];
                m++;
            }
        }
        if (m < 50 || t[m - 1] - t[0] < 3000) { // under about 3 seconds heard: too soon to say
            fade();
            return;
        }
        double dt = (t[m - 1] - t[0]) / (double) (m - 1); // a frame's spacing
        // softened a frame either side, so a beat that falls between frames repeats as clearly as one that doesn't
        double[] soft = new double[m];
        for (int i = 0; i < m; i++) soft[i] = 0.5 * s[i] + 0.25 * (s[Math.max(0, i - 1)] + s[Math.min(m - 1, i + 1)]);
        double mean = 0;
        for (int i = 0; i < m; i++) mean += soft[i];
        mean /= m;
        double zero = 0;
        for (int i = 0; i < m; i++) zero += (soft[i] - mean) * (soft[i] - mean);
        if (zero <= 1e-9) {
            fade();
            return;
        }
        // the rises' autocorrelation, frame by frame (a lag of L frames is L * dt ms), each lag scaled up for the
        // fewer pairs a short span has at long lags
        int maxLag = (int) Math.min(m - 2, Math.ceil(2 * 60000 / SLOWEST_BPM / dt) + 2);
        double[] ac = new double[maxLag + 1];
        for (int lag = 1; lag <= maxLag; lag++) {
            double sum = 0;
            for (int i = 0; i + lag < m; i++) sum += (soft[i] - mean) * (soft[i + lag] - mean);
            ac[lag] = sum / zero * m / (m - lag);
        }
        // the tempo where the rises repeat best, a beat and two beats apart, leaning towards the likely one; a kick on
        // every other beat with a snare between (no bass) is unlike itself a beat on, so that counts as nothing, not less
        double best = -1, bestBpm = 0;
        for (double bpm = SLOWEST_BPM; bpm <= FASTEST_BPM; bpm += 1) {
            double lag = 60000 / bpm / dt;
            double score = (Math.max(0, at(ac, lag)) + 0.5 * Math.max(0, at(ac, 2 * lag))) * lean(bpm);
            if (score > best) {
                best = score;
                bestBpm = bpm;
            }
        }
        // pinned down: the tempo, near it, at which the clear rises (above three quarters of them) line up best, and
        // where its beats fall
        double floor = quantile(s, m, 0.75);
        double[] found = pinDown(t, s, m, floor, now, bestBpm);
        // Twice as fast, if the rises line up much better there: a steady kick on every beat repeats as well two
        // beats apart, but lined up at half its tempo, every other kick falls half a turn round and they cancel.
        if (bestBpm * 2 <= FASTEST_BPM) {
            double[] twice = pinDown(t, s, m, floor, now, bestBpm * 2);
            double half = 60000 / bestBpm / 2 / dt;
            if (found[1] < 0.6 * twice[1]) found = twice;
        }
        double tempo = found[0], coherence = found[1], angle = found[2];
        double p = 60000 / tempo;
        // a beat falls at this time (the frames see a hit a little after it sounded)
        double beatAt = angle / (2 * Math.PI) * p - LAG_MS;
        double repeats = Math.max(0, Math.max(at(ac, p / dt), at(ac, 2 * p / dt)));
        double instant = Math.max(0, coherence) * Math.min(1, repeats / REPEATS_FULLY);
        strength = strength * 0.5 + instant * 0.5;
        // and does the beat keep falling where the clock said it would?
        double off = setClock(now, p, beatAt);
        keeping = keeping * 0.6 + (off < KEPT_WITHIN ? 0.4 : 0);
        // and has the tempo held? A song's holds to a fraction of a BPM; talk that happens to fall in step drifts
        tempos[looks++ % tempos.length] = octave(tempo);
        boolean holds = looks >= tempos.length && spread(tempos) <= HOLDS_WITHIN;
        run = strength >= STEADY_AT && keeping >= 0.75 && holds ? run + 1 : 0;
        steady = steady ? strength >= LOST_AT && keeping >= 0.35 && spread(tempos) <= 2 * HOLDS_WITHIN
                : run >= LOOKS_TO_START;
    }

    /** The tempo near {@code bpm} (within 3%) at which the rises line up best: {tempo, how well, angle}. */
    private static double[] pinDown(long[] t, double[] s, int m, double floor, long now, double bpm) {
        double[] lined = new double[2], best = {bpm, -1, 0};
        for (double b = bpm * 0.97; b <= bpm * 1.03; b += 0.1) {
            lineUp(t, s, m, floor, now, 60000 / b, lined);
            if (lined[0] > best[1]) {
                best[0] = b;
                best[1] = lined[0];
                best[2] = lined[1];
            }
        }
        return best;
    }

    /**
     * Sets the clock to the tempo and beats found, part of the way unless it's new, or a new tempo has stuck. Returns
     * how far off the clock was (in beats, 0 to 0.5), or 1 for a new tempo.
     */
    private double setClock(long now, double p, double beatAt) {
        double found = (now - beatAt) / p; // beats since a beat, at now
        if (!clockRunning) {
            startClock(now, p, found);
            return 1;
        }
        double ratio = p / period;
        if (Math.abs(ratio - 1) > 0.06) {
            // a different tempo: taken only when found three times running
            if (rivalVotes > 0 && Math.abs(p / rival - 1) < 0.04) rivalVotes++;
            else {
                rival = p;
                rivalVotes = 1;
            }
            if (rivalVotes >= 3) {
                startClock(now, p, found);
                rivalVotes = 0;
            } else {
                // keep counting at the old tempo
                clockBeats = beatsAt(now);
                clockAt = now;
            }
            return 1;
        }
        rivalVotes = 0;
        double ours = beatsAt(now);
        double err = frac(ours - found + 0.5) - 0.5; // how far ahead the clock is, in beats
        clockBeats = ours - 0.35 * err;
        clockAt = now;
        period += (p - period) * 0.3;
        return Math.abs(err);
    }

    private void startClock(long now, double p, double found) {
        period = p;
        clockAt = now;
        clockBeats = Math.floor(clockRunning ? beatsAt(now) : 0) + frac(found);
        clockRunning = true;
    }

    private void fade() {
        run = 0;
        strength *= 0.5;
        if (strength < LOST_AT) steady = false;
    }

    /**
     * How well the rises above {@code floor} line up at period {@code p} (0 to 1), the recent ones counting most, and
     * the angle (radians) of their beat: beats fall at {@code angle / 2π * p} plus whole periods.
     */
    private static void lineUp(long[] t, double[] s, int m, double floor, long now, double p, double[] out) {
        double re = 0, im = 0, total = 0;
        for (int i = 0; i < m; i++) {
            double w = (s[i] - floor) * Math.exp(-(now - t[i]) / RECENT_MS);
            if (w <= 0) continue;
            double a = 2 * Math.PI * mod(t[i], p) / p;
            re += w * Math.cos(a);
            im += w * Math.sin(a);
            total += w;
        }
        out[0] = total > 0 ? Math.hypot(re, im) / total : 0;
        out[1] = Math.atan2(im, re);
        if (out[1] < 0) out[1] += 2 * Math.PI;
    }

    private static double mod(long t, double p) {
        return t - Math.floor(t / p) * p;
    }

    /** The autocorrelation at a lag between frames, read between the two nearest. */
    private static double at(double[] ac, double lag) {
        int k = (int) Math.floor(lag);
        if (k < 1 || k + 1 >= ac.length) return 0;
        double f = lag - k;
        return ac[k] * (1 - f) + ac[k + 1] * f;
    }

    /** How much a tempo is leaned towards: 1 at {@link #LIKELY_BPM}, less an octave away. */
    private static double lean(double bpm) {
        double oct = Math.log(bpm / LIKELY_BPM) / Math.log(2);
        return Math.exp(-0.5 * oct * oct / (LEAN_OCTAVES * LEAN_OCTAVES));
    }

    /** A tempo folded into the octave from 90 to 180, so a tempo and its half or double read the same. */
    private static double octave(double bpm) {
        while (bpm < 90) bpm *= 2;
        while (bpm >= 180) bpm /= 2;
        return bpm;
    }

    /** How far apart the tempos are, as a share of their middle (an octave's ends counted as close). */
    private static double spread(double[] bpms) {
        double lo = Double.MAX_VALUE, hi = 0;
        for (double b : bpms) {
            double v = b < 120 && hiOf(bpms) > 160 ? b * 2 : b; // 91 and 179 are an octave's two ends
            lo = Math.min(lo, v);
            hi = Math.max(hi, v);
        }
        return (hi - lo) / ((hi + lo) / 2);
    }

    private static double hiOf(double[] bpms) {
        double hi = 0;
        for (double b : bpms) hi = Math.max(hi, b);
        return hi;
    }

    private static double quantile(double[] s, int m, double q) {
        double[] c = java.util.Arrays.copyOf(s, m);
        java.util.Arrays.sort(c);
        return c[(int) (q * (m - 1))];
    }

    private static double frac(double x) {
        return x - Math.floor(x);
    }
}
