package com.example.flagdemo.BusinessLayer.FlagsBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The Flags tutorial's coloured outlines around the areas where a guess matches the target. */
class FlagOverlapOutlinesTest {

    private static CountryBL flag(String code) {
        return new CountryBL(code, 0, "DB/FlagsImages/" + code + ".png", 0, 0, "", "", "");
    }

    /** The outline colours used in the picture (fully opaque pixels other than the dark edge). */
    private static Set<Integer> outlineColours(String guessed, String target) throws IOException {
        String base64 = FlagOverlapOutlines.base64(flag(guessed), flag(target));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(base64)));
        assertEquals(400, image.getWidth(), "same size as the flags, so it can lie on top of them");
        Set<Integer> colours = new HashSet<>();
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int argb = image.getRGB(x, y);
                if ((argb >>> 24) == 0xFF && argb != 0xFF1B2A3A) colours.add(argb);
            }
        }
        return colours;
    }

    @Test
    void italyVsFranceOutlinesWhiteAndRedSeparately() throws IOException {
        // Italy's white middle and red right both match France: two areas, two colours,
        // even though they touch (a new area starts where the colour changes)
        assertEquals(2, outlineColours("it", "fr").size());
    }

    @Test
    void belgiumVsGermanyOutlinesThreeAreas() throws IOException {
        // Black top-left, yellow bottom-middle, red middle-right
        assertEquals(3, outlineColours("be", "de").size());
    }

    @Test
    void noMatchMeansNoOutlines() throws IOException {
        // Italy (green / white / red) shares nothing with Sweden (blue / yellow)
        assertTrue(outlineColours("it", "se").isEmpty());
    }

    @Test
    void correctGuessIsOneAreaPerColour() throws IOException {
        // France against itself: blue, white and red, each one area
        assertEquals(3, outlineColours("fr", "fr").size());
    }
}
