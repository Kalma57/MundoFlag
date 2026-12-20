package com.example.flagdemo.BusinessLayer.DailyQuizBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.example.flagdemo.DataAccessLayer.CountryRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Daily Quiz stage 2 for a country with no land neighbours: its nearest countries, coast to coast. */
class NearestCountriesTest {

    private static CountryController cc;

    @BeforeAll
    static void loadRealDb() {
        cc = new CountryController(new CountryRepository());
    }

    private static List<String> neighboursToFind(String country) {
        return new DailyQuizStage2EngineBL(cc, cc.getCountryByName(country))
                .getNeighborsToFind().stream().map(CountryBL::getName).toList();
    }

    @Test
    void arubaGetsVenezuelaNotTheDominicanRepublic() {
        List<String> nearest = neighboursToFind("Aruba");
        assertTrue(nearest.contains("Venezuela"), nearest.toString());
        assertFalse(nearest.contains("Dominican Republic"), nearest.toString());
    }

    @Test
    void islandsGetTheirRealNeighbours() {
        assertTrue(neighboursToFind("Cyprus").contains("Turkey"));
        assertTrue(neighboursToFind("Malta").contains("Italy"));
        assertTrue(neighboursToFind("Sri Lanka").contains("India"));
        // France's overseas departments don't make France a neighbour of Madagascar
        assertFalse(neighboursToFind("Madagascar").contains("France"));
        // Jan Mayen is not Norway, and Ascension doesn't pull St Helena towards Liberia
        assertTrue(neighboursToFind("Iceland").contains("United Kingdom"));
        assertFalse(neighboursToFind("Iceland").contains("Norway"));
        assertTrue(neighboursToFind("St Helena").contains("Namibia"));
        assertFalse(neighboursToFind("St Helena").contains("Liberia"));
    }

    @Test
    void stMartinAndSintMaartenShareTheirIsland() {
        // The two halves of one island: real land neighbours of each other
        assertEquals(List.of("Sint Maarten"), neighboursToFind("St Martin"));
        assertEquals(List.of("St Martin"), neighboursToFind("Sint Maarten"));
    }

    @Test
    void everyNameInTheFileIsACountryInTheDb() throws Exception {
        Map<String, List<String>> nearest;
        try (InputStream in = getClass().getResourceAsStream("/data/nearest-countries.json")) {
            nearest = new ObjectMapper().readValue(in, new TypeReference<>() {});
        }
        assertTrue(nearest.size() > 50);
        nearest.forEach((country, list) -> {
            assertNotNull(cc.getCountryByName(country), country);
            assertEquals(3, list.size(), country);
            list.forEach(n -> assertNotNull(cc.getCountryByName(n), country + " -> " + n));
        });
    }

    @Test
    void outsideTheFileNeverACountryWithNoCoordinates() throws Exception {
        // Countries with no coordinates on record used to count as if they were at latitude 0,
        // longitude 0 - e.g. "near" Sao Tome. Those can come only from the file, which measures
        // from their real borders on the map (Curacao, for example), never from the fallback.
        Map<String, List<String>> inFile;
        try (InputStream in = getClass().getResourceAsStream("/data/nearest-countries.json")) {
            inFile = new ObjectMapper().readValue(in, new TypeReference<>() {});
        }
        for (CountryBL c : cc.getAllCountries()) {
            String n = c.getNeighborsList();
            if ((n != null && !n.isBlank()) || inFile.containsKey(c.getName())) continue;
            for (CountryBL near : new DailyQuizStage2EngineBL(cc, c).getNeighborsToFind()) {
                assertFalse(near.getLatitude() == 0.0 && near.getLongitude() == 0.0,
                        c.getName() + " -> " + near.getName());
            }
        }
    }
}
