package com.example.flagdemo.BusinessLayer.MatchBL;

import java.util.HashMap;
import java.util.Map;

/**
 * How a PRECISION round went for both sides: how many guesses each needed (null = didn't find it
 * in time) and when, in round seconds, each found it - so both players can see the other's result,
 * and on equal counts by how much the first find came earlier.
 */
public record PrecisionRoundInfo(int roundNumber, Integer countA, Integer countB, Double atA, Double atB)
        implements java.io.Serializable {

    /** The round as seen by side A (viewerIsA) or side B: "my" and "opponent's" numbers. */
    public Map<String, Object> toMap(boolean viewerIsA) {
        Map<String, Object> m = new HashMap<>();
        m.put("myCount", viewerIsA ? countA : countB);
        m.put("oppCount", viewerIsA ? countB : countA);
        m.put("myAt", viewerIsA ? atA : atB);
        m.put("oppAt", viewerIsA ? atB : atA);
        return m;
    }

    /**
     * Builds the record from each side's find, keeping only finds the rules count: a find after the
     * other side's {@link PrecisionJudgeBL#GRACE_SECONDS} were over doesn't count.
     */
    public static PrecisionRoundInfo of(int roundNumber, Double atA, int countA, Double atB, int countB) {
        if (atA != null && atB != null) {
            if (atB > atA + PrecisionJudgeBL.GRACE_SECONDS) atB = null;
            else if (atA > atB + PrecisionJudgeBL.GRACE_SECONDS) atA = null;
        }
        return new PrecisionRoundInfo(roundNumber, atA == null ? null : countA, atB == null ? null : countB, atA, atB);
    }
}
