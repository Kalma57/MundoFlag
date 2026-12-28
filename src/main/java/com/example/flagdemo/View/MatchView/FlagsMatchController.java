package com.example.flagdemo.View.MatchView;

import com.example.flagdemo.BusinessLayer.MatchBL.MatchRule;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.FlagsBL.GuessResultBL;
import com.example.flagdemo.BusinessLayer.MatchBL.AiSkillLevel;
import com.example.flagdemo.BusinessLayer.MatchBL.FlagsMatchEngineBL;
import com.example.flagdemo.BusinessLayer.MatchBL.MatchRoundResult;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ViewModel.MatchVM.FlagsMatchViewModel;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.SQLException;
import java.util.*;

/**
 * View layer for the 1v1 Flags Match mode.
 *
 * "Best of N" (3, 5, or 7) vs an AI opponent. Both sides guess the same flag every round; the human
 * only ever sees their own guesses in full — the opponent (AI) is shown only as a
 * percentage/attempt-count progress indicator (see /status/ajax), never as real flags
 * or country names. This mirrors how a real vs-friend match will work later: no client
 * ever gets to see the other player's actual guesses, only their live progress.
 *
 * Uses the same per-window session-isolation pattern as Flags/Globe (a UUID matchId
 * stored as "matchVM_<matchId>" in the session) since, for now, both sides of the match
 * (human + AI) live inside a single browser session.
 */
@Controller
@RequestMapping("/Flags/match")
public class FlagsMatchController {

    private static final Set<Integer> VALID_BEST_OF = Set.of(3, 5, 7);

    private final CountryController countryController;

    public FlagsMatchController(CountryController countryController) {
        this.countryController = countryController;
    }

    private static final Set<String> VALID_MATCH_TYPES = Set.of("BEST_3", "BEST_5", "BEST_7", "BLITZ_60", "BLITZ_120");

    /** The one setup page: every choice, including SPEED / PRECISION and a match length of rounds or a Blitz. */
    @GetMapping("")
    public String setup(
            @RequestParam(name = "matchType", defaultValue = "BEST_3") String matchType,
            @RequestParam(name = "rule", defaultValue = "SPEED") String rule,
            Model model) {

        model.addAttribute("rule", MatchRule.parse(rule).name());
        model.addAttribute("matchType", VALID_MATCH_TYPES.contains(matchType) ? matchType : "BEST_3");
        return "FlagsScreens/FlagsMatchLobbyScreen";
    }

    /** Old addresses of the separate setup steps. */
    @GetMapping({"/format", "/lobby"})
    public String oldSetup(@RequestParam(name = "rule", required = false) String rule) {
        return "redirect:/Flags/match" + (rule == null ? "" : "?rule=" + MatchRule.parse(rule).name());
    }

    @GetMapping("/start")
    public String start(
            @RequestParam(name = "difficulty", defaultValue = "HARD") DifficultyLevel difficulty,
            @RequestParam(name = "aiLevel", defaultValue = "MEDIUM") AiSkillLevel aiLevel,
            @RequestParam(name = "bestOf", defaultValue = "3") int bestOf,
            @RequestParam(name = "rule", defaultValue = "SPEED") String ruleParam,
            @RequestParam(name = "matchType", required = false) String matchType,
            Model model,
            HttpSession session) throws SQLException {

        // The setup page sends one length: rounds (played here) or a Blitz (which has its own game page)
        if (matchType != null && VALID_MATCH_TYPES.contains(matchType)) {
            int length = Integer.parseInt(matchType.substring(matchType.indexOf('_') + 1));
            if (matchType.startsWith("BLITZ_")) {
                return "redirect:/Flags/match/blitz/start?durationSeconds=" + length
                        + "&aiLevel=" + aiLevel.name() + "&difficulty=" + difficulty.name() + "&rule=" + MatchRule.parse(ruleParam).name();
            }
            bestOf = length;
        }
        bestOf = normalizeBestOf(bestOf);
        int pointsToWin = (bestOf + 1) / 2;

        String matchId = UUID.randomUUID().toString();

        MatchRule rule = MatchRule.parse(ruleParam);
        FlagsMatchViewModel viewModel = new FlagsMatchViewModel(countryController, difficulty, aiLevel, pointsToWin);
        viewModel.getEngine().setRule(rule);
        viewModel.startMatch();

        session.setAttribute("matchVM_" + matchId, viewModel);

        model.addAttribute("matchId", matchId);
        model.addAttribute("viewModel", viewModel);
        model.addAttribute("difficulty", difficulty);
        model.addAttribute("aiLevel", aiLevel);
        model.addAttribute("bestOf", bestOf);
        model.addAttribute("rule", rule.name());

        return "FlagsScreens/FlagsMatchScreen";
    }

    private int normalizeBestOf(int bestOf) {
        return VALID_BEST_OF.contains(bestOf) ? bestOf : 3;
    }

    @PostMapping("/guess/ajax")
    @ResponseBody
    public Map<String, Object> guessAjax(
            @RequestParam("matchId") String matchId,
            @RequestParam("countryName") String countryName,
            HttpSession session) {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        GuessResultBL result = viewModel.humanGuess(countryName);
        return buildStatePayload(viewModel, result);
    }

    @PostMapping("/giveup/ajax")
    @ResponseBody
    public Map<String, Object> giveUpAjax(
            @RequestParam("matchId") String matchId,
            HttpSession session) {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        viewModel.humanGiveUpRound();
        return buildStatePayload(viewModel, null);
    }

    @GetMapping("/status/ajax")
    @ResponseBody
    public Map<String, Object> statusAjax(
            @RequestParam("matchId") String matchId,
            HttpSession session) {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        viewModel.refreshAiTimeout();
        return buildStatePayload(viewModel, null);
    }

    @PostMapping("/pause/ajax")
    @ResponseBody
    public Map<String, Object> pauseAjax(
            @RequestParam("matchId") String matchId,
            HttpSession session) {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        viewModel.pauseMatch();
        return buildStatePayload(viewModel, null);
    }

    @PostMapping("/resume/ajax")
    @ResponseBody
    public Map<String, Object> resumeAjax(
            @RequestParam("matchId") String matchId,
            HttpSession session) {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        viewModel.resumeMatch();
        return buildStatePayload(viewModel, null);
    }

    @PostMapping("/nextRound/ajax")
    @ResponseBody
    public Map<String, Object> nextRoundAjax(
            @RequestParam("matchId") String matchId,
            HttpSession session) throws SQLException {

        FlagsMatchViewModel viewModel = (FlagsMatchViewModel) session.getAttribute("matchVM_" + matchId);
        if (viewModel == null) return Collections.emptyMap();

        viewModel.advanceToNextRound();
        return buildStatePayload(viewModel, null);
    }

    /**
     * Builds the JSON payload sent to the frontend after any Match action. Always includes
     * score/round/timing/opponent-progress info; includes the last human guess's images only
     * when a fresh guess was just made, and reveals the target flag/name only once the round
     * (and thus the answer) is actually over.
     */
    private Map<String, Object> buildStatePayload(FlagsMatchViewModel viewModel, GuessResultBL lastGuess) {
        FlagsMatchEngineBL engine = viewModel.getEngine();
        Map<String, Object> data = new HashMap<>();

        data.put("humanScore", engine.getHumanScore());
        data.put("aiScore", engine.getAiScore());
        data.put("roundNumber", engine.getRoundNumber());
        data.put("pointsToWin", engine.getPointsToWin());
        data.put("bestOf", engine.getBestOf());
        data.put("humanAttempts", engine.getHumanAttemptsThisRound());
        data.put("matchElapsedSeconds", engine.getMatchElapsedSeconds());
        data.put("roundElapsedSeconds", engine.getRoundElapsedSeconds());
        data.put("paused", engine.isPaused());

        // Opponent progress — percentage/attempt-count only, never real guesses
        double roundElapsed = engine.getRoundElapsedSeconds();
        boolean hasPlan = engine.getAiPlan() != null;
        data.put("aiAttempts", hasPlan ? engine.getAiPlan().getAttemptsSoFar(roundElapsed) : 0);
        data.put("aiProgressPercent", hasPlan ? engine.getAiPlan().getProgressPercent(roundElapsed) : 0);

        // PRECISION (fewest guesses wins): the shared opening guess and who has found the target so far
        data.put("rule", engine.getRule().name());
        if (engine.getLastPrecisionRound() != null) data.put("precisionRound", engine.getLastPrecisionRound().toMap(true));
        if (engine.getRule() == MatchRule.PRECISION) {
            data.put("humanSolved", engine.isHumanSolved());
            data.put("humanSolveCount", engine.getHumanSolveCount());
            boolean aiSolved = engine.isAiSolved();
            data.put("aiSolved", aiSolved);
            if (aiSolved) data.put("aiSolveCount", engine.getAiSolveCount());
            data.put("graceLeft", engine.getGraceLeft());
            GuessResultBL opening = engine.getOpeningResult();
            if (opening != null) {
                data.put("openingName", opening.getGuessedCountry().getName());
                data.put("openingFlagBase64", opening.getGuessedFlagBase64());
                data.put("openingResultBase64", opening.getFlagDifferencesBase64());
            }
        }

        boolean roundOver = engine.isRoundOver();
        data.put("roundOver", roundOver);
        data.put("roundWinner", engine.getCurrentRoundWinner().name());
        data.put("matchOver", engine.isMatchOver());
        data.put("matchWinner", engine.getMatchWinner().name());

        if (engine.isMatchOver()) {
            List<Map<String, Object>> history = new ArrayList<>();
            int roundIndex = 0;
            for (MatchRoundResult round : engine.getRoundHistory()) {
                Map<String, Object> roundData = new HashMap<>();
                roundData.put("roundNumber", round.getRoundNumber());
                roundData.put("winner", round.getWinner().name());
                roundData.put("targetCountryName", round.getTargetCountryName());
                roundData.put("humanAttempts", round.getHumanAttempts());
                roundData.put("aiAttempts", round.getAiAttempts());

                CountryBL roundTarget = countryController.getCountryByName(round.getTargetCountryName());
                if (roundTarget != null) {
                    roundData.put("targetFlagBase64", encodeToBase64(roundTarget.getFlagImage()));
                }

                if (roundIndex < engine.getPrecisionHistory().size())
                    roundData.put("precision", engine.getPrecisionHistory().get(roundIndex).toMap(true));
                roundIndex++;
                history.add(roundData);
            }
            data.put("roundHistory", history);
        }

        if (lastGuess != null) {
            data.put("guessedName", lastGuess.getGuessedCountry().getName());
            data.put("guessedFlagBase64", lastGuess.getGuessedFlagBase64());
            data.put("resultFlagBase64", lastGuess.getFlagDifferencesBase64());
            data.put("correct", lastGuess.isCorrect());
        }

        if (roundOver) {
            CountryBL target = engine.getCurrentTarget();
            data.put("targetCountryName", target.getName());
            data.put("targetFlagBase64", encodeToBase64(target.getFlagImage()));
        }

        return data;
    }

    private String encodeToBase64(BufferedImage image) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            return Base64.getEncoder().encodeToString(baos.toByteArray());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
