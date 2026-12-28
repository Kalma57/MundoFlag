package com.example.flagdemo.BusinessLayer.MatchBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.GlobeMatchBL.GlobeBlitzEngineBL;
import com.example.flagdemo.BusinessLayer.GlobeMatchBL.PvpGlobeBlitzEngineBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Blitz played by PRECISION (points for few guesses) and by SPEED (number of right answers). */
class BlitzPrecisionTest {

    private static CountryController cc;

    @BeforeAll
    static void load() {
        cc = new CountryController(new CountryRepository());
    }

    /** A country of both games that isn't the given one. */
    private static String wrong(CountryBL target) {
        for (CountryBL c : cc.getFlagGameCountries())
            if (!c.getName().equals(target.getName()) && !(c.getLatitude() == 0.0 && c.getLongitude() == 0.0)) return c.getName();
        throw new IllegalStateException();
    }

    @Test
    void pointsGoFromFiveDownToOne() {
        int[] expected = {5, 4, 3, 2, 1, 1, 1};
        for (int i = 0; i < expected.length; i++) assertEquals(expected[i], BlitzScoring.pointsFor(i + 1));
        List<BlitzFlagResult> history = List.of(
                new BlitzFlagResult(1, "A", true, 1, 3), new BlitzFlagResult(2, "B", false, 2, 0),
                new BlitzFlagResult(3, "C", true, 9, 3));
        assertEquals(6, BlitzScoring.score(MatchRule.PRECISION, history)); // a skip gives nothing
        assertEquals(2, BlitzScoring.score(MatchRule.SPEED, history));
    }

    @Test
    void theFreeGuessIsNeverTheAnswer() {
        List<CountryBL> queue = cc.getFlagGameCountries();
        for (int run = 0; run < 50; run++) {
            List<CountryBL> openings = BlitzScoring.openingsFor(queue);
            assertEquals(queue.size(), openings.size());
            for (int i = 0; i < queue.size(); i++) assertNotEquals(queue.get(i), openings.get(i));
        }
    }

    @Test
    void friendFlagsFewerRightAnswersCanWinOnPoints() throws Exception {
        for (DifficultyLevel level : DifficultyLevel.values()) {
            PvpBlitzEngineBL e = new PvpBlitzEngineBL(cc, level, 1.5);
            e.setRule(MatchRule.PRECISION);
            e.startMatch();
            assertEquals(e.getOpening(1).getGuessedCountry(), e.getOpening(2).getGuessedCountry()); // shared
            assertEquals(0, e.getAttemptsThisFlag(1));                                              // and free

            assertNull(e.submitGuess(1, "Nowhereland")); // a typo costs nothing
            assertTrue(e.submitGuess(1, e.getCurrentTarget(1).getName()).isCorrect());
            assertEquals(5, e.getScore(1));

            for (int flag = 0; flag < 2; flag++) { // two flags, five wrong guesses each: 1 + 1
                for (int i = 0; i < 5; i++) e.submitGuess(2, wrong(e.getCurrentTarget(2)));
                e.submitGuess(2, e.getCurrentTarget(2).getName());
            }
            e.giveUpFlag(2);
            assertEquals(2, e.getScore(2));
            assertEquals(2, e.getCorrectCount(2));
            Thread.sleep(1600);
            e.refreshState();
            assertEquals(PvpRoundWinner.PLAYER1, e.getMatchWinner());
        }
    }

    @Test
    void friendGlobeScoresByTheRule() throws Exception {
        for (MatchRule rule : MatchRule.values()) {
            PvpGlobeBlitzEngineBL e = new PvpGlobeBlitzEngineBL(cc, 0.6);
            e.setRule(rule);
            e.startMatch();
            boolean precision = rule == MatchRule.PRECISION;
            assertEquals(precision, e.getOpening(1) != null);
            e.submitGuess(1, e.getCurrentTarget(1).getName());
            for (int i = 0; i < 2; i++) {
                for (int k = 0; k < 4; k++) e.submitGuess(2, wrong(e.getCurrentTarget(2)));
                e.submitGuess(2, e.getCurrentTarget(2).getName());
            }
            assertEquals(precision ? 5 : 1, e.getScore(1));
            assertEquals(2, e.getScore(2));
            Thread.sleep(700);
            e.refreshState();
            assertEquals(precision ? PvpRoundWinner.PLAYER1 : PvpRoundWinner.PLAYER2, e.getMatchWinner());
        }
    }

    @Test
    void computerFlagsAndGlobeGivePoints() {
        FlagsBlitzEngineBL f = new FlagsBlitzEngineBL(cc, DifficultyLevel.EASY, AiSkillLevel.EASY, 60);
        f.setRule(MatchRule.PRECISION);
        f.startMatch();
        assertNotNull(f.getHumanOpening());
        CountryBL first = f.getHumanOpening().getGuessedCountry();
        f.humanGuess(wrong(f.getCurrentHumanTarget()));
        f.humanGuess(f.getCurrentHumanTarget().getName());
        assertEquals(4, f.getHumanScore());
        assertNotSame(first, f.getCurrentHumanTarget());
        assertNotNull(f.getHumanOpening());

        GlobeBlitzEngineBL g = new GlobeBlitzEngineBL(cc, AiSkillLevel.EASY, 60);
        g.setRule(MatchRule.PRECISION);
        g.startMatch();
        assertNotEquals(g.getCurrentHumanTarget(), g.getHumanOpening().getGuessedCountry());
        g.humanGuess(g.getCurrentHumanTarget().getName());
        g.humanGiveUpFlag();
        assertEquals(5, g.getHumanScore());

        FlagsBlitzEngineBL speed = new FlagsBlitzEngineBL(cc, DifficultyLevel.HARD, AiSkillLevel.EASY, 60);
        speed.startMatch();
        assertNull(speed.getHumanOpening());
        speed.humanGuess(wrong(speed.getCurrentHumanTarget()));
        speed.humanGuess(speed.getCurrentHumanTarget().getName());
        assertEquals(1, speed.getHumanScore());
    }
}
