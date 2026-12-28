package com.example.flagdemo.BusinessLayer.MatchBL;

/**
 * How a "Best of N" round of Flags or Globe is won.
 *
 * SPEED - the first side to find the target wins the round (the original format).
 * PRECISION - the side that finds it in fewer guesses wins; a tie goes to whoever found it first.
 * Both sides start from the same random opening guess, which is shown to both and not counted.
 * See {@link PrecisionJudgeBL} for when a round ends.
 *
 * In a Blitz (no rounds) SPEED counts right answers and PRECISION counts points: {@link BlitzScoring}.
 */
public enum MatchRule {
    SPEED,
    PRECISION;

    public static MatchRule parse(String value) {
        return "PRECISION".equalsIgnoreCase(value) ? PRECISION : SPEED;
    }
}
