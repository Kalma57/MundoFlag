package com.example.flagdemo.View.BorderHopView;

import com.example.flagdemo.BusinessLayer.BorderHopBL.*;
import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.Stats.StatsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Border Hop - the second daily game: get from one country to another through neighbouring
 * countries, naming as few as possible. See {@link BorderHopGameBL} for the rules and
 * {@link BorderHopSelectorBL} for how the day's two countries are picked.
 *
 * The attempt lives in the session under the day's date (the same resume approach as the
 * Daily Quiz), and a cookie stops a second attempt the same day once the first guess is made.
 * Everything that would give the answer away - the day's minimum and a shortest route - only
 * reaches the page once the attempt is over.
 *
 * Running locally, {@code ?devDate=2027-01-03} plays another day (to try each difficulty) and
 * skips the once-a-day cookie.
 */
@Controller
@RequestMapping("/BorderHop")
public class BorderHopController {

    private static final String SESSION_PREFIX = "borderHop_";

    private final CountryController countryController;
    private final StatsService stats;

    public BorderHopController(CountryController countryController, StatsService stats) {
        this.countryController = countryController;
        this.stats = stats;
    }

    /** Counts a finished attempt once, on the request that ended it (anonymous daily total). */
    private void countIfJustFinished(BorderHopGameBL.Status before, BorderHopGameBL game) {
        if (before == BorderHopGameBL.Status.PLAYING && game.getStatus() != BorderHopGameBL.Status.PLAYING) {
            stats.count("game|Border Hop|finished");
        }
    }

    @GetMapping({"", "/"})
    public String page(@RequestParam(required = false) String devDate,
                       Model model, HttpServletRequest request, HttpSession session) {
        LocalDate date = resolveDate(devDate, request);
        BorderHopGameBL game = (BorderHopGameBL) session.getAttribute(SESSION_PREFIX + date);
        BorderHopPuzzle puzzle = game != null ? game.getPuzzle() : BorderHopSelectorBL.puzzleFor(countryController, date);
        BorderGraphBL graph = BorderGraphBL.get(countryController);

        boolean devMode = devDate != null && isLocal(request);
        boolean alreadyPlayed = game == null && !devMode && BorderHopPlayedGuardBL.hasPlayed(request, date);

        model.addAttribute("date", date.toString());
        model.addAttribute("devDate", devMode ? date.toString() : null);
        model.addAttribute("difficulty", puzzle.difficulty());
        model.addAttribute("startName", graph.country(puzzle.startIso3()).getName());
        model.addAttribute("goalName", graph.country(puzzle.goalIso3()).getName());
        model.addAttribute("alreadyPlayed", alreadyPlayed);
        return "BorderHopScreens/BorderHopScreen";
    }

    @GetMapping("/state")
    @ResponseBody
    public Map<String, Object> state(@RequestParam(required = false) String devDate,
                                     HttpServletRequest request, HttpSession session) {
        LocalDate date = resolveDate(devDate, request);
        return buildState(gameFor(date, devDate, request, session), BorderGraphBL.get(countryController));
    }

    @PostMapping("/guess")
    @ResponseBody
    public Map<String, Object> guess(@RequestParam("countryName") String countryName,
                                     @RequestParam(required = false) String devDate,
                                     HttpServletRequest request, HttpServletResponse response, HttpSession session) {
        LocalDate date = resolveDate(devDate, request);
        BorderGraphBL graph = BorderGraphBL.get(countryController);
        BorderHopGameBL game = gameFor(date, devDate, request, session);
        CountryBL country = countryController.getCountryByName(countryName);

        BorderHopGameBL.Status before = game.getStatus();
        BorderHopGameBL.GuessOutcome outcome = game.guess(country, graph);
        countIfJustFinished(before, game);
        if (outcome == BorderHopGameBL.GuessOutcome.ACCEPTED) BorderHopPlayedGuardBL.markPlayed(response, date);

        Map<String, Object> result = buildState(game, graph);
        result.put("outcome", outcome.name());
        String message = switch (outcome) {
            case UNKNOWN_COUNTRY -> "\"" + countryName.trim() + "\" isn't a country we know";
            case NO_LAND_ROUTE -> country.getName() + " has no land route on this map - try another country";
            case ALREADY_NAMED -> "You already named " + country.getName();
            case IS_START_OR_GOAL -> country.getName() + " is the start or the goal - name the countries in between";
            case GAME_OVER -> "Today's Daily Route is over";
            case ACCEPTED -> null;
        };
        if (message != null) result.put("message", message);
        return result;
    }

    @PostMapping("/hint")
    @ResponseBody
    public Map<String, Object> hint(@RequestParam(required = false) String devDate,
                                    HttpServletRequest request, HttpServletResponse response, HttpSession session) {
        LocalDate date = resolveDate(devDate, request);
        BorderGraphBL graph = BorderGraphBL.get(countryController);
        BorderHopGameBL game = gameFor(date, devDate, request, session);
        BorderHopGameBL.Status before = game.getStatus();
        String revealed = game.hint(graph);
        countIfJustFinished(before, game);
        if (revealed != null) BorderHopPlayedGuardBL.markPlayed(response, date);
        Map<String, Object> result = buildState(game, graph);
        if (revealed != null) result.put("hintCountry", graph.country(revealed).getName());
        return result;
    }

    @PostMapping("/giveup")
    @ResponseBody
    public Map<String, Object> giveUp(@RequestParam(required = false) String devDate,
                                      HttpServletRequest request, HttpServletResponse response, HttpSession session) {
        LocalDate date = resolveDate(devDate, request);
        BorderHopGameBL game = gameFor(date, devDate, request, session);
        BorderHopGameBL.Status before = game.getStatus();
        game.giveUp();
        countIfJustFinished(before, game);
        BorderHopPlayedGuardBL.markPlayed(response, date);
        return buildState(game, BorderGraphBL.get(countryController));
    }

    /** Every country that can be part of a route, for the guess box's suggestions. */
    @GetMapping("/countries")
    @ResponseBody
    public List<String> countries() {
        BorderGraphBL graph = BorderGraphBL.get(countryController);
        List<String> names = new ArrayList<>();
        for (String iso : graph.playableCodes()) names.add(graph.country(iso).getName());
        Collections.sort(names);
        return names;
    }

    // -------------------- helpers --------------------

    /**
     * This session's attempt for the day, created on first use - except when the once-a-day
     * cookie says this browser already played and the session has forgotten the attempt: then
     * a finished, unsaved game is returned, so nothing can be played a second time.
     */
    private BorderHopGameBL gameFor(LocalDate date, String devDate, HttpServletRequest request, HttpSession session) {
        String key = SESSION_PREFIX + date;
        BorderHopGameBL game = (BorderHopGameBL) session.getAttribute(key);
        if (game != null) return game;
        game = new BorderHopGameBL(BorderHopSelectorBL.puzzleFor(countryController, date));
        boolean devMode = devDate != null && isLocal(request);
        if (!devMode && BorderHopPlayedGuardBL.hasPlayed(request, date)) {
            game.giveUp();
            return game;
        }
        session.setAttribute(key, game);
        return game;
    }

    private Map<String, Object> buildState(BorderHopGameBL game, BorderGraphBL graph) {
        BorderHopPuzzle puzzle = game.getPuzzle();
        Map<String, Integer> fromStart = graph.distancesFrom(puzzle.startIso3());
        Map<String, Integer> fromGoal = graph.distancesFrom(puzzle.goalIso3());
        Set<String> connected = game.connectedCodes(graph);
        Map<String, String> sides = game.chainSides(graph);
        boolean over = game.getStatus() != BorderHopGameBL.Status.PLAYING;

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("date", puzzle.date().toString());
        state.put("difficulty", puzzle.difficulty().getLabel());
        state.put("difficultyClass", puzzle.difficulty().getCssClass());
        state.put("status", game.getStatus().name());
        state.put("start", countryJson(graph.country(puzzle.startIso3())));
        state.put("goal", countryJson(graph.country(puzzle.goalIso3())));

        List<Map<String, Object>> guesses = new ArrayList<>();
        for (BorderHopGameBL.Guess g : game.getGuesses()) {
            Map<String, Object> row = countryJson(graph.country(g.iso3()));
            row.put("extra", game.extraCrossings(g.iso3(), fromStart, fromGoal));
            row.put("connected", connected.contains(g.iso3()));
            row.put("side", sides.getOrDefault(g.iso3(), "none"));
            row.put("hint", g.fromHint());
            guesses.add(row);
        }
        state.put("guesses", guesses);
        state.put("guessCount", guesses.size());
        state.put("hintsLeft", over ? 0 : BorderHopGameBL.MAX_HINTS - game.getHintsUsed());

        if (over) {
            state.put("minimum", puzzle.minimumGuesses());
            state.put("shortestRoute", namesOf(puzzle.shortestRoute(), graph));
            state.put("playerRoute", namesOf(game.playerRoute(graph), graph));
            state.put("playerRouteCountries", game.playerRoute(graph).stream().map(c -> countryJson(graph.country(c))).toList());
            state.put("shortestRouteCountries", puzzle.shortestRoute().stream().map(c -> countryJson(graph.country(c))).toList());
        }
        return state;
    }

    private static Map<String, Object> countryJson(CountryBL c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("iso3", c.getIso3());
        m.put("name", c.getName());
        m.put("lat", c.getLatitude());
        m.put("lng", c.getLongitude());
        m.put("flag", c.getFlagPath() != null ? "/DB/FlagsImages/" + Paths.get(c.getFlagPath()).getFileName() : null);
        return m;
    }

    private static List<String> namesOf(List<String> codes, BorderGraphBL graph) {
        List<String> names = new ArrayList<>();
        for (String iso : codes) names.add(graph.country(iso).getName());
        return names;
    }

    /** Today, or - only when running locally - the ?devDate= day, to try other days' puzzles. */
    private static LocalDate resolveDate(String devDate, HttpServletRequest request) {
        if (devDate != null && isLocal(request)) {
            try {
                return LocalDate.parse(devDate);
            } catch (DateTimeParseException ignored) {
                // fall through to today
            }
        }
        return LocalDate.now();
    }

    private static boolean isLocal(HttpServletRequest request) {
        String host = request.getServerName();
        return "localhost".equals(host) || "127.0.0.1".equals(host) || "[::1]".equals(host);
    }
}
