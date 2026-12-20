package com.example.flagdemo.BusinessLayer.BorderHopBL;

import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Border Hop's map, daily pick and rules, against the real country database. */
class BorderHopTest {

    private static CountryController cc;
    private static BorderGraphBL graph;

    @BeforeAll
    static void load() {
        cc = new CountryController(new CountryRepository());
        graph = BorderGraphBL.get(cc);
    }

    @Test
    void theMapLinksTheWholeWorldThroughTheAgreedCrossings() {
        assertTrue(graph.playableCodes().size() >= 165, "playable countries: " + graph.playableCodes().size());
        assertTrue(graph.neighbors("USA").contains("RUS"), "Bering Strait");
        assertTrue(graph.neighbors("GBR").contains("FRA"), "Channel Tunnel");
        assertTrue(graph.neighbors("JPN").contains("KOR"));
        // left out on purpose
        assertFalse(graph.isPlayable(cc.getCountryByName("Madagascar")));
        assertFalse(graph.isPlayable(cc.getCountryByName("Malta")));
        assertFalse(graph.isPlayable(cc.getCountryByName("Sri Lanka")));
        assertFalse(graph.isPlayable(cc.getCountryByName("Haiti")), "Haiti/Dominican Republic are cut off from the rest");
        // Brazil to Spain goes around the world
        assertFalse(graph.cheapestRoute("BRA", "ESP", Set.of()).isEmpty());
    }

    @Test
    void everyDayGetsAPuzzleOfItsDifficulty() {
        LocalDate day = LocalDate.of(2027, 1, 1);
        Set<String> pairs = new HashSet<>();
        for (int i = 0; i < 730; i++, day = day.plusDays(1)) {
            BorderHopPuzzle p = BorderHopSelectorBL.puzzleFor(graph, day, null);
            assertEquals(BorderHopDifficulty.forDate(day), p.difficulty());
            assertTrue(p.difficulty().accepts(p.minimumGuesses()), day + ": " + p.minimumGuesses() + " for " + p.difficulty());
            assertTrue(graph.isEndpointCandidate(p.startIso3()) && graph.isEndpointCandidate(p.goalIso3()));
            assertNotEquals(p.startIso3(), p.goalIso3());
            pairs.add(p.startIso3() + "-" + p.goalIso3());
        }
        assertTrue(pairs.size() > 700, "puzzles should rarely repeat, got " + pairs.size() + " different in 730 days");
    }

    @Test
    void theSameDayAlwaysGivesTheSamePuzzle() {
        LocalDate day = LocalDate.of(2027, 3, 14);
        assertEquals(BorderHopSelectorBL.puzzleFor(graph, day, null), BorderHopSelectorBL.puzzleFor(graph, day, null));
    }

    @Test
    void theDailyQuizCountryIsNeverTheStartOrGoal() {
        LocalDate day = LocalDate.of(2027, 5, 2);
        BorderHopPuzzle p = BorderHopSelectorBL.puzzleFor(graph, day, null);
        BorderHopPuzzle without = BorderHopSelectorBL.puzzleFor(graph, day, p.startIso3());
        assertNotEquals(p.startIso3(), without.startIso3());
        assertNotEquals(p.startIso3(), without.goalIso3());
    }

    @Test
    void namingTheShortestRouteInAnyOrderSolvesIt() {
        BorderHopPuzzle p = BorderHopSelectorBL.puzzleFor(graph, LocalDate.of(2027, 1, 8), null); // a Friday: hard
        List<String> middle = new ArrayList<>(p.shortestRoute().subList(1, p.shortestRoute().size() - 1));
        Collections.reverse(middle);
        BorderHopGameBL game = new BorderHopGameBL(p);
        // a country far off the route first: accepted, graded as off-route, does not solve anything
        String far = graph.playableCodes().stream()
                .filter(c -> !p.shortestRoute().contains(c))
                .max(Comparator.comparingInt(c -> graph.distancesFrom(p.startIso3()).get(c) + graph.distancesFrom(p.goalIso3()).get(c)))
                .orElseThrow();
        assertEquals(BorderHopGameBL.GuessOutcome.ACCEPTED, game.guess(graph.country(far), graph));
        assertTrue(game.extraCrossings(far, graph.distancesFrom(p.startIso3()), graph.distancesFrom(p.goalIso3())) > 2);

        for (int i = 0; i < middle.size(); i++) {
            assertEquals(BorderHopGameBL.Status.PLAYING, game.getStatus());
            assertEquals(BorderHopGameBL.GuessOutcome.ACCEPTED, game.guess(graph.country(middle.get(i)), graph));
            assertEquals(0, game.extraCrossings(middle.get(i), graph.distancesFrom(p.startIso3()), graph.distancesFrom(p.goalIso3())));
        }
        assertEquals(BorderHopGameBL.Status.SOLVED, game.getStatus());
        assertEquals(p.shortestRoute().size(), game.playerRoute(graph).size());
        assertEquals(BorderHopGameBL.GuessOutcome.GAME_OVER, game.guess(graph.country(far), graph));
    }

    @Test
    void refusedGuessesDoNotCount() {
        BorderHopPuzzle p = BorderHopSelectorBL.puzzleFor(graph, LocalDate.of(2027, 1, 4), null);
        BorderHopGameBL game = new BorderHopGameBL(p);
        assertEquals(BorderHopGameBL.GuessOutcome.UNKNOWN_COUNTRY, game.guess(null, graph));
        assertEquals(BorderHopGameBL.GuessOutcome.NO_LAND_ROUTE, game.guess(cc.getCountryByName("Iceland"), graph));
        assertEquals(BorderHopGameBL.GuessOutcome.IS_START_OR_GOAL, game.guess(graph.country(p.startIso3()), graph));
        assertTrue(game.getGuesses().isEmpty());
    }

    @Test
    void theHintNamesACountryOnAShortWayAndCountsOnce() {
        BorderHopPuzzle p = BorderHopSelectorBL.puzzleFor(graph, LocalDate.of(2027, 1, 6), null);
        BorderHopGameBL game = new BorderHopGameBL(p);
        String hinted = game.hint(graph);
        assertNotNull(hinted);
        assertEquals(0, game.extraCrossings(hinted, graph.distancesFrom(p.startIso3()), graph.distancesFrom(p.goalIso3())));
        assertEquals(1, game.getGuesses().size());
        assertNull(game.hint(graph), "one hint a day");
    }
}
