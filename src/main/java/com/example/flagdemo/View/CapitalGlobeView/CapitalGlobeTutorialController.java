package com.example.flagdemo.View.CapitalGlobeView;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ViewModel.CapitalGlobeVM.CapitalGlobeViewModel;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * The Capital Globe tutorial (the Capital Locations game, played on its REGULAR format).
 *
 * A tutorial round is a normal Capital Locations game on the normal game page and endpoints
 * (CapitalGlobeController); this class only starts it with a chosen target and tells the page
 * that it is a tutorial. Everything else that is tutorial-specific lives in the tutorial's own
 * JS and CSS (/js/capital-globe-tutorial.js, /css/tutorial.css) and
 * CapitalScreens/CapitalGlobeTutorialFragments.html.
 *
 * Round 1: a capital everyone knows (Paris), its country shown and painted blue; the player
 *          spins the globe, then clicks and confirms Brazil, Egypt, Spain (a neighbour) and France.
 * Round 2: a real game with a capital that is harder to place, found by following the colours,
 *          with a "warmer / colder" tag on every guess.
 *
 * Not counted in the stats: GameCountInterceptor only counts .../start and .../new/ajax.
 */
@Controller
@RequestMapping("/Capital/globe/tutorial")
public class CapitalGlobeTutorialController {

    // Round 1: Paris; Brazil -> Egypt -> Spain (a neighbour) -> France shows every colour on the way
    private static final String ROUND1_TARGET = "France";
    private static final List<String> ROUND1_GUESSES = List.of("Brazil", "Egypt", "Spain", "France");

    // Round 2: capitals many people can't place right away, of countries that are easy to find
    // on the globe - so the way to the answer is following the colours
    private static final List<String> ROUND2_TARGETS = List.of(
            "Australia", "Turkey", "Kazakhstan", "Mongolia", "Nigeria", "Brazil", "Canada", "Pakistan");

    private final CountryController countryController;

    public CapitalGlobeTutorialController(CountryController countryController) {
        this.countryController = countryController;
    }

    /** Starts a tutorial round as a normal Capital Locations game, on the normal game page. */
    @GetMapping("")
    public String start(@RequestParam(name = "round", defaultValue = "1") int round,
                        Model model, HttpSession session) {
        int tutorialRound = round == 2 ? 2 : 1;
        CountryBL target = tutorialRound == 1
                ? countryController.getCountryByName(ROUND1_TARGET)
                : randomRound2Target();

        CapitalGlobeViewModel viewModel = new CapitalGlobeViewModel(countryController);
        viewModel.startNewGame();
        if (target != null) viewModel.getEngine().setTargetCountry(target);   // else keep the random one

        String gameId = UUID.randomUUID().toString();
        session.setAttribute("capitalGlobeVM_" + gameId, viewModel);

        model.addAttribute("gameId", gameId);
        model.addAttribute("viewModel", viewModel);
        model.addAttribute("tutorialRound", tutorialRound);
        if (tutorialRound == 1) {
            // Round 1 shows the answer on purpose - the only time a target is shown mid-game
            CountryBL t = viewModel.getEngine().getTargetCountry();
            model.addAttribute("tutorialTargetName", t.getName());
            model.addAttribute("tutorialTargetFlag",
                    "/DB/FlagsImages/" + Paths.get(t.getFlagPath()).getFileName());
            model.addAttribute("tutorialTargetLat", t.getLatitude());
            model.addAttribute("tutorialTargetLon", t.getLongitude());
            model.addAttribute("tutorialGuesses", places(ROUND1_GUESSES));
        }
        return "CapitalScreens/CapitalGlobeScreen";
    }

    /** Name and position of each set guess, so the page can turn the globe to it. */
    private List<Map<String, Object>> places(List<String> names) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (String name : names) {
            CountryBL c = countryController.getCountryByName(name);
            if (c == null) continue;
            Map<String, Object> place = new LinkedHashMap<>();
            place.put("name", c.getName());
            place.put("lat", c.getLatitude());
            place.put("lon", c.getLongitude());
            list.add(place);
        }
        return list;
    }

    private CountryBL randomRound2Target() {
        List<CountryBL> pool = new ArrayList<>();
        for (String name : ROUND2_TARGETS) {
            CountryBL c = countryController.getCountryByName(name);
            if (c != null && c.hasCapital()) pool.add(c);
        }
        return pool.isEmpty() ? null : pool.get(new Random().nextInt(pool.size()));
    }
}
