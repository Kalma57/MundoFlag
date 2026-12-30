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

/** Blitz played by PRECISION (Flags: points for few guesses; Globe: a tie goes to fewer guesses) and by SPEED (number of right answers). */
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
    void globeCountsCountriesAndATieGoesToFewerGuesses() throws Exception {
        for (MatchRule rule : MatchRule.values()) {
            boolean precision = rule == MatchRule.PRECISION;
            PvpGlobeBlitzEngineBL tie = new PvpGlobeBlitzEngineBL(cc, 0.6), more = new PvpGlobeBlitzEngineBL(cc, 0.6);
            for (PvpGlobeBlitzEngineBL e : List.of(tie, more)) {
                e.setRule(rule);
                e.startMatch();
                assertEquals(precision, e.getOpening(1) != null);
                e.submitGuess(1, wrong(e.getCurrentTarget(1)));
                e.submitGuess(1, e.getCurrentTarget(1).getName());
                e.submitGuess(2, e.getCurrentTarget(2).getName());
                assertEquals(1, e.getScore(1));      // never points, however many guesses
                assertEquals(1, e.getScore(2));
            }
            more.submitGuess(1, more.getCurrentTarget(1).getName());
            Thread.sleep(700);
            tie.refreshState();
            more.refreshState();
            assertEquals(precision ? PvpRoundWinner.PLAYER2 : PvpRoundWinner.DRAW, tie.getMatchWinner());
            assertEquals(PvpRoundWinner.PLAYER1, more.getMatchWinner());
        }
    }

    /** A page that stops asking (a locked phone) must not stop the computer's score. */
    @Test
    void theComputerKeepsPlayingWhileNobodyAsks() throws Exception {
        FlagsBlitzEngineBL f = new FlagsBlitzEngineBL(cc, DifficultyLevel.EASY, AiSkillLevel.EXPERT, 25);
        f.startMatch();
        java.lang.reflect.Field start = FlagsBlitzEngineBL.class.getDeclaredField("matchStartTimeMillis");
        start.setAccessible(true);
        start.setLong(f, System.currentTimeMillis() - 60_000);
        f.refreshAiProgress();
        assertTrue(f.isMatchOver());
        assertTrue(f.getAiCorrectCount() > 0);
        assertTrue(f.getAiHistory().stream().mapToDouble(BlitzFlagResult::getTimeTakenSeconds).sum() < 25);
    }

    @Test
    void computerFlagsGivePointsAndGlobeCounts() {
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
        assertEquals(1, g.getHumanScore());

        FlagsBlitzEngineBL speed = new FlagsBlitzEngineBL(cc, DifficultyLevel.HARD, AiSkillLevel.EASY, 60);
        speed.startMatch();
        assertNull(speed.getHumanOpening());
        speed.humanGuess(wrong(speed.getCurrentHumanTarget()));
        speed.humanGuess(speed.getCurrentHumanTarget().getName());
        assertEquals(1, speed.getHumanScore());
    }
}
