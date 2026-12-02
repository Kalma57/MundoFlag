package com.example.flagdemo.View.GlobeView;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ViewModel.GlobeVM.GlobeViewModel;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * The Globe CLASSIC tutorial.
 *
 * A tutorial round is a normal Globe game on the normal Globe game page and endpoints
 * (GlobeController); this class only starts it with a chosen target and tells the page that it
 * is a tutorial. Everything else that is tutorial-specific lives in the tutorial's own JS and CSS
 * (/js/globe-tutorial.js, /css/tutorial.css) and GlobeScreens/GlobeTutorialFragments.html.
 *
 * Round 1: the target is Germany and the page shows it; set guesses (Brazil, Spain, France,
 *          Germany) walk through the colours, the distance list and the neighbour message.
 * Round 2: a real game against a big, well-known country, with a "warmer / colder" tag on
 *          every guess.
 *
 * Not counted in the stats: GameCountInterceptor only counts .../start and .../new/ajax.
 */
@Controller
@RequestMapping("/Globe/tutorial")
public class GlobeTutorialController {

    // Round 1: Brazil -> Spain -> France (a neighbour) -> Germany shows every colour on the way
    private static final String ROUND1_TARGET = "Germany";

    // Round 2: big countries everyone knows, with neighbours everyone knows
    private static final List<String> ROUND2_TARGETS = List.of(
            "Russia", "China", "United States", "Canada", "India", "Argentina");

    private final CountryController countryController;

    public GlobeTutorialController(CountryController countryController) {
        this.countryController = countryController;
    }

    /** Starts a tutorial round as a normal Globe game, and shows the normal Globe game page. */
    @GetMapping("")
    public String start(@RequestParam(name = "round", defaultValue = "1") int round,
                        Model model, HttpSession session) throws SQLException {
        int tutorialRound = round == 2 ? 2 : 1;
        CountryBL target = tutorialRound == 1
                ? countryController.getCountryByName(ROUND1_TARGET)
                : randomRound2Target();

        GlobeViewModel viewModel = new GlobeViewModel(countryController);
        viewModel.StartNewGame();
        if (target != null) {
            viewModel.setTargetCountry(target);   // else keep the random one
        }

        String gameId = UUID.randomUUID().toString();
        session.setAttribute("globeVM_" + gameId, viewModel);

        model.addAttribute("gameId", gameId);
        model.addAttribute("viewModel", viewModel);
        model.addAttribute("tutorialRound", tutorialRound);
        if (tutorialRound == 1) {
            // Round 1 shows the secret country on purpose - the only time a target is shown mid-game
            CountryBL t = viewModel.getTargetCountry();
            model.addAttribute("tutorialTargetName", t.getName());
            model.addAttribute("tutorialTargetFlag",
                    "/DB/FlagsImages/" + Paths.get(t.getFlagPath()).getFileName());
            model.addAttribute("tutorialTargetLat", t.getLatitude());
            model.addAttribute("tutorialTargetLon", t.getLongitude());
        }
        return "GlobeScreens/GlobeGameScreen";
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
