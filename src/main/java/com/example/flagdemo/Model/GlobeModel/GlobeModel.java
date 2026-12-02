package com.example.flagdemo.Model.GlobeModel;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.BusinessLayer.GlobeBL.GuessResultGlobeBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.ServiceLayer.GlobeSL.GlobeGameService;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Model for the Globe game mode.
 *
 * Responsible for:
 * - Managing the game service
 * - Storing the target country
 * - Keeping track of all countries
 * - Storing guess results
 * - Tracking the number of attempts
 */
public class GlobeModel implements java.io.Serializable {

    // -------------------- Fields --------------------
    private GlobeGameService gs;
    private CountryBL targetCountry;
    private List<CountryBL> allCountries;
    private List<GuessResultGlobeBL> guesses;
    private int attempts;
    private int hintsUsed;

    // -------------------- Constructor --------------------
    public GlobeModel(CountryController cc) throws SQLException {
        this.gs = new GlobeGameService(cc);
        this.allCountries = gs.getEngine().getCountryController().getAllCountries();
        this.guesses = new ArrayList<>();
        this.attempts = 0;
    }

    // -------------------- Game Control --------------------

    /**
     * Starts a new globe game.
     *
     * @throws SQLException if database access fails
     */
    public void StartNewGame() throws SQLException {
        gs.StartNewGame();
        this.targetCountry = gs.getEngine().getTargetCountry();
        this.guesses.clear();
        this.attempts = 0;
        this.hintsUsed = 0;
    }

    /**
     * Makes a guess and returns the result.
     *
     * @param guessedCountryName the name of the guessed country
     * @return GuessResultGlobeBL containing the result of the guess
     * @throws SQLException if database access fails
     */
    public GuessResultGlobeBL Guess(String guessedCountryName) throws SQLException {
        GuessResultGlobeBL gr = gs.Guess(guessedCountryName);
        this.attempts = gs.getEngine().GetAttempts();
        this.guesses.add(gr);
        return gr;
    }

    /**
     * Reveals one more letter of the target country's name.
     *
     * @return the target name with unrevealed letters masked as '_'
     */
    public String useHint() {
        String masked = gs.useHint();
        this.hintsUsed = gs.getHintsUsed();
        return masked;
    }

    // -------------------- Getters --------------------

    public GlobeGameService getGs() {
        return this.gs;
    }

    public int getAttempts() {
        return this.attempts;
    }

    public int getHintsUsed() {
        return this.hintsUsed;
    }

    public List<CountryBL> getAllCountries() {
        return this.allCountries;
    }

    public List<GuessResultGlobeBL> getGuesses() {
        return this.guesses;
    }

    public void resetGuesses() {
        this.guesses = new ArrayList<>();
        this.attempts = 0;
        this.hintsUsed = 0;
    }

    public CountryBL getTargetCountry() {
        return this.targetCountry;
    }

    /**
     * Replaces the target of the current game (used by the tutorial, which picks its own).
     * Sets it in the engine, which checks the guesses, and in this model's own copy, which the
     * give-up and hint answers read.
     */
    public void setTargetCountry(CountryBL country) {
        gs.getEngine().setTargetCountry(country);
        this.targetCountry = country;
    }
}