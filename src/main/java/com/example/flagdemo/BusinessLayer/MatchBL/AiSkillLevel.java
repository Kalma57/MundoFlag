package com.example.flagdemo.BusinessLayer.MatchBL;

/**
 * How fast/accurate the AI opponent is in a 1v1 Match.
 *
 * This is intentionally a separate concept from {@link com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel},
 * which only controls how much visual information the human player receives about their
 * own flag guesses. AiSkillLevel only controls the AI opponent's simulated speed/accuracy.
 */
public enum AiSkillLevel {
    EASY,
    MEDIUM,
    HARD,
    /** Flags, Globe and Capital Globe only (Capital's quizzes offer EXPERT at this level's numbers). */
    VERY_HARD,
    EXPERT;

    /** The label shown on buttons and badges, e.g. "VERY HARD". */
    public String getLabel() {
        return name().replace('_', ' ');
    }

    /** CSS class used by the lobby cards and in-game badges, e.g. "very-hard". */
    public String getCssClass() {
        return name().toLowerCase().replace('_', '-');
    }
}
