package com.example.flagdemo.BusinessLayer.FlagsBL;

import com.example.flagdemo.BusinessLayer.CountryBL;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Flags tutorial only: pictures that show which areas of a guess match the target flag.
 *
 * They use the same pixel grids and the same matching rule as {@link GuessResultBL}, so a marked
 * area is exactly where the game itself sees a match. Every picture is a transparent PNG the size
 * of the flags, meant to be laid over a flag image on the page.
 *
 * - {@link #outlines} (HARD tutorial): a coloured outline around every area where the guess
 *   matches. The comparison is pixel-for-pixel at the same position, so the same picture lies over
 *   both the guessed flag and the result, and each area has the same colour on both.
 * - {@link #newAreas} (EASY tutorial): only the areas this guess revealed for the first time,
 *   smoothed (no tiny fringes) and filled with light stripes, with everything else faded - laid
 *   over the result, it shows what the guess added.
 */
public final class FlagOverlapOutlines {

    // One colour per area, biggest area first. Bright colours that rarely appear in flags.
    private static final int[] COLORS = {
            0xFFFF00D4, // magenta
            0xFF00E5FF, // cyan
            0xFFB6FF00, // lime
            0xFFFF8A00, // orange
            0xFF7C4DFF, // violet
            0xFFFFEA00, // yellow
    };

    // Thin dark line on the outside of each outline, so the colour shows up on any flag
    private static final int EDGE = 0xFF1B2A3A;

    // Outline thickness in pixels, on the 400 px flag images
    private static final int WIDTH_PX = 6;

    // Areas smaller than this share of the flag (emblem edges, specks) are not marked
    private static final double MIN_AREA_SHARE = 0.015;

    // EASY "what's new": fringes thinner than this are smoothed away before drawing
    private static final int SMOOTH_PX = 4;

    // EASY "what's new": diagonal stripes inside each area (width in px, and how see-through)
    private static final int STRIPE_PX = 7;
    private static final int STRIPE_ALPHA = 0x70;

    // EASY "what's new": white veil over everything the guess did not add
    private static final int VEIL = 0x99FFFFFF;

    /** The "what's new" picture, and how much of the flag the guess revealed for the first time. */
    public record NewAreas(String base64, int percent) {}

    private FlagOverlapOutlines() {}

    /** HARD tutorial: a coloured outline around every area where {@code guessed} matches. */
    public static String outlines(CountryBL guessed, CountryBL target) {
        Target t = new Target(target);
        boolean[] match = t.matches(guessed);
        int[] areaOf = new int[t.size];
        int[] colorOf = colourAreas(match, t, areaOf);
        int[] dist = edgeDistances(areaOf, colorOf, t.width, t.height);

        int[] out = new int[t.size];            // 0 = fully transparent
        for (int p = 0; p < t.size; p++) {
            int c = colorOf[areaOf[p]];
            if (c == 0 || dist[p] > WIDTH_PX) continue;
            out[p] = dist[p] == 1 ? EDGE : c;
        }
        return t.png(out);
    }

    /**
     * EASY tutorial: the areas {@code guessed} revealed that none of {@code earlierGuesses} had,
     * striped and outlined, with everything else faded.
     */
    public static NewAreas newAreas(List<CountryBL> earlierGuesses, CountryBL guessed, CountryBL target) {
        Target t = new Target(target);
        boolean[] fresh = t.matches(guessed);
        for (CountryBL earlier : earlierGuesses) {
            boolean[] before = t.matches(earlier);
            for (int p = 0; p < t.size; p++) fresh[p] &= !before[p];
        }
        int freshPixels = 0;
        for (boolean f : fresh) if (f) freshPixels++;
        int percent = t.relevant == 0 ? 0 : (int) Math.round(freshPixels * 100.0 / t.relevant);

        boolean[] smooth = open(fresh, t.width, t.height);
        int[] areaOf = new int[t.size];
        int[] colorOf = colourAreas(smooth, t, areaOf);
        int[] dist = edgeDistances(areaOf, colorOf, t.width, t.height);

        int[] out = new int[t.size];
        for (int y = 0; y < t.height; y++) {
            for (int x = 0; x < t.width; x++) {
                int p = y * t.width + x;
                if (t.color[p] == GuessResultBL.GRAY_INDEX) continue;      // outside the flag
                int c = colorOf[areaOf[p]];
                if (c == 0) {
                    out[p] = VEIL;                                          // not new: faded
                } else if (dist[p] <= WIDTH_PX) {
                    out[p] = dist[p] == 1 ? EDGE : c;                       // outline
                } else if (((x + y) / STRIPE_PX) % 2 == 0) {
                    out[p] = (STRIPE_ALPHA << 24) | (c & 0xFFFFFF);         // stripe
                }
            }
        }
        return new NewAreas(t.png(out), percent);
    }

    // ----------------- Helpers -----------------

    /** The target flag's colour grid, and which pixels of a guess match it. */
    private static final class Target {
        final int width;
        final int height;
        final int size;
        final byte[] color;                     // the target's colour at each pixel (GRAY_INDEX = outside)
        final int relevant;                     // pixels that are part of the flag

        Target(CountryBL target) {
            GuessResultBL.FlagGrid t = GuessResultBL.gridFor(target);
            width = t.width();
            height = t.height();
            size = width * height;
            color = t.colorIndex();
            int count = 0;
            for (byte c : color) if (c != GuessResultBL.GRAY_INDEX) count++;
            relevant = count;
        }

        /** Pixels where the guessed flag matches - the same rule the game itself uses. */
        boolean[] matches(CountryBL guessed) {
            GuessResultBL.FlagGrid g = GuessResultBL.gridFor(guessed);
            boolean[] match = new boolean[size];
            int w = Math.min(width, g.width());
            int h = Math.min(height, g.height());
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int tc = color[y * width + x];
                    int gc = g.colorIndex()[y * g.width() + x];
                    if (tc == GuessResultBL.GRAY_INDEX || gc == GuessResultBL.GRAY_INDEX) continue;
                    match[y * width + x] = GuessResultBL.SIMILAR[gc][tc];
                }
            }
            return match;
        }

        String png(int[] argb) {
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            image.setRGB(0, 0, width, height, argb, 0, width);
            return GuessResultBL.encodeToBase64(image);
        }
    }

    /**
     * Splits the marked pixels into separate areas (a new area also starts where the target's
     * colour changes), fills {@code areaOf} with each pixel's area number, and returns each area's
     * colour: the big areas get one each, biggest first; 0 = not marked.
     */
    private static int[] colourAreas(boolean[] marked, Target t, int[] areaOf) {
        List<Integer> areaSizes = new ArrayList<>();
        areaSizes.add(0);                       // area numbers start at 1
        int[] queue = new int[t.size];
        for (int start = 0; start < t.size; start++) {
            if (!marked[start] || areaOf[start] != 0) continue;
            int id = areaSizes.size();
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            areaOf[start] = id;
            while (head < tail) {
                int p = queue[head++];
                int px = p % t.width;
                int py = p / t.width;
                if (px > 0)            tail = visit(p, p - 1,       id, marked, t.color, areaOf, queue, tail);
                if (px < t.width - 1)  tail = visit(p, p + 1,       id, marked, t.color, areaOf, queue, tail);
                if (py > 0)            tail = visit(p, p - t.width, id, marked, t.color, areaOf, queue, tail);
                if (py < t.height - 1) tail = visit(p, p + t.width, id, marked, t.color, areaOf, queue, tail);
            }
            areaSizes.add(tail);                // tail = how many pixels this area has
        }

        List<Integer> kept = new ArrayList<>();
        for (int id = 1; id < areaSizes.size(); id++) {
            if (areaSizes.get(id) >= t.relevant * MIN_AREA_SHARE) kept.add(id);
        }
        kept.sort((a, b) -> areaSizes.get(b) - areaSizes.get(a));
        int[] colorOf = new int[areaSizes.size()];
        for (int i = 0; i < kept.size() && i < COLORS.length; i++) {
            colorOf[kept.get(i)] = COLORS[i];
        }
        return colorOf;
    }

    /** Flood-fill step: adds neighbour q to the area if it is marked and has the same colour as p. */
    private static int visit(int p, int q, int id, boolean[] marked, byte[] color,
                             int[] areaOf, int[] queue, int tail) {
        if (marked[q] && areaOf[q] == 0 && color[q] == color[p]) {
            areaOf[q] = id;
            queue[tail++] = q;
        }
        return tail;
    }

    /** For every pixel of a coloured area: how far it is from that area's edge (1 = on the edge). */
    private static int[] edgeDistances(int[] areaOf, int[] colorOf, int width, int height) {
        int[] dist = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int p = y * width + x;
                int id = areaOf[p];
                if (colorOf[id] == 0) continue;
                int d = Math.min(
                        Math.min(edgeDist(dist, areaOf, id, x - 1, y, width, height),
                                 edgeDist(dist, areaOf, id, x - 1, y - 1, width, height)),
                        Math.min(edgeDist(dist, areaOf, id, x, y - 1, width, height),
                                 edgeDist(dist, areaOf, id, x + 1, y - 1, width, height)));
                dist[p] = d + 1;
            }
        }
        for (int y = height - 1; y >= 0; y--) {
            for (int x = width - 1; x >= 0; x--) {
                int p = y * width + x;
                int id = areaOf[p];
                if (colorOf[id] == 0) continue;
                int d = Math.min(
                        Math.min(edgeDist(dist, areaOf, id, x + 1, y, width, height),
                                 edgeDist(dist, areaOf, id, x + 1, y + 1, width, height)),
                        Math.min(edgeDist(dist, areaOf, id, x, y + 1, width, height),
                                 edgeDist(dist, areaOf, id, x - 1, y + 1, width, height)));
                dist[p] = Math.min(dist[p], d + 1);
            }
        }
        return dist;
    }

    /** Distance-to-edge of a neighbour: 0 if it is outside the image or not in the same area. */
    private static int edgeDist(int[] dist, int[] areaOf, int id, int x, int y, int width, int height) {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0;
        int q = y * width + x;
        return areaOf[q] == id ? dist[q] : 0;
    }

    /**
     * Smoothing ("opening"): shrinks the marked pixels by SMOOTH_PX, then grows what is left back
     * by the same amount. Big shapes come back unchanged; fringes, slivers and specks thinner than
     * that disappear.
     */
    private static boolean[] open(boolean[] marked, int width, int height) {
        int size = width * height;
        boolean[] outside = new boolean[size];
        for (int p = 0; p < size; p++) outside[p] = !marked[p];
        int[] toOutside = distanceTo(outside, true, width, height);
        boolean[] core = new boolean[size];
        for (int p = 0; p < size; p++) core[p] = marked[p] && toOutside[p] > SMOOTH_PX;

        int[] toCore = distanceTo(core, false, width, height);
        boolean[] result = new boolean[size];
        for (int p = 0; p < size; p++) result[p] = marked[p] && toCore[p] <= SMOOTH_PX;
        return result;
    }

    /**
     * Chessboard distance from every pixel to the nearest {@code seed} pixel (0 on a seed), in one
     * pass forwards and one backwards. {@code borderIsSeed}: count the area outside the image as seed.
     */
    private static int[] distanceTo(boolean[] seed, boolean borderIsSeed, int width, int height) {
        final int far = width + height;
        int outside = borderIsSeed ? 0 : far;
        int[] d = new int[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int p = y * width + x;
                if (seed[p]) { d[p] = 0; continue; }
                int m = far;
                m = Math.min(m, x > 0 ? d[p - 1] : outside);
                m = Math.min(m, y > 0 ? d[p - width] : outside);
                m = Math.min(m, x > 0 && y > 0 ? d[p - width - 1] : outside);
                m = Math.min(m, x < width - 1 && y > 0 ? d[p - width + 1] : outside);
                d[p] = Math.min(far, m + 1);
            }
        }
        for (int y = height - 1; y >= 0; y--) {
            for (int x = width - 1; x >= 0; x--) {
                int p = y * width + x;
                if (seed[p]) continue;
                int m = d[p] - 1;
                m = Math.min(m, x < width - 1 ? d[p + 1] : outside);
                m = Math.min(m, y < height - 1 ? d[p + width] : outside);
                m = Math.min(m, x < width - 1 && y < height - 1 ? d[p + width + 1] : outside);
                m = Math.min(m, x > 0 && y < height - 1 ? d[p + width - 1] : outside);
                d[p] = Math.min(d[p], m + 1);
            }
        }
        return d;
    }
}
