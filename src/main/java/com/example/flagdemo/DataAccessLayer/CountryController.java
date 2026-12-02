package com.example.flagdemo.DataAccessLayer;

import com.example.flagdemo.BusinessLayer.CountryBL;

import java.nio.file.Paths;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Controller responsible for accessing country data from the database
 * and converting it into Business Layer objects (CountryBL).
 *
 * Spring-managed singleton, shared by every request/game instead of being
 * recreated (with its own temp SQLite file) each time.
 */
@Service
public class CountryController implements java.io.Serializable {

    // Repository used to fetch country data from DAL
    private CountryRepository cr;

    /**
     * Constructor that injects the CountryRepository dependency.
     */
    public CountryController(CountryRepository cr) {
        this.cr = cr;
    }

    /**
     * Fixes the image path to work from the classpath (inside the JAR).
     * Extracts just the file name and returns a classpath-relative path.
     */
    private String fixImagePath(String dbPath) {
        if (dbPath == null || dbPath.isEmpty()) {
            return dbPath;
        }
        String fileName = Paths.get(dbPath).getFileName().toString();
        return "/static/DB/FlagsImages/" + fileName;
    }

    /**
     * Every country, built once from the repository's already-loaded rows and
     * then reused. Looking a country up used to copy the whole SQLite file to a
     * fresh temp file and open a new connection on every single call (several
     * per guess), which dominated the cost of a guess on a slow host.
     */
    private transient volatile List<CountryBL> allCountriesCache;
    private transient volatile Map<String, CountryBL> byNameCache;
    private transient volatile Map<Integer, CountryBL> byIdCache;

    private void ensureCaches() {
        if (allCountriesCache != null) return;
        synchronized (this) {
            if (allCountriesCache != null) return;
            Map<String, CountryBL> byDbName = new LinkedHashMap<>();
            Map<Integer, CountryBL> byId = new HashMap<>();
            for (CountryDAL d : cr.getAllCountries()) {
                CountryBL c = new CountryBL(
                        d.getCountryName(), d.getID(), fixImagePath(d.getFlagPath()),
                        d.getLatitude(), d.getLongitude(), d.getNeighborsList(), d.getIso3(), d.getCapital());
                byDbName.put(d.getCountryName(), c);
                byId.putIfAbsent(d.getID(), c);
            }
            byNameCache = CountryNameAliases.buildLookup(byDbName);
            byIdCache = byId;
            allCountriesCache = cr.getAllCountries().stream().map(CountryBL::new).toList();
        }
    }

    /**
     * Retrieves a country using its ID.
     */
    public CountryBL getCountryById(int id) {
        ensureCaches();
        return byIdCache.get(id);
    }

    /**
     * Retrieves a country by any name a player may type for it - the exact DB name, or any
     * spelling/alias of it (case, accents, punctuation, "St"/"Saint", "&"/"and", "Ivory Coast",
     * "Turkiye", "USA"...). See {@link CountryNameAliases}. Returns null for an unknown name.
     */
    public CountryBL getCountryByName(String countryName) {
        if (countryName == null) return null;
        ensureCaches();
        return byNameCache.get(CountryNameAliases.normalize(countryName));
    }

    public List<CountryBL> getAllCountries() {
        ensureCaches();
        return allCountriesCache;
    }

    // ----------------- Games that show a flag (Flags, Capital Cities) -----------------

    private transient volatile List<CountryBL> flagGameCountriesCache;

    /**
     * Every country except the territories whose flag is an exact copy of another country's
     * (see {@link SameFlagCopies}) - the countries the flag games pick from and offer as answers.
     */
    public List<CountryBL> getFlagGameCountries() {
        if (flagGameCountriesCache == null) {
            flagGameCountriesCache = getAllCountries().stream()
                    .filter(c -> !SameFlagCopies.isCopy(c.getName()))
                    .toList();
        }
        return flagGameCountriesCache;
    }

    /**
     * Like {@link #getCountryByName(String)}, for the flag games: a territory whose flag is a copy
     * of another country's counts as that main country (typing "Réunion" is a guess of France -
     * the flag is the same). Returns null for an unknown name.
     */
    public CountryBL getFlagGameCountryByName(String countryName) {
        CountryBL c = getCountryByName(countryName);
        if (c == null || !SameFlagCopies.isCopy(c.getName())) return c;
        return getCountryByName(SameFlagCopies.MAIN_COUNTRY_OF.get(c.getName()));
    }

    public int getNumberOfAllCountries() {
        return cr.getAllCountries().size();
    }
}
