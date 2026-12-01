package com.example.flagdemo.BusinessLayer.FlagsBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The Flags tutorials' pictures: HARD outlines of matching areas, EASY "what's new". */
class FlagOverlapOutlinesTest {

    private static CountryBL flag(String code) {
        return new CountryBL(code, 0, "DB/FlagsImages/" + code + ".png", 0, 0, "", "", "");
    }

    /** HARD: the outline colours in the picture. */
    private static Set<Integer> outlineColours(String guessed, String target) throws IOException {
        return colours(FlagOverlapOutlines.outlines(flag(guessed), flag(target)));
    }

    /** The outline colours in a picture: fully opaque pixels other than the dark edge (not the
     *  see-through stripes or the faded veil). */
    private static Set<Integer> colours(String base64) throws IOException {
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

    // ---------------- EASY: what's new ----------------

    @Test
    void easyNewAreasCountOnlyWhatEarlierGuessesDidNotReveal() throws IOException {
        // France: Italy reveals white + red (2/3), then Romania adds only the blue third
        FlagOverlapOutlines.NewAreas italy = FlagOverlapOutlines.newAreas(List.of(), flag("it"), flag("fr"));
        FlagOverlapOutlines.NewAreas romania = FlagOverlapOutlines.newAreas(List.of(flag("it")), flag("ro"), flag("fr"));
        assertEquals(66, italy.percent(), 1);
        assertEquals(33, romania.percent(), 1);
        assertEquals(1, colours(romania.base64()).size(), "only the blue third is new");
    }

    @Test
    void easyNothingNewWhenEverythingWasAlreadyRevealed() throws IOException {
        FlagOverlapOutlines.NewAreas again = FlagOverlapOutlines.newAreas(List.of(flag("it")), flag("it"), flag("fr"));
        assertEquals(0, again.percent());
        assertTrue(colours(again.base64()).isEmpty());
    }
}
