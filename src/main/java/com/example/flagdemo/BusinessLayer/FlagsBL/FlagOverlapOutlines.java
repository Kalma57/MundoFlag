package com.example.flagdemo.BusinessLayer.FlagsBL;

import com.example.flagdemo.BusinessLayer.CountryBL;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Flags tutorial only: draws a coloured outline around every area where a guessed flag matches
 * the target flag.
 *
 * It uses the same pixel grids and the same matching rule as {@link GuessResultBL}, so an outline
 * is exactly where the EASY reveal shows a match. The comparison is pixel-for-pixel at the same
 * position, so the one transparent picture this returns is laid over both the guessed flag and
 * the result image, and every area has the same colour on both.
 */
public final class FlagOverlapOutlines {

    // One colour per matching area, biggest area first. Bright colours that rarely appear in flags.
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

    // Areas smaller than this share of the flag (emblem edges, specks) get no outline
    private static final double MIN_AREA_SHARE = 0.015;

    private FlagOverlapOutlines() {}

    /**
     * @return a base64 PNG, the same size as the flags, transparent except for the outlines
     */
    public static String base64(CountryBL guessed, CountryBL target) {
        GuessResultBL.FlagGrid g = GuessResultBL.gridFor(guessed);
        GuessResultBL.FlagGrid t = GuessResultBL.gridFor(target);
        int width = Math.min(g.width(), t.width());
        int height = Math.min(g.height(), t.height());
        int size = width * height;

        // 1. Which pixels match - the same rule the reveal itself uses
        boolean[] match = new boolean[size];
        byte[] color = new byte[size];          // the target's colour there, so areas also split by colour
        int relevant = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int gc = g.colorIndex()[y * g.width() + x];
                int tc = t.colorIndex()[y * t.width() + x];
                if (gc == GuessResultBL.GRAY_INDEX || tc == GuessResultBL.GRAY_INDEX) continue;
                relevant++;
                match[y * width + x] = GuessResultBL.SIMILAR[gc][tc];
                color[y * width + x] = (byte) tc;
            }
        }

        // 2. Split the matching pixels into separate areas (flood fill, same colour only)
        int[] areaOf = new int[size];           // 0 = no area, otherwise the area's number
        List<Integer> areaSizes = new ArrayList<>();
        areaSizes.add(0);                       // area numbers start at 1
        int[] queue = new int[size];
        for (int start = 0; start < size; start++) {
            if (!match[start] || areaOf[start] != 0) continue;
            int id = areaSizes.size();
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            areaOf[start] = id;
            while (head < tail) {
                int p = queue[head++];
                int px = p % width;
                int py = p / width;
                if (px > 0)          tail = visit(p, p - 1,     id, match, color, areaOf, queue, tail);
                if (px < width - 1)  tail = visit(p, p + 1,     id, match, color, areaOf, queue, tail);
                if (py > 0)          tail = visit(p, p - width, id, match, color, areaOf, queue, tail);
                if (py < height - 1) tail = visit(p, p + width, id, match, color, areaOf, queue, tail);
            }
            areaSizes.add(tail);                // tail = how many pixels this area has
        }

        // 3. Keep the big areas, biggest first, one colour each
        List<Integer> kept = new ArrayList<>();
        for (int id = 1; id < areaSizes.size(); id++) {
            if (areaSizes.get(id) >= relevant * MIN_AREA_SHARE) kept.add(id);
        }
        kept.sort((a, b) -> areaSizes.get(b) - areaSizes.get(a));
        int[] colorOf = new int[areaSizes.size()];   // 0 = this area gets no outline
        for (int i = 0; i < kept.size() && i < COLORS.length; i++) {
            colorOf[kept.get(i)] = COLORS[i];
        }

        // 4. How far each pixel is from the edge of its own area (one pass forwards, one backwards),
        //    then paint the band along the edge: a 1 px dark line, then the area's colour
        int[] dist = new int[size];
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

        int[] out = new int[size];              // 0 = fully transparent
        for (int p = 0; p < size; p++) {
            int c = colorOf[areaOf[p]];
            if (c == 0 || dist[p] > WIDTH_PX) continue;
            out[p] = dist[p] == 1 ? EDGE : c;
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, out, 0, width);
        return GuessResultBL.encodeToBase64(image);
    }

    /** Flood-fill step: adds neighbour q to the area if it matches and has the same colour as p. */
    private static int visit(int p, int q, int id, boolean[] match, byte[] color,
                             int[] areaOf, int[] queue, int tail) {
        if (match[q] && areaOf[q] == 0 && color[q] == color[p]) {
            areaOf[q] = id;
            queue[tail++] = q;
        }
        return tail;
    }

    /** Distance-to-edge of a neighbour: 0 if it is outside the image or not in the same area. */
    private static int edgeDist(int[] dist, int[] areaOf, int id, int x, int y, int width, int height) {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0;
        int q = y * width + x;
        return areaOf[q] == id ? dist[q] : 0;
    }
}
