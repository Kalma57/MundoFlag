package com.example.flagdemo.BusinessLayer.BorderHopBL;

import com.example.flagdemo.BusinessLayer.CountryBL;

import java.io.Serializable;
import java.util.*;

/**
 * One player's attempt at a day's {@link BorderHopPuzzle}.
 *
 * The player may name any country, in any order - also one that touches nothing they have so
 * far. The puzzle is solved the moment the named countries, together with the start and the
 * goal, form an unbroken chain of neighbours from one end to the other. There is no limit on
 * guesses: everyone finishes, and the result is how many countries they named compared with
 * the day's minimum.
 *
 * Each named country is graded by how far off the shortest route it is: "extra" is
 * (borders from the start to it) + (borders from it to the goal) - (borders on the shortest
 * route), i.e. how many extra crossings a route through it costs. 0 means it lies on a
 * shortest route.
 */
public class BorderHopGameBL implements Serializable {

    public enum Status { PLAYING, SOLVED, GAVE_UP }

    public enum GuessOutcome { ACCEPTED, UNKNOWN_COUNTRY, NO_LAND_ROUTE, ALREADY_NAMED, IS_START_OR_GOAL, GAME_OVER }

    /** A named country; {@code fromHint} when the hint button revealed it (it still counts as a guess). */
    public record Guess(String iso3, boolean fromHint) implements Serializable {}

    /** One hint a day: enough to get unstuck, not enough to be walked to the goal. */
    public static final int MAX_HINTS = 1;

    private final BorderHopPuzzle puzzle;
    private final List<Guess> guesses = new ArrayList<>();
    private Status status = Status.PLAYING;

    public BorderHopGameBL(BorderHopPuzzle puzzle) {
        this.puzzle = puzzle;
    }

    public synchronized GuessOutcome guess(CountryBL country, BorderGraphBL graph) {
        if (status != Status.PLAYING) return GuessOutcome.GAME_OVER;
        if (country == null) return GuessOutcome.UNKNOWN_COUNTRY;
        if (!graph.isPlayable(country)) return GuessOutcome.NO_LAND_ROUTE;
        String iso = country.getIso3();
        if (iso.equals(puzzle.startIso3()) || iso.equals(puzzle.goalIso3())) return GuessOutcome.IS_START_OR_GOAL;
        if (namedCodes().contains(iso)) return GuessOutcome.ALREADY_NAMED;
        guesses.add(new Guess(iso, false));
        checkSolved(graph);
        return GuessOutcome.ACCEPTED;
    }

    /**
     * Names, for the player, the next country on the cheapest way to finish from what they
     * already have (countries they named are free to pass through). Counts as a guess.
     * Returns the revealed iso3, or null when the game is over.
     */
    public synchronized String hint(BorderGraphBL graph) {
        if (status != Status.PLAYING || getHintsUsed() >= MAX_HINTS) return null;
        Set<String> named = namedCodes();
        List<String> route = graph.cheapestRoute(puzzle.startIso3(), puzzle.goalIso3(), named);
        for (String iso : route) {
            if (iso.equals(puzzle.startIso3()) || iso.equals(puzzle.goalIso3()) || named.contains(iso)) continue;
            guesses.add(new Guess(iso, true));
            checkSolved(graph);
            return iso;
        }
        return null;
    }

    public synchronized void giveUp() {
        if (status == Status.PLAYING) status = Status.GAVE_UP;
    }

    private void checkSolved(BorderGraphBL graph) {
        if (!graph.routeWithin(puzzle.startIso3(), puzzle.goalIso3(), namedCodes()).isEmpty()) {
            status = Status.SOLVED;
        }
    }

    // -------------------- Read-only views --------------------

    public synchronized Set<String> namedCodes() {
        Set<String> codes = new LinkedHashSet<>();
        for (Guess g : guesses) codes.add(g.iso3());
        return codes;
    }

    /** Extra border crossings a route through {@code iso3} costs compared with the shortest route. */
    public int extraCrossings(String iso3, Map<String, Integer> fromStart, Map<String, Integer> fromGoal) {
        int shortest = puzzle.shortestRoute().size() - 1;
        return fromStart.getOrDefault(iso3, 99) + fromGoal.getOrDefault(iso3, 99) - shortest;
    }

    /** The route the player built (start ... goal through their countries), once solved. */
    public synchronized List<String> playerRoute(BorderGraphBL graph) {
        if (status != Status.SOLVED) return List.of();
        return graph.routeWithin(puzzle.startIso3(), puzzle.goalIso3(), namedCodes());
    }

    /** Countries linked by an unbroken chain to the start or to the goal (drawn brighter on the globe). */
    public synchronized Set<String> connectedCodes(BorderGraphBL graph) {
        Set<String> named = namedCodes();
        Set<String> connected = new HashSet<>(graph.reachableWithin(puzzle.startIso3(), named));
        connected.addAll(graph.reachableWithin(puzzle.goalIso3(), named));
        return connected;
    }

    /**
     * Which chain each named country belongs to: "start" (linked to the start), "goal" (linked to the goal),
     * "route" (on the finished route), "joined" (linked, once the chains have met, but not on the route)
     * or "none" (not linked to either end yet).
     */
    public synchronized Map<String, String> chainSides(BorderGraphBL graph) {
        Set<String> named = namedCodes();
        Set<String> fromStart = graph.reachableWithin(puzzle.startIso3(), named);
        Set<String> fromGoal = graph.reachableWithin(puzzle.goalIso3(), named);
        Set<String> route = new HashSet<>(playerRoute(graph));
        Map<String, String> sides = new java.util.LinkedHashMap<>();
        for (Guess g : guesses) {
            String c = g.iso3();
            String side;
            if (route.contains(c)) side = "route";
            else if (fromStart.contains(c) && fromGoal.contains(c)) side = "joined";
            else if (fromStart.contains(c)) side = "start";
            else if (fromGoal.contains(c)) side = "goal";
            else side = "none";
            sides.put(c, side);
        }
        return sides;
    }

    public BorderHopPuzzle getPuzzle() { return puzzle; }
    public synchronized List<Guess> getGuesses() { return List.copyOf(guesses); }
    public synchronized Status getStatus() { return status; }
    public synchronized int getHintsUsed() { return (int) guesses.stream().filter(Guess::fromHint).count(); }
}
