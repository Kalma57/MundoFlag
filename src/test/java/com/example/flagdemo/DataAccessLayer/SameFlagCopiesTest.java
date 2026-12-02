package com.example.flagdemo.DataAccessLayer;

import com.example.flagdemo.BusinessLayer.CountryBL;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The flag games use only the main country of territories whose flag is an exact copy. */
class SameFlagCopiesTest {

    private static CountryController cc;

    @BeforeAll
    static void loadRealDb() {
        cc = new CountryController(new CountryRepository());
    }

    @Test
    void everyCopyAndItsMainCountryExistInTheDb() {
        SameFlagCopies.MAIN_COUNTRY_OF.forEach((copy, main) -> {
            assertNotNull(cc.getCountryByName(copy), copy);
            assertNotNull(cc.getCountryByName(main), main);
        });
    }

    @Test
    void flagGamesNeverOfferACopy() {
        List<CountryBL> flagGames = cc.getFlagGameCountries();
        assertEquals(cc.getAllCountries().size() - SameFlagCopies.MAIN_COUNTRY_OF.size(), flagGames.size());
        assertTrue(flagGames.stream().noneMatch(c -> SameFlagCopies.isCopy(c.getName())));
        assertTrue(flagGames.stream().anyMatch(c -> c.getName().equals("France")));
    }

    @Test
    void typingACopyCountsAsTheMainCountry() {
        assertEquals("France", cc.getFlagGameCountryByName("Réunion").getName());
        assertEquals("France", cc.getFlagGameCountryByName("st martin").getName());
        assertEquals("United Kingdom", cc.getFlagGameCountryByName("St Helena").getName());
        assertEquals("Japan", cc.getFlagGameCountryByName("Japan").getName());
        assertNull(cc.getFlagGameCountryByName("Atlantis"));
    }

    @Test
    void noTwoFlagGameCountriesShareTheSameFlagPicture() throws Exception {
        Map<String, String> byPicture = new HashMap<>();
        for (CountryBL c : cc.getFlagGameCountries()) {
            String file = Path.of(c.getFlagPath()).getFileName().toString();
            byte[] bytes = Files.readAllBytes(Path.of("src/main/resources/static/DB/FlagsImages", file));
            String key = Integer.toHexString(Arrays.hashCode(bytes)) + ":" + bytes.length;
            String other = byPicture.put(key, c.getName());
            assertNull(other, c.getName() + " has the same flag picture as " + other);
        }
    }
}
