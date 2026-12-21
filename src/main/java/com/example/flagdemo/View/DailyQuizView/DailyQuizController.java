package com.example.flagdemo.View.DailyQuizView;

import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalOptionsBuilder;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalQuestionOptions;
import com.example.flagdemo.BusinessLayer.CapitalBL.CapitalQuizMode;
import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizDevConfig;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizNeighborGuessResult;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizPlayedGuardBL;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizSelection;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizSelectorBL;
import com.example.flagdemo.BusinessLayer.DailyQuizBL.DailyQuizStage2EngineBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.GlobeBL.GuessResultGlobeBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.GuessResultBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ViewModel.FlagsVM.FlagsViewModel;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * View layer for the Daily Quiz. The whole play-through lives on one page
 * (see DailyQuizPlayScreen.html) that reveals each stage in place rather than
 * navigating - stage 1 reuses the Flags guess/diff mechanic pinned to
 * today's country (see DailyQuizSelectorBL), stage 2 shows that country
 * highlighted on the globe and has the player name every neighbor (see
 * DailyQuizStage2EngineBL), stage 3 is a 4-option capital pick reusing
 * {@link CapitalOptionsBuilder} exactly as-is (the target is already known
 * by this point, so no new options logic was needed), and stage 4 shows the
 * research agent's own write-up of why this country was picked (see
 * DailyQuizSelectorBL/DailyQuizSelection). Nothing that gives an answer away
 * reaches the client before the player has earned it: the target only after
 * stage 1, and stage 3's correct option plus stage 4's content only once
 * stage 3 is answered (graded here, see /stage3/answer).
 *
 * gameId is deterministic ("daily-" + the selection's date), not a random
 * UUID, specifically so the session attributes below are addressable again
 * on a later visit the same day - that is the entire resume mechanism: no
 * database involved, just reusing whatever the session already has in
 * memory. It naturally stops working the same way the once-per-day cookie's
 * enforcement does - a different browser, an expired session, or the server
 * restarting all lose it - see DailyQuizPlayedGuardBL's own note.
 */
@Controller
@RequestMapping("/DailyQuiz")
public class DailyQuizController {

    private final CountryController countryController;

    public DailyQuizController(CountryController countryController) {
        this.countryController = countryController;
    }

    /**
     * Entry point. Three outcomes:
     *  - brand new attempt today: creates fresh state, marks the cookie, renders stage 1.
     *  - an attempt is already in progress in THIS session (resumeStage's session
     *    key holds view/engine objects, no /complete call yet): renders the exact
     *    same page, but with resuming=true so the client fetches /resume and jumps
     *    back to wherever it left off instead of starting stage 1 over.
     *  - already fully completed, or the cookie says played but this session has
     *    no memory of it (expired session / different browser): the recap screen.
     */
    @GetMapping("/start")
    public String start(@RequestParam(required = false) Integer devCountryId,
                         @RequestParam(required = false) String devDate,
                         Model model,
                         HttpServletRequest request,
                         HttpServletResponse response,
                         HttpSession session) throws SQLException {

        LocalDate parsedDevDate = devDate != null ? LocalDate.parse(devDate) : null;
        DailyQuizSelection selection = DailyQuizSelectorBL.getTodaysSelection(countryController, devCountryId, parsedDevDate);
        String gameId = "daily-" + selection.getDate();

        if (Boolean.TRUE.equals(session.getAttribute("dailyQuizCompleted_" + gameId))) {
            addAlreadyPlayedModel(model, devCountryId, parsedDevDate);
            return "DailyQuizScreens/DailyQuizAlreadyPlayedScreen";
        }

        FlagsViewModel viewModel = (FlagsViewModel) session.getAttribute("dailyQuizFlagsVM_" + gameId);
        boolean resuming = viewModel != null;

        if (!resuming) {
            if (DailyQuizPlayedGuardBL.hasPlayedToday(request)) {
                addAlreadyPlayedModel(model, devCountryId, parsedDevDate);
                return "DailyQuizScreens/DailyQuizAlreadyPlayedScreen";
            }

            viewModel = new FlagsViewModel(countryController);
            viewModel.StartNewGame(DifficultyLevel.HARD);
            viewModel.setTargetCountry(selection.getCountry());
            session.setAttribute("dailyQuizFlagsVM_" + gameId, viewModel);
            session.setAttribute("dailyQuizSelection_" + gameId, selection);

            // Marked the instant today's attempt begins, not once some later stage
            // completes - so leaving mid-quiz and coming back resumes in place
            // (or, once the session itself is gone, lands on the recap screen)
            // rather than silently starting a second attempt over.
            DailyQuizPlayedGuardBL.markPlayedToday(response);
        }

        model.addAttribute("gameId", gameId);
        model.addAttribute("viewModel", viewModel);
        model.addAttribute("resuming", resuming);
        return "DailyQuizScreens/DailyQuizPlayScreen";
    }

    /**
     * Everything the client needs to jump straight back to wherever this
     * session's attempt left off, fetched on load when start() said resuming=true.
     * Stage 1's guess history replays exactly (FlagsViewModel already keeps it
     * in order); stage 2 can only report which neighbors are found so far, not
     * the original click-by-click order, since the engine only tracks a Set -
     * good enough to resume progress correctly, just not a frame-perfect replay.
     * Stage 3, if reached, is shown unanswered again with a fresh question -
     * answering it is what ends the attempt (see /stage3/answer).
     */
    @GetMapping("/resume")
    @ResponseBody
    public Map<String, Object> resume(@RequestParam("gameId") String gameId, HttpSession session) {
        FlagsViewModel viewModel = (FlagsViewModel) session.getAttribute("dailyQuizFlagsVM_" + gameId);
        Map<String, Object> result = new LinkedHashMap<>();
        if (viewModel == null) {
            result.put("resumeStage", 0);
            return result;
        }

        CountryBL target = viewModel.getTargetCountry();
        result.put("stage1Guesses", viewModel.getGuesses().stream().map(g -> {
            Map<String, Object> guessPayload = new LinkedHashMap<>();
            guessPayload.put("guessedName", g.getGuessedCountry().getName());
            guessPayload.put("guessedFlagBase64", g.getGuessedFlagBase64());
            guessPayload.put("resultFlagBase64", g.getFlagDifferencesBase64());
            return guessPayload;
        }).toList());

        DailyQuizStage2EngineBL stage2 = (DailyQuizStage2EngineBL) session.getAttribute("dailyQuizStage2Engine_" + gameId);
        if (stage2 == null) {
            // Still guessing - the target must not leave the server yet
            result.put("resumeStage", 1);
            return result;
        }

        result.put("targetCountry", countryPayload(target));
        result.put("stage1Success", viewModel.isCorrect());
        result.put("neighborTotalCount", stage2.getNeighborsToFind().size());
        result.put("usedNearestFallback", stage2.isUsedNearestFallback());
        result.put("stage2Found", stage2.getFound().stream().map(c -> {
            Map<String, Object> foundPayload = countryPayload(c);
            GuessResultGlobeBL proximity = new GuessResultGlobeBL(c, target);
            foundPayload.put("colorHex", proximity.getColorHex());
            foundPayload.put("distance", proximity.getDistance());
            return foundPayload;
        }).toList());

        if (!stage2.isComplete()) {
            result.put("resumeStage", 2);
            return result;
        }

        result.put("resumeStage", 3);
        result.putAll(beginStage3(target, gameId, session));
        return result;
    }

    /**
     * Marks today's attempt as fully finished. /stage3/answer now does this
     * itself; kept so a page loaded before that change still finishes cleanly.
     */
    @PostMapping("/complete")
    @ResponseBody
    public Map<String, Object> complete(@RequestParam("gameId") String gameId, HttpSession session) {
        session.setAttribute("dailyQuizCompleted_" + gameId, true);
        return Map.of("ok", true);
    }

    /** Populates the recap screen shown on any revisit once today's attempt has begun. */
    private void addAlreadyPlayedModel(Model model, Integer devCountryId, LocalDate devDate) throws SQLException {
        DailyQuizSelection selection = DailyQuizSelectorBL.getTodaysSelection(countryController, devCountryId, devDate);
        CountryBL country = selection.getCountry();
        model.addAttribute("countryName", country.getName());
        model.addAttribute("countryFlagPath", country.getFlagPath());
        model.addAttribute("countryCapital", country.getCapital());
        model.addAttribute("eventTitle", selection.getEventTitle());
        model.addAttribute("infoText", selection.getInfoText());
        if (selection.getEventYear() != null) {
            model.addAttribute("yearsAgo", selection.getDate().getYear() - selection.getEventYear());
        }
    }

    // ------------------------------------------------------------- Stage 1

    @PostMapping("/guess")
    @ResponseBody
    public Map<String, Object> guess(@RequestParam("countryName") String countryName,
                                      @RequestParam("gameId") String gameId,
                                      HttpSession session) throws SQLException {

        FlagsViewModel viewModel = (FlagsViewModel) session.getAttribute("dailyQuizFlagsVM_" + gameId);
        if (viewModel == null) return Map.of(); // session expired (idle, or the server restarted) - the page says so
        viewModel.Guess(countryName);

        List<GuessResultBL> guesses = viewModel.getGuesses();
        GuessResultBL last = guesses.get(guesses.size() - 1);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("correct", last.isCorrect());
        result.put("attempts", viewModel.getAttemps());
        result.put("guessedName", last.getGuessedCountry().getName());
        result.put("guessedFlagBase64", last.getGuessedFlagBase64());
        result.put("resultFlagBase64", last.getFlagDifferencesBase64());

        if (last.isCorrect()) {
            result.put("stage1Complete", true);
            result.putAll(beginStage2(viewModel.getTargetCountry(), gameId, session));
        } else {
            result.put("stage1Complete", false);
        }
        return result;
    }

    @PostMapping("/giveup")
    @ResponseBody
    public Map<String, Object> giveUp(@RequestParam("gameId") String gameId,
                                       HttpSession session) {

        FlagsViewModel viewModel = (FlagsViewModel) session.getAttribute("dailyQuizFlagsVM_" + gameId);
        if (viewModel == null) return Map.of(); // session expired (idle, or the server restarted) - the page says so
        CountryBL target = viewModel.getTargetCountry();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("attempts", viewModel.getAttemps());
        result.put("stage1Complete", true);
        result.putAll(beginStage2(target, gameId, session));
        return result;
    }

    /** Creates the stage-2 engine and returns the payload the client needs to reveal it. */
    private Map<String, Object> beginStage2(CountryBL target, String gameId, HttpSession session) {
        DailyQuizStage2EngineBL stage2 = new DailyQuizStage2EngineBL(countryController, target);
        session.setAttribute("dailyQuizStage2Engine_" + gameId, stage2);

        Map<String, Object> payload = new LinkedHashMap<>();
        Map<String, Object> targetPayload = new LinkedHashMap<>();
        targetPayload.put("name", target.getName());
        targetPayload.put("flagPath", target.getFlagPath());
        targetPayload.put("latitude", target.getLatitude());
        targetPayload.put("longitude", target.getLongitude());
        payload.put("targetCountry", targetPayload);
        payload.put("neighborTotalCount", stage2.getNeighborsToFind().size());
        payload.put("usedNearestFallback", stage2.isUsedNearestFallback());
        return payload;
    }

    // ------------------------------------------------------------- Stage 2

    @PostMapping("/stage2/guess")
    @ResponseBody
    public Map<String, Object> stage2Guess(@RequestParam("countryName") String countryName,
                                            @RequestParam("gameId") String gameId,
                                            HttpSession session) {

        DailyQuizStage2EngineBL stage2 = (DailyQuizStage2EngineBL) session.getAttribute("dailyQuizStage2Engine_" + gameId);
        if (stage2 == null) return Map.of(); // session expired - the page says so
        DailyQuizNeighborGuessResult guessResult = stage2.guess(countryName, countryController);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("isNeighbor", guessResult.isNeighbor());
        result.put("alreadyFound", guessResult.isAlreadyFound());
        result.put("remainingCount", guessResult.getRemainingCount());
        result.put("totalCount", guessResult.getTotalCount());
        result.put("stageComplete", guessResult.isStageComplete());

        if (guessResult.getGuessedCountry() != null) {
            Map<String, Object> guessedPayload = countryPayload(guessResult.getGuessedCountry());
            // Every guess gets colored on the globe by real distance to the target,
            // exactly like the regular Globe game - not just a binary neighbor/not,
            // so a near-miss still reads as a near-miss.
            GuessResultGlobeBL proximity = new GuessResultGlobeBL(guessResult.getGuessedCountry(), stage2.getTargetCountry());
            guessedPayload.put("colorHex", proximity.getColorHex());
            guessedPayload.put("distance", proximity.getDistance());
            result.put("guessedCountry", guessedPayload);
        }

        if (guessResult.isStageComplete()) {
            result.putAll(beginStage3(stage2.getTargetCountry(), gameId, session));
        }
        return result;
    }

    @PostMapping("/stage2/giveup")
    @ResponseBody
    public Map<String, Object> stage2GiveUp(@RequestParam("gameId") String gameId,
                                             HttpSession session) {

        DailyQuizStage2EngineBL stage2 = (DailyQuizStage2EngineBL) session.getAttribute("dailyQuizStage2Engine_" + gameId);
        if (stage2 == null) return Map.of(); // session expired - the page says so
        List<CountryBL> revealed = stage2.giveUp();

        // Same shape as a guess result (flag + distance/color) so the client
        // can drop these straight into the same guesses list as real guesses.
        List<Map<String, Object>> revealedPayload = revealed.stream().map(c -> {
            Map<String, Object> payload = countryPayload(c);
            GuessResultGlobeBL proximity = new GuessResultGlobeBL(c, stage2.getTargetCountry());
            payload.put("colorHex", proximity.getColorHex());
            payload.put("distance", proximity.getDistance());
            return payload;
        }).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("revealed", revealedPayload);
        result.put("stageComplete", true);

        result.putAll(beginStage3(stage2.getTargetCountry(), gameId, session));
        return result;
    }

    private Map<String, Object> countryPayload(CountryBL c) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", c.getName());
        payload.put("flagPath", c.getFlagPath());
        payload.put("latitude", c.getLatitude());
        payload.put("longitude", c.getLongitude());
        return payload;
    }

    // ------------------------------------------------------------- Stage 3

    /**
     * Builds the 4-option capital question for the already-known target -
     * same option-building rules as Capital's FLAG_TO_CAPITAL mode, just
     * skipping the flag reveal since the country is already on screen.
     *
     * Only the option texts go to the client. Which one is correct (and the
     * capital itself, shown in stage 4) stays in the session until the player
     * has picked, see {@link #stage3Answer} - otherwise the answer could be read
     * straight out of this response before choosing.
     */
    private Map<String, Object> beginStage3(CountryBL target, String gameId, HttpSession session) {
        CapitalQuestionOptions options = CapitalOptionsBuilder.build(countryController, CapitalQuizMode.FLAG_TO_CAPITAL, target);
        session.setAttribute("dailyQuizStage3Options_" + gameId, options);
        session.setAttribute("dailyQuizStage3Target_" + gameId, target);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("stage3OptionTexts", options.getOptionTexts());
        return payload;
    }

    /**
     * Grades stage 3 and returns the correct option plus stage 4's content.
     * Also marks today's attempt as fully finished, same as {@link #complete}.
     */
    @PostMapping("/stage3/answer")
    @ResponseBody
    public Map<String, Object> stage3Answer(@RequestParam("gameId") String gameId,
                                            @RequestParam("pickedIndex") int pickedIndex,
                                            HttpSession session) {
        CapitalQuestionOptions options = (CapitalQuestionOptions) session.getAttribute("dailyQuizStage3Options_" + gameId);
        CountryBL target = (CountryBL) session.getAttribute("dailyQuizStage3Target_" + gameId);
        if (options == null || target == null) {
            return Map.of();
        }
        session.setAttribute("dailyQuizCompleted_" + gameId, true);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("stage3CorrectIndex", options.getCorrectIndex());
        payload.put("stage3Success", pickedIndex == options.getCorrectIndex());
        payload.put("stage4CountryName", target.getName());
        payload.put("stage4CountryFlagPath", target.getFlagPath());
        payload.put("stage4Capital", target.getCapital());

        DailyQuizSelection selection = (DailyQuizSelection) session.getAttribute("dailyQuizSelection_" + gameId);
        if (selection != null) {
            payload.put("stage4EventTitle", selection.getEventTitle());
            payload.put("stage4InfoText", selection.getInfoText());
            if (selection.getEventYear() != null) {
                payload.put("stage4YearsAgo", selection.getDate().getYear() - selection.getEventYear());
            }
        }
        return payload;
    }

    // ---------------------------------------------------------------------
    // Debug surface for the selection layer - see DailyQuizSelectorBL/
    // DailyQuizDevConfig. Only exists while DEV_MODE_ENABLED is true: it returns
    // today's answer (country and capital), so in production it must 404.
    // ---------------------------------------------------------------------

    @GetMapping("/debug/today")
    @ResponseBody
    public Map<String, Object> debugToday(@RequestParam(required = false) Integer devCountryId,
                                           @RequestParam(required = false) String devDate,
                                           HttpServletRequest request,
                                           HttpServletResponse response) {
        // Returns today's answer, so it must not exist for real visitors
        if (!DailyQuizDevConfig.DEV_MODE_ENABLED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("devModeEnabled", DailyQuizDevConfig.DEV_MODE_ENABLED);

        boolean alreadyPlayed = DailyQuizPlayedGuardBL.hasPlayedToday(request);
        result.put("alreadyPlayedToday", alreadyPlayed);
        if (alreadyPlayed) {
            return result;
        }

        LocalDate parsedDevDate = devDate != null ? LocalDate.parse(devDate) : null;
        DailyQuizSelection selection = DailyQuizSelectorBL.getTodaysSelection(countryController, devCountryId, parsedDevDate);
        result.put("countryId", selection.getCountry().getCode());
        result.put("countryName", selection.getCountry().getName());
        result.put("capital", selection.getCountry().getCapital());
        result.put("eventTitle", selection.getEventTitle());
        result.put("eventYear", selection.getEventYear());
        result.put("infoText", selection.getInfoText());
        result.put("date", selection.getDate().toString());
        result.put("devOverrideUsed", selection.isDevOverride());

        DailyQuizPlayedGuardBL.markPlayedToday(response);
        return result;
    }

    @PostMapping("/debug/reset")
    @ResponseBody
    public Map<String, Object> debugReset(HttpServletResponse response) {
        if (!DailyQuizDevConfig.DEV_MODE_ENABLED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        DailyQuizPlayedGuardBL.clearPlayed(response);
        return Map.of("reset", true);
    }
}
