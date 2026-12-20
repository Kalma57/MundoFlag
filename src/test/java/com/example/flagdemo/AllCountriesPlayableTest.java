package com.example.flagdemo;

import com.example.flagdemo.BusinessLayer.BorderHopBL.BorderGraphBL;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalAiOpponentPlan;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalAiOpponentPlanFactory;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalOptionsBuilder;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalQuestionOptions;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalQuizMode;
import com.example.flagdemo.BusinessLayer.CapitalGlobeBL.CapitalGlobeAiOpponentPlanFactory;
import com.example.flagdemo.BusinessLayer.CapitalGlobeBL.CapitalGlobeTargetPicker;
import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.FlagsBL.GuessResultBL;
import com.example.flagdemo.BusinessLayer.GlobeBL.GuessResultGlobeBL;
import com.example.flagdemo.BusinessLayer.GlobeMatchBL.GlobeAiOpponentPlan;
import com.example.flagdemo.BusinessLayer.GlobeMatchBL.GlobeAiOpponentPlanFactory;
import com.example.flagdemo.BusinessLayer.MatchBL.AiOpponentPlan;
import com.example.flagdemo.BusinessLayer.MatchBL.AiOpponentPlanFactory;
import com.example.flagdemo.BusinessLayer.MatchBL.AiSkillLevel;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.text.Normalizer;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every country every game can ask about can actually be answered: typing its name (also without
 * accents, in lower case) finds it and counts as correct, its picture and options are fine, and
 * the computer opponent always finishes a round against it at every level.
 */
class AllCountriesPlayableTest {

    private static CountryController cc;

    @BeforeAll
    static void load() {
        cc = new CountryController(new CountryRepository());
    }

    private static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static boolean onGlobe(CountryBL c) {
        return !(c.getLatitude() == 0.0 && c.getLongitude() == 0.0);
    }

    @Test
    void everyCountryNameFindsItsCountry() {
        List<String> problems = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CountryBL c : cc.getAllCountries()) {
            if (!seen.add(c.getName())) problems.add("duplicate name: " + c.getName());
            for (String typed : List.of(c.getName(), plain(c.getName()), c.getName().toUpperCase(Locale.ROOT), "  " + c.getName() + " ")) {
                CountryBL found = cc.getCountryByName(typed);
                if (found == null || !found.getName().equals(c.getName())) problems.add("'" + typed + "' -> " + (found == null ? "nothing" : found.getName()));
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void flagsEveryTargetCanBeGuessedOnBothLevels() {
        List<String> problems = new ArrayList<>();
        List<CountryBL> pool = cc.getFlagGameCountries();
        assertTrue(pool.size() > 200, "flag pool is " + pool.size());
        CountryBL other = pool.get(0);
        for (CountryBL target : pool) {
            if (target.getFlagImage() == null) { problems.add("no flag image: " + target.getName()); continue; }
            CountryBL guessed = cc.getFlagGameCountryByName(plain(target.getName()));
            if (guessed == null) { problems.add("can't type: " + target.getName()); continue; }
            for (DifficultyLevel d : DifficultyLevel.values()) {
                GuessResultBL right = d == DifficultyLevel.EASY
                        ? new GuessResultBL(guessed, target, d, null) : new GuessResultBL(guessed, target, d);
                if (!right.isCorrect()) problems.add(d + " not correct: " + target.getName());
            }
            CountryBL wrong = other.getName().equals(target.getName()) ? pool.get(1) : other;
            if (new GuessResultBL(wrong, target, DifficultyLevel.HARD).isCorrect()) problems.add("wrong guess counted: " + target.getName());
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void globeEveryTargetCanBeGuessed() {
        List<String> problems = new ArrayList<>();
        CountryBL far = cc.getCountryByName("New Zealand");
        int n = 0;
        for (CountryBL target : cc.getAllCountries()) {
            if (!onGlobe(target)) continue;
            n++;
            GuessResultGlobeBL r = new GuessResultGlobeBL(cc.getCountryByName(plain(target.getName())), target);
            if (!r.isCorrect()) problems.add("not correct: " + target.getName());
            if (!target.getName().equals(far.getName())) {
                GuessResultGlobeBL w = new GuessResultGlobeBL(far, target);
                if (w.isCorrect() || w.getColorHex() == null || w.getProximityLevel() == null || !(w.getDistance() >= 0))
                    problems.add("bad wrong-guess result: " + target.getName());
            }
        }
        assertTrue(n > 200, "globe pool is " + n);
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void capitalQuizEveryTargetHasFourGoodOptions() {
        List<String> problems = new ArrayList<>();
        for (CapitalQuizMode mode : CapitalQuizMode.values()) {
            for (CountryBL target : CapitalOptionsBuilder.eligibleTargets(cc)) {
                CapitalQuestionOptions o = CapitalOptionsBuilder.build(cc, mode, target);
                List<String> texts = o.getOptionTexts();
                String expected = mode == CapitalQuizMode.FLAG_TO_CAPITAL ? target.getCapital() : target.getName();
                if (texts.size() != 4) problems.add(mode + " " + target.getName() + ": " + texts.size() + " options");
                else if (new HashSet<>(texts).size() != 4) problems.add(mode + " " + target.getName() + ": repeated option " + texts);
                else if (!expected.equals(texts.get(o.getCorrectIndex()))) problems.add(mode + " " + target.getName() + ": right answer is " + texts.get(o.getCorrectIndex()));
                for (String t : texts) if (t == null || t.isBlank() || t.equalsIgnoreCase("unknown")) problems.add(mode + " " + target.getName() + ": empty option");
                for (CountryBL oc : o.getOptionCountries())
                    if (!oc.equals(target) && target.getCapital().equalsIgnoreCase(oc.getCapital()))
                        problems.add(mode + " " + target.getName() + ": " + oc.getName() + " has the same capital - two right answers");
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void capitalGlobeEveryTargetCanBeGuessed() {
        List<String> problems = new ArrayList<>();
        List<CountryBL> pool = CapitalGlobeTargetPicker.eligibleTargets(cc);
        assertTrue(pool.size() > 150, "capital globe pool is " + pool.size());
        for (CountryBL target : pool) {
            if (!new GuessResultGlobeBL(cc.getCountryByName(plain(target.getName())), target).isCorrect())
                problems.add("not correct: " + target.getName());
            if (target.getCapital() == null || target.getCapital().isBlank()) problems.add("no capital: " + target.getName());
            for (CountryBL other : pool)
                if (!other.equals(target) && target.getCapital().equalsIgnoreCase(other.getCapital()))
                    problems.add("capital " + target.getCapital() + " asked for both " + target.getName() + " and " + other.getName());
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void borderHopEveryPlayableCountryCanBeTyped() {
        BorderGraphBL graph = BorderGraphBL.get(cc);
        List<String> problems = new ArrayList<>();
        for (String iso : graph.playableCodes()) {
            CountryBL c = graph.country(iso);
            if (c == null) { problems.add("no country for " + iso); continue; }
            CountryBL typed = cc.getCountryByName(plain(c.getName()));
            if (typed == null || !iso.equals(typed.getIso3())) problems.add("typing " + c.getName() + " -> " + (typed == null ? "nothing" : typed.getIso3()));
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    /** Representative targets: big, small, island, accented, territory, both hemispheres. */
    private static List<CountryBL> sample(List<CountryBL> pool) {
        List<CountryBL> out = new ArrayList<>();
        for (int i = 0; i < pool.size(); i += Math.max(1, pool.size() / 25)) out.add(pool.get(i));
        for (String n : List.of("France", "United States", "Brazil", "Japan", "South Africa", "Australia", "Côte d’Ivoire", "Vatican City", "Fiji", "Greenland")) {
            CountryBL c = cc.getCountryByName(n);
            if (c != null && pool.contains(c)) out.add(c);
        }
        return out;
    }

    @Test
    void theComputerAlwaysFinishesARound() {
        List<String> problems = new ArrayList<>();
        for (AiSkillLevel level : AiSkillLevel.values()) {
            for (CountryBL t : sample(cc.getFlagGameCountries())) {
                for (DifficultyLevel d : DifficultyLevel.values()) {
                    AiOpponentPlan p = AiOpponentPlanFactory.createPlan(level, cc, t, d);
                    if (!p.isSolved(p.getSolveTimeSeconds()) || p.getSolveTimeSeconds() > 180 || p.getTotalAttempts() < 1)
                        problems.add("flags " + level + " " + d + " " + t.getName() + ": " + p.getSolveTimeSeconds() + "s");
                }
            }
            for (CountryBL t : sample(cc.getAllCountries().stream().filter(AllCountriesPlayableTest::onGlobe).toList())) {
                GlobeAiOpponentPlan p = GlobeAiOpponentPlanFactory.createPlan(level, cc, t);
                if (!p.isSolved(p.getSolveTimeSeconds()) || p.getSolveTimeSeconds() > 240 || p.getTotalAttempts() < 1)
                    problems.add("globe " + level + " " + t.getName() + ": " + p.getSolveTimeSeconds() + "s");
            }
            for (int i = 0; i < 50; i++) {
                CapitalAiOpponentPlan c = CapitalAiOpponentPlanFactory.createPlan(level);
                CapitalAiOpponentPlan g = CapitalGlobeAiOpponentPlanFactory.createPlan(level);
                if (!(c.getAnswerTimeSeconds() > 0 && c.getAnswerTimeSeconds() < 15)) problems.add("capital " + level + ": " + c.getAnswerTimeSeconds());
                if (!(g.getAnswerTimeSeconds() > 0 && g.getAnswerTimeSeconds() < 30)) problems.add("capital globe " + level + ": " + g.getAnswerTimeSeconds());
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void countryOfTheDayEveryPossibleCountryCanBeFinished() {
        List<String> problems = new ArrayList<>();
        for (CountryBL target : CapitalGlobeTargetPicker.dailyQuizPool(cc)) {
            // stage 2: naming every neighbour (typed in lower case, no accents) completes it
            com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizStage2EngineBL s2 =
                    new com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizStage2EngineBL(cc, target);
            List<CountryBL> toFind = s2.getNeighborsToFind();
            if (toFind.isEmpty()) { problems.add(target.getName() + ": nothing to find in stage 2"); continue; }
            if (toFind.contains(target)) problems.add(target.getName() + ": asked to find itself");
            for (CountryBL n : toFind) {
                if (!s2.guess(plain(n.getName()), cc).isNeighbor()) problems.add(target.getName() + ": neighbour " + n.getName() + " not accepted");
            }
            if (!s2.isComplete()) problems.add(target.getName() + ": stage 2 not complete after naming all " + toFind.size());
            // stage 3: the capital question has four options and one right answer
            CapitalQuestionOptions o = CapitalOptionsBuilder.build(cc, CapitalQuizMode.FLAG_TO_CAPITAL, target);
            if (o.getOptionTexts().size() != 4 || !target.getCapital().equals(o.getOptionTexts().get(o.getCorrectIndex())))
                problems.add(target.getName() + ": stage 3 options " + o.getOptionTexts());
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
