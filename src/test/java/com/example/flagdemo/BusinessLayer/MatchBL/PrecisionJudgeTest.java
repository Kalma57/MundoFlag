package com.example.flagdemo.BusinessLayer.MatchBL;

import com.example.flagdemo.BusinessLayer.MatchBL.PrecisionJudgeBL.Verdict;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The PRECISION round rules: fewest guesses wins, 15 seconds to answer a find, ties go to the first find. */
class PrecisionJudgeTest {

    private static final double CAP = PrecisionJudgeBL.FLAGS_ROUND_CAP_SECONDS;

    /** A side that finds the target at {@code solvedAt} (null = never) after {@code count} guesses, {@code attempts} made so far. */
    private static PrecisionJudgeBL.Side side(Double solvedAt, int count, int attempts) {
        return new PrecisionJudgeBL.Side() {
            public Double solvedAt(double now) { return solvedAt != null && solvedAt <= now ? solvedAt : null; }
            public int solveCount() { return count; }
            public int attemptsAt(double t) { return attempts; }
        };
    }

    @Test
    void nobodyFoundItYet() {
        assertEquals(Verdict.PENDING, PrecisionJudgeBL.decide(30, CAP, side(null, 0, 3), side(null, 0, 2)));
    }

    @Test
    void nobodyFoundItInTimeIsADraw() {
        assertEquals(Verdict.DRAW, PrecisionJudgeBL.decide(CAP, CAP, side(null, 0, 9), side(null, 0, 9)));
    }

    @Test
    void theOtherSideStillHasTimeToBeatIt() {
        assertEquals(Verdict.PENDING, PrecisionJudgeBL.decide(25, CAP, side(20.0, 4, 4), side(null, 0, 2)));
    }

    @Test
    void fewerGuessesWinsEvenWhenFoundLater() {
        assertEquals(Verdict.B, PrecisionJudgeBL.decide(30, CAP, side(20.0, 4, 4), side(30.0, 3, 3)));
    }

    @Test
    void aTieGoesToTheFirstFind() {
        assertEquals(Verdict.A, PrecisionJudgeBL.decide(30, CAP, side(20.0, 4, 4), side(30.0, 4, 4)));
    }

    @Test
    void usingUpTheCountWithoutFindingItEndsTheRound() {
        assertEquals(Verdict.A, PrecisionJudgeBL.decide(25, CAP, side(20.0, 4, 4), side(null, 0, 4)));
    }

    @Test
    void theGraceTimeRunsOut() {
        assertEquals(Verdict.A, PrecisionJudgeBL.decide(20 + PrecisionJudgeBL.GRACE_SECONDS, CAP, side(20.0, 4, 4), side(null, 0, 1)));
    }

    @Test
    void aFindAfterTheGraceTimeDoesNotCount() {
        // B finds it in fewer guesses, but only after A's 15 seconds were over
        assertEquals(Verdict.A, PrecisionJudgeBL.decide(60, CAP, side(20.0, 4, 4), side(40.0, 2, 2)));
    }

    @Test
    void graceLeftCountsDownFromTheFirstFind() {
        assertEquals(-1, PrecisionJudgeBL.graceLeft(10, side(null, 0, 1), side(null, 0, 1)));
        assertEquals(10, PrecisionJudgeBL.graceLeft(25, side(20.0, 4, 4), side(null, 0, 1)), 1e-9);
    }
}
