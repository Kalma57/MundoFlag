package com.example.flagdemo.DataAccessLayer;

import java.util.Map;

/**
 * Territories whose flag picture in the DB is exactly the same as another country's flag
 * (checked image by image). In the games that show a flag (Flags, and Capital Cities: Flag ->
 * Capital, Capital -> Country and Capital Locations) they would be impossible to tell apart: you
 * could recognise the flag perfectly and still be "wrong". So those games use only the main
 * country - see {@link CountryController#getFlagGameCountries()} and
 * {@link CountryController#getFlagGameCountryByName(String)}.
 *
 * The Globe games and the Daily Quiz are not affected: there each territory has its own place on
 * the map.
 */
public final class SameFlagCopies {

    /** Copy (DB name) -> the main country (DB name) whose flag it shares. */
    static final Map<String, String> MAIN_COUNTRY_OF = Map.ofEntries(
            Map.entry("St Barthélemy", "France"),
            Map.entry("St Martin", "France"),
            Map.entry("Guadeloupe", "France"),
            Map.entry("French Guiana", "France"),
            Map.entry("Réunion", "France"),
            Map.entry("Mayotte", "France"),
            Map.entry("St Pierre & Miquelon", "France"),
            Map.entry("Wallis & Futuna", "France"),
            Map.entry("Clipperton Island", "France"),
            Map.entry("St Helena", "United Kingdom"),
            Map.entry("US Outlying Islands", "United States"),
            Map.entry("Caribbean Netherlands", "Netherlands"),
            Map.entry("Heard & McDonald Islands", "Australia"),
            Map.entry("Diego Garcia", "British Indian Ocean Territory"),
            Map.entry("Svalbard & Jan Mayen", "Norway"));

    private SameFlagCopies() {}

    public static boolean isCopy(String dbName) {
        return dbName != null && MAIN_COUNTRY_OF.containsKey(dbName);
    }
}
