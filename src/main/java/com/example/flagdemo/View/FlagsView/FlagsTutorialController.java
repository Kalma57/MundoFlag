package com.example.flagdemo.View.FlagsView;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.FlagsBL.DifficultyLevel;
import com.example.flagdemo.BusinessLayer.FlagsBL.FlagOverlapOutlines;
import com.example.flagdemo.BusinessLayer.FlagsBL.GuessResultBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ViewModel.FlagsVM.FlagsViewModel;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The Flags EASY tutorial.
 *
 * A tutorial round is a normal EASY game on the normal Flags game page and endpoints; this class
 * only starts it with a chosen target and remembers that it is a tutorial. Everything else that is
 * tutorial-specific lives in FlagOverlapOutlines and in the tutorial's own JS, CSS and template
 * fragments (FlagsScreens/FlagsTutorialFragments.html).
 *
 * Round 1: the target is France and the page shows it; three set guesses show how hints build up.
 * Round 2: a real game against a well-known flag, with coloured outlines on every guess.
 *
 * Not counted in the stats: GameCountInterceptor only counts .../start addresses.
 */
@Controller
@RequestMapping("/Flags/tutorial")
public class FlagsTutorialController {

    // Round 1: a flag everyone knows; Italy -> Romania -> France reveals it in 3 steps
    private static final String ROUND1_TARGET = "France";

    // Round 2: a real game, but only against well-known, simple flags
    private static final List<String> ROUND2_TARGETS = List.of(
            "Germany", "Japan", "Spain", "Canada", "Brazil", "Sweden", "Switzerland",
            "Netherlands", "Ireland", "Poland", "Belgium", "Ukraine", "Greece",
            "United States", "United Kingdom");

    private final CountryController countryController;

    public FlagsTutorialController(CountryController countryController) {
        this.countryController = countryController;
    }

    /** Starts a tutorial round as a normal EASY game, and remembers that it is one. */
    @GetMapping("")
    public String start(@RequestParam(name = "round", defaultValue = "1") int round,
                        HttpSession session) throws SQLException {
        int tutorialRound = round == 2 ? 2 : 1;
        CountryBL target = tutorialRound == 1
                ? countryController.getCountryByName(ROUND1_TARGET)
                : randomRound2Target();

        String gameId = UUID.randomUUID().toString();
        FlagsViewModel viewModel = new FlagsViewModel(countryController);
        viewModel.StartNewGame(DifficultyLevel.EASY);
        if (target != null) viewModel.setTargetCountry(target);   // else keep the random one

        session.setAttribute("flagsVM_" + gameId, viewModel);
        session.setAttribute(key(gameId), tutorialRound);
        return "redirect:/Flags/play?gameId=" + gameId + "&difficulty=EASY";
    }

    /** Round 2: the outline picture for guess number {@code guess} (1 = the first) of this game. */
    @GetMapping("/outlines")
    @ResponseBody
    public Map<String, Object> outlines(@RequestParam("gameId") String gameId,
                                        @RequestParam("guess") int guess,
                                        HttpSession session) {
        FlagsViewModel viewModel = (FlagsViewModel) session.getAttribute("flagsVM_" + gameId);
        if (viewModel == null || round(session, gameId) != 2) return Map.of("ok", false);
        List<GuessResultBL> guesses = viewModel.getGuesses();
        if (guess < 1 || guess > guesses.size()) return Map.of("ok", false);

        GuessResultBL g = guesses.get(guess - 1);
        return Map.of("ok", true,
                "image", FlagOverlapOutlines.base64(g.getGuessedCountry(), g.getTargetCountry()));
    }

    /**
     * Called by FlagsController for the game page and the end page: tells the page which tutorial
     * round this game is (0 = a normal game) and, in round 1, which flag to show. Round 1 is the
     * only time a target is shown mid-game, on purpose.
     */
    public static void addToModel(Model model, HttpSession session, String gameId, FlagsViewModel viewModel) {
        int round = round(session, gameId);
        model.addAttribute("tutorialRound", round);
        if (round == 1) {
            model.addAttribute("tutorialTargetFlag", "/DB/FlagsImages/"
                    + Paths.get(viewModel.getTargetCountry().getFlagPath()).getFileName());
        }
    }

    /** 1 or 2 while the game is a tutorial round, 0 for a normal game. */
    static int round(HttpSession session, String gameId) {
        return session.getAttribute(key(gameId)) instanceof Integer r ? r : 0;
    }

    private static String key(String gameId) {
        return "flagsTutorial_" + gameId;
    }

    private CountryBL randomRound2Target() {
        List<CountryBL> pool = new ArrayList<>();
        for (String name : ROUND2_TARGETS) {
            CountryBL c = countryController.getCountryByName(name);
            if (c != null) pool.add(c);
        }
        return pool.isEmpty() ? null : pool.get(new Random().nextInt(pool.size()));
    }
}
