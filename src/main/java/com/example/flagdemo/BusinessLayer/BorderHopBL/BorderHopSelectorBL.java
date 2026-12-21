package com.example.flagdemo.BusinessLayer.BorderHopBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizSelectorBL;
import com.example.flagdemo.DataAccessLayer.CountryController;

import java.time.LocalDate;
import java.util.*;

/**
 * Picks the day's Border Hop. The pick is random but seeded by the date, so every player gets
 * the same two countries without anything being stored, and the route length matches the day's
 * {@link BorderHopDifficulty}.
 *
 * The Daily Quiz country is never the start or the goal: Border Hop shows both names on the
 * screen, which would give the quiz's answer away. The quiz country can change during the first
 * minutes after a restart (until the research agent's file is loaded), so a pick that would use
 * either the old or the new quiz country is simply skipped; any other pick stays the same.
 */
public final class BorderHopSelectorBL {

    private static final int MAX_TRIES = 400;

    private BorderHopSelectorBL() {}

    public static BorderHopPuzzle puzzleFor(CountryController cc, LocalDate date) {
        String quizIso3 = null;
        try {
            CountryBL quizCountry = DailyQuizSelectorBL.getTodaysSelection(cc, null, date).getCountry();
            if (quizCountry != null) quizIso3 = quizCountry.getIso3();
        } catch (Exception ignored) {
            // the quiz has its own fallbacks; Border Hop just does without the exclusion
        }
        return puzzleFor(BorderGraphBL.get(cc), date, quizIso3);
    }

    static BorderHopPuzzle puzzleFor(BorderGraphBL graph, LocalDate date, String excludedIso3) {
        BorderHopDifficulty difficulty = BorderHopDifficulty.forDate(date);
        List<String> candidates = new ArrayList<>();
        for (String iso : graph.playableCodes()) {
            if (graph.isEndpointCandidate(iso) && !iso.equals(excludedIso3)) candidates.add(iso);
        }
        Random random = new Random(date.toEpochDay() * 7_919L + 104_729L);

        for (int attempt = 0; attempt < MAX_TRIES; attempt++) {
            String start = candidates.get(random.nextInt(candidates.size()));
            Map<String, Integer> dist = graph.distancesFrom(start);
            List<String> goals = new ArrayList<>();
            for (String iso : candidates) {
                Integer d = dist.get(iso);
                if (d != null && d > 0 && difficulty.accepts(d - 1)) goals.add(iso);
            }
            if (goals.isEmpty()) continue;
            String goal = goals.get(random.nextInt(goals.size()));
            // Either end may be the start
            if (random.nextBoolean()) { String t = start; start = goal; goal = t; }
            List<String> route = graph.cheapestRoute(start, goal, Set.of());
            return new BorderHopPuzzle(date, start, goal, difficulty, route);
        }
        // Practically unreachable (every difficulty has hundreds of pairs) - any connected pair will do
        String start = candidates.get(0);
        String goal = candidates.get(candidates.size() - 1);
        return new BorderHopPuzzle(date, start, goal, difficulty, graph.cheapestRoute(start, goal, Set.of()));
    }
}
