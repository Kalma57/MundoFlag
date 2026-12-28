package com.example.flagdemo.BusinessLayer.BorderHopBL;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * How hard a day's Border Hop is, measured by the number of countries in between the start and
 * the goal on the shortest route. The difficulty follows the week, like a newspaper puzzle:
 * easy early in the week, building up to the very hard Sunday route.
 */
public enum BorderHopDifficulty {
    EASY("Easy", 0, 4),
    MEDIUM("Medium", 5, 9),
    HARD("Hard", 10, 14),
    VERY_HARD("Very Hard", 15, 99);

    private final String label;
    private final int minBetween;
    private final int maxBetween;

    BorderHopDifficulty(String label, int minBetween, int maxBetween) {
        this.label = label;
        this.minBetween = minBetween;
        this.maxBetween = maxBetween;
    }

    public String getLabel() { return label; }
    public String getCssClass() { return name().toLowerCase().replace('_', '-'); }

    public boolean accepts(int countriesBetween) {
        return countriesBetween >= minBetween && countriesBetween <= maxBetween;
    }

    public static BorderHopDifficulty forDate(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return switch (day) {
            case MONDAY, TUESDAY -> EASY;
            case WEDNESDAY, THURSDAY -> MEDIUM;
            case FRIDAY, SATURDAY -> HARD;
            case SUNDAY -> VERY_HARD;
        };
    }
}
