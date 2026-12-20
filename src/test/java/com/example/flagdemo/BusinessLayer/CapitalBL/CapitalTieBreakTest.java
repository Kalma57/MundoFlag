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
    void bothReachingTheTargetTogetherGoesToATieBreak() throws Exception {
        PvpCapitalQuizEngineBL e = new PvpCapitalQuizEngineBL(new CountryController(new CountryRepository()),
                CapitalQuizMode.FLAG_TO_CAPITAL, 3);
        e.startMatch();

        for (int i = 0; i < 3; i++) {
            if (i > 0) nextRound(e);
            play(e, true, true);
        }
        assertEquals(3, e.getScore(1));
        assertEquals(3, e.getScore(2));
        assertFalse(e.isMatchOver());
        assertTrue(e.isTieBreak());

        nextRound(e);
        play(e, true, true);           // still level - keep going
        assertFalse(e.isMatchOver());

        nextRound(e);
        play(e, false, true);          // player 2 pulls ahead
        assertTrue(e.isMatchOver());
        assertFalse(e.isTieBreak());
        assertEquals(PvpRoundWinner.PLAYER2, e.getMatchWinner());
    }
}
