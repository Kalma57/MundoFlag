package com.example.flagdemo.BusinessLayer.CapitalBL;

import com.example.flagdemo.BusinessLayer.MatchBL.PvpRoundWinner;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/** Both sides reaching the target in the same round doesn't end the match: play on until one is ahead. */
class CapitalTieBreakTest {

    /** Skips the short pause between rounds. */
    private static void nextRound(PvpCapitalQuizEngineBL e) throws Exception {
        Method m = PvpCapitalQuizEngineBL.class.getDeclaredMethod("startNextRound");
        m.setAccessible(true);
        m.invoke(e);
    }

    private static void play(PvpCapitalQuizEngineBL e, boolean p1Right, boolean p2Right) throws Exception {
        int right = e.getCurrentOptions().getCorrectIndex();
        int wrong = (right + 1) % e.getCurrentOptions().getOptionTexts().size();
        e.submitAnswer(1, p1Right ? right : wrong);
        e.submitAnswer(2, p2Right ? right : wrong);
        assertTrue(e.isRoundOver());
    }

    @Test
    void levelOnTheDoorstepTheFasterRightAnswerWins() throws Exception {
        PvpCapitalQuizEngineBL e = new PvpCapitalQuizEngineBL(new CountryController(new CountryRepository()),
                CapitalQuizMode.FLAG_TO_CAPITAL, 3);
        e.startMatch();

        play(e, true, true);
        nextRound(e);
        play(e, true, true);
        assertEquals(2, e.getScore(1));
        assertEquals(2, e.getScore(2));
        nextRound(e);
        assertTrue(e.isTieBreak(), "2-2 with 3 to win: the next round is a decider");

        // both right again: player 1 answered first, so only player 1 scores
        int right = e.getCurrentOptions().getCorrectIndex();
        e.submitAnswer(1, right);
        Thread.sleep(30);
        e.submitAnswer(2, right);
        assertTrue(e.isMatchOver());
        assertEquals(3, e.getScore(1));
        assertEquals(2, e.getScore(2));
        assertTrue(e.isLastDecidedBySpeed());
        assertTrue(e.getLastSpeedGapSeconds() > 0);
        assertEquals(PvpRoundWinner.PLAYER1, e.getMatchWinner());
    }

    @Test
    void aMissInTheDeciderStillLosesIt() throws Exception {
        PvpCapitalQuizEngineBL e = new PvpCapitalQuizEngineBL(new CountryController(new CountryRepository()),
                CapitalQuizMode.CAPITAL_TO_COUNTRY, 1);
        e.startMatch();
        assertTrue(e.isTieBreak());
        play(e, false, true);                 // player 2 is slower but right
        assertTrue(e.isMatchOver());
        assertFalse(e.isLastDecidedBySpeed());
        assertEquals(PvpRoundWinner.PLAYER2, e.getMatchWinner());
    }
}
