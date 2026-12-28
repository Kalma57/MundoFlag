package com.example.flagdemo.BusinessLayer.MatchBL;

/**
 * Decides a PRECISION round ({@link MatchRule#PRECISION}): fewer guesses wins, a tie goes to
 * whoever found the target first.
 *
 * Once one side has found the target in N guesses, the other side has {@link #GRACE_SECONDS}
 * to beat it - and the round ends early as soon as they have used N guesses without finding
 * it (from then on they can at best tie, and a tie goes to the side that found it first).
 * If nobody finds the target within the round's time cap, the round is a draw and nobody scores.
 *
 * Works the same for a computer opponent, whose whole round is planned in advance (its find
 * may be "in the future" of the moment this is asked - {@link Side#solvedAt} only reports it
 * once it has happened), and for two human players.
 */
public final class PrecisionJudgeBL {

    /** Time the other side gets once one side has found the target. */
    public static final double GRACE_SECONDS = 15;
    public static final double FLAGS_ROUND_CAP_SECONDS = 180;
    public static final double GLOBE_ROUND_CAP_SECONDS = 240;

    public enum Verdict { PENDING, A, B, DRAW }

    /** One side of the round, as seen at round-elapsed time {@code now}. */
    public interface Side {
        /** Round-elapsed second at which this side found the target, or null if it hasn't (yet, as of now). */
        Double solvedAt(double now);
        /** Guesses this side needed (only meaningful once solved). */
        int solveCount();
        /** Guesses this side had made by round-elapsed time {@code t} (t <= now). */
        int attemptsAt(double t);
    }

    private PrecisionJudgeBL() {}

    public static Verdict decide(double now, double capSeconds, Side a, Side b) {
        Double ta = a.solvedAt(now), tb = b.solvedAt(now);
        if (ta == null && tb == null) return now >= capSeconds ? Verdict.DRAW : Verdict.PENDING;

        boolean aFirst = tb == null || (ta != null && ta <= tb);
        Side first = aFirst ? a : b, other = aFirst ? b : a;
        double firstAt = aFirst ? ta : tb;
        Double otherAt = aFirst ? tb : ta;
        Verdict firstWins = aFirst ? Verdict.A : Verdict.B, otherWins = aFirst ? Verdict.B : Verdict.A;

        double deadline = firstAt + GRACE_SECONDS;
        if (otherAt != null && otherAt <= deadline) {
            return other.solveCount() < first.solveCount() ? otherWins : firstWins;
        }
        if (other.attemptsAt(Math.min(now, deadline)) >= first.solveCount()) return firstWins;
        if (now >= deadline) return firstWins;
        return Verdict.PENDING;
    }

    /** Seconds the other side has left to beat the first find, or -1 if nobody has found the target yet. */
    public static double graceLeft(double now, Side a, Side b) {
        Double ta = a.solvedAt(now), tb = b.solvedAt(now);
        if (ta == null && tb == null) return -1;
        double first = ta == null ? tb : (tb == null ? ta : Math.min(ta, tb));
        return Math.max(0, first + GRACE_SECONDS - now);
    }
}
