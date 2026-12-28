package com.example.flagdemo.BusinessLayer.MatchBL;

import com.example.flagdemo.BusinessLayer.CountryBL;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Scoring of a Blitz, shared by the Flags and Globe engines.
 *
 * SPEED - one for every right answer.
 * PRECISION - points: {@value #FIRST_GUESS_POINTS} for a right first guess, one less for every extra
 * guess, never less than {@value #MIN_POINTS}. A skipped flag or country gives nothing.
 */
public final class BlitzScoring {

    public static final int FIRST_GUESS_POINTS = 5;
    public static final int MIN_POINTS = 1;

    private BlitzScoring() {}

    public static int pointsFor(int attempts) {
        return Math.max(MIN_POINTS, FIRST_GUESS_POINTS + 1 - Math.max(1, attempts));
    }

    /** What decides the Blitz: the number of right answers, or the points in PRECISION. */
    public static int score(MatchRule rule, List<BlitzFlagResult> history) {
        return history.stream().filter(BlitzFlagResult::isSolved)
                .mapToInt(r -> rule == MatchRule.PRECISION ? pointsFor(r.getAttempts()) : 1).sum();
    }

    /**
     * PRECISION: the free opening guess of every target in the queue, by the same position, so both
     * sides start each one from the same guess. Never the target itself.
     */
    public static List<CountryBL> openingsFor(List<CountryBL> queue) {
        Random random = new Random();
        List<CountryBL> openings = new ArrayList<>(queue.size());
        for (CountryBL target : queue) {
            CountryBL opening;
            do {
                opening = queue.get(random.nextInt(queue.size()));
            } while (opening.equals(target));
            openings.add(opening);
        }
        return openings;
    }
}
