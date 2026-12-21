package com.example.flagdemo.BusinessLayer.MatchBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.GlobeMatchBL.PvpGlobeMatchEngineBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** PRECISION (fewest guesses wins) in the vs-friend engines, played through quickly with no waiting. */
class PvpPrecisionTest {

    private static CountryController cc;

    @BeforeAll
    static void load() {
        cc = new CountryController(new CountryRepository());
    }

    /** A flag-game country that isn't the current target. */
    private static String wrongFlag(CountryBL target) throws Exception {
        for (CountryBL c : cc.getFlagGameCountries()) if (!c.getName().equals(target.getName())) return c.getName();
        throw new IllegalStateException();
    }

    private static String wrongGlobe(CountryBL target) {
        for (CountryBL c : cc.getAllCountries())
            if (!c.getName().equals(target.getName()) && !(c.getLatitude() == 0.0 && c.getLongitude() == 0.0)) return c.getName();
        throw new IllegalStateException();
    }

    private static void nextRound(PvpMatchEngineBL e) throws Exception {
        e.markReady(1);
        e.markReady(2);
        e.advanceToNextRound();
    }

    @Test
    void flagsFewerGuessesWinsAndTiesGoToTheFirstFind() throws Exception {
        PvpMatchEngineBL e = new PvpMatchEngineBL(cc, DifficultyLevel.HARD, 3);
        e.setRule(MatchRule.PRECISION);
        e.startMatch();

        // the shared opening guess is there and is never the answer
        assertNotNull(e.getOpeningCountry());
        assertNotEquals(e.getCurrentTarget(), e.getOpeningCountry());
        assertNotNull(e.getOpeningResult(1));

        // round 1: player 2 is already at 2 wrong guesses when player 1 finds it in 1 -> decided at once
        String target = e.getCurrentTarget().getName();
        e.submitGuess(2, wrongFlag(e.getCurrentTarget()));
        e.submitGuess(2, wrongFlag(e.getCurrentTarget()));
        assertFalse(e.isRoundOver());
        e.submitGuess(1, target);
        assertTrue(e.isRoundOver());
        assertEquals(PvpRoundWinner.PLAYER1, e.getCurrentRoundWinner());

        // round 2: player 1 finds it in 2, player 2 still has time and finds it in 1 -> player 2
        nextRound(e);
        assertEquals(2, e.getRoundNumber());
        target = e.getCurrentTarget().getName();
        e.submitGuess(1, wrongFlag(e.getCurrentTarget()));
        e.submitGuess(1, target);
        assertFalse(e.isRoundOver(), "player 2 has 15 seconds to beat 2 guesses");
        assertNull(e.submitGuess(1, target), "no more guesses once you've found it");
        e.submitGuess(2, target);
        assertEquals(PvpRoundWinner.PLAYER2, e.getCurrentRoundWinner());

        // round 3: both find it in 2 -> the first find wins the tie
        nextRound(e);
        target = e.getCurrentTarget().getName();
        e.submitGuess(2, wrongFlag(e.getCurrentTarget()));
        e.submitGuess(2, target);
        e.submitGuess(1, wrongFlag(e.getCurrentTarget()));
        assertFalse(e.isRoundOver());
        e.submitGuess(1, target);
        assertEquals(PvpRoundWinner.PLAYER2, e.getCurrentRoundWinner());
        assertEquals(1, e.getScore(1));
        assertEquals(2, e.getScore(2));
        // every round is on record for both screens: counts, and who found it first on a tie
        assertEquals(3, e.getPrecisionHistory().size());
        PrecisionRoundInfo r1 = e.getPrecisionHistory().get(0);
        assertEquals(1, r1.countA());
        assertNull(r1.countB(), "player 2 never found round 1");
        PrecisionRoundInfo r3 = e.getPrecisionHistory().get(2);
        assertEquals(2, r3.countA());
        assertEquals(2, r3.countB());
        assertTrue(r3.atB() <= r3.atA(), "player 2 found round 3 first");
        assertEquals(2, r3.toMap(false).get("myCount"));
    }

    @Test
    void aFindAfterTheGraceTimeIsNotShownAsFound() {
        PrecisionRoundInfo p = PrecisionRoundInfo.of(1, 10.0, 4, 40.0, 2);
        assertEquals(4, p.countA());
        assertNull(p.countB());
        PrecisionRoundInfo q = PrecisionRoundInfo.of(1, 10.0, 4, 20.0, 2);
        assertEquals(2, q.countB());
    }

    @Test
    void flagsSpeedIsUnchanged() throws Exception {
        PvpMatchEngineBL e = new PvpMatchEngineBL(cc, DifficultyLevel.HARD, 2);
        e.startMatch();
        assertNull(e.getOpeningCountry());
        e.submitGuess(2, wrongFlag(e.getCurrentTarget()));
        e.submitGuess(1, e.getCurrentTarget().getName());
        assertEquals(PvpRoundWinner.PLAYER1, e.getCurrentRoundWinner());
    }

    @Test
    void globeFewerGuessesWinsAndHintsCountAsGuesses() {
        PvpGlobeMatchEngineBL e = new PvpGlobeMatchEngineBL(cc, 3);
        e.setRule(MatchRule.PRECISION);
        e.startMatch();
        assertNotNull(e.getOpeningCountry());
        assertNotEquals(e.getCurrentTarget(), e.getOpeningCountry());

        // player 1: one hint + the right answer = 2; player 2 then misses twice -> player 1 wins
        String target = e.getCurrentTarget().getName();
        e.useHint(1);
        assertEquals(1, e.getAttempts(1));
        e.submitGuess(1, target);
        assertEquals(2, e.getSolveCount(1));
        assertFalse(e.isRoundOver());
        e.submitGuess(2, wrongGlobe(e.getCurrentTarget()));
        assertFalse(e.isRoundOver());
        e.submitGuess(2, wrongGlobe(e.getCurrentTarget()));
        assertTrue(e.isRoundOver());
        assertEquals(PvpRoundWinner.PLAYER1, e.getCurrentRoundWinner());
    }
}
