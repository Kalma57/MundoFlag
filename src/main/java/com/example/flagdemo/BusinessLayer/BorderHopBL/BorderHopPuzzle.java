package com.example.flagdemo.BusinessLayer.BorderHopBL;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.List;

/**
 * One day's Border Hop: travel from {@code startIso3} to {@code goalIso3} through neighbouring
 * countries. {@code shortestRoute} is one shortest route (both ends included), so the fewest
 * countries a player must name is {@code shortestRoute.size() - 2}.
 */
public record BorderHopPuzzle(LocalDate date,
                              String startIso3,
                              String goalIso3,
                              BorderHopDifficulty difficulty,
                              List<String> shortestRoute) implements Serializable {

    /** The fewest countries that must be named to connect the two ends. */
    public int minimumGuesses() {
        return Math.max(0, shortestRoute.size() - 2);
    }
}
