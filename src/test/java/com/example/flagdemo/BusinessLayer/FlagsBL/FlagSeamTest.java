package com.example.flagdemo.BusinessLayer.FlagsBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Many flag pictures have a half-transparent pixel column on the seam between two stripes.
 * Those pixels are part of the flag, so a flag compared with itself matches everywhere - no
 * thin white lines through the result.
 */
class FlagSeamTest {

    private static CountryBL flag(String code) {
        return new CountryBL(code, 0, "DB/FlagsImages/" + code + ".png", 0, 0, "", "", "");
    }

    @ParameterizedTest
    @ValueSource(strings = {"sn", "td", "be", "ro", "ml", "gn", "ci", "cm", "mx", "ca", "it", "fr"})
    void aFlagMatchesItselfEverywhere(String code) {
        assertEquals(100, GuessResultBL.hardMatchPercent(flag(code), flag(code)), code);
    }

    @ParameterizedTest
    @ValueSource(strings = {"sn", "td", "be"})
    void noWhiteSeamInsideTheFlag(String code) {
        // HARD result of the flag against itself: inside the flag (rows 60..340 of the 400 px
        // picture, which is 300 px tall) every pixel is the green "match" colour
        BufferedImage diff = new GuessResultBL(flag(code), flag(code), DifficultyLevel.HARD).getFlagDifferences();
        for (int y = 60; y < 340; y++) {
            for (int x = 0; x < diff.getWidth(); x++) {
                assertNotEquals(0xFFFFFFFF, diff.getRGB(x, y), code + " has a white pixel at " + x + "," + y);
            }
        }
    }
}
