package com.example.flagdemo.BusinessLayer.BorderHopBL;

import com.example.flagdemo.BusinessLayer.CountryBL;
import com.example.flagdemo.DataAccessLayer.CountryController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.util.*;

/**
 * The map Border Hop is played on: every country is a node, and two countries are linked when
 * they share a land border (the Countries table's neighborList) or one of the short crossings
 * listed in data/border-hop-links.json (a bridge, a tunnel, a narrow strait).
 *
 * Only the largest connected group of countries is playable - with the crossings it holds
 * almost the whole world (169 countries); remote islands with no link at all, and the odd small
 * group cut off from the rest (Haiti and the Dominican Republic), never appear in a puzzle and
 * are refused as guesses.
 *
 * Everything here is breadth-first search over ~170 nodes, well under a millisecond, so nothing
 * is precomputed: distances and routes are worked out when asked for.
 */
public final class BorderGraphBL {

    private static volatile BorderGraphBL instance;

    /** iso3 -> linked iso3 codes (playable countries only). */
    private final Map<String, Set<String>> links = new HashMap<>();
    private final Map<String, CountryBL> byIso3 = new HashMap<>();
    private final Set<String> excludedEndpoints = new HashSet<>();

    public static BorderGraphBL get(CountryController cc) {
        BorderGraphBL local = instance;
        if (local == null) {
            synchronized (BorderGraphBL.class) {
                local = instance;
                if (local == null) {
                    local = new BorderGraphBL(cc);
                    instance = local;
                }
            }
        }
        return local;
    }

    private BorderGraphBL(CountryController cc) {
        Map<String, Set<String>> all = new HashMap<>();
        Map<String, CountryBL> allByIso3 = new HashMap<>();
        for (CountryBL c : cc.getAllCountries()) {
            if (c.getIso3() == null || c.getIso3().isBlank()) continue;
            allByIso3.put(c.getIso3(), c);
            all.put(c.getIso3(), new HashSet<>());
        }
        for (CountryBL c : cc.getAllCountries()) {
            String list = c.getNeighborsList();
            if (list == null || c.getIso3() == null) continue;
            for (String raw : list.split(",")) {
                String n = raw.trim();
                if (!n.isEmpty() && all.containsKey(n)) link(all, c.getIso3(), n);
            }
        }

        try (InputStream in = BorderGraphBL.class.getResourceAsStream("/data/border-hop-links.json")) {
            if (in != null) {
                JsonNode root = new ObjectMapper().readTree(in);
                for (JsonNode pair : root.path("extraLinks")) {
                    String a = pair.get(0).asText(), b = pair.get(1).asText();
                    if (all.containsKey(a) && all.containsKey(b)) link(all, a, b);
                    else System.err.println("Border Hop: unknown country code in extra link " + a + "-" + b);
                }
                for (JsonNode code : root.path("excludedEndpoints")) excludedEndpoints.add(code.asText());
            }
        } catch (Exception e) {
            System.err.println("Could not read data/border-hop-links.json: " + e.getMessage());
        }

        // Keep only the largest connected group
        Set<String> seen = new HashSet<>();
        Set<String> largest = Set.of();
        for (String start : all.keySet()) {
            if (seen.contains(start) || all.get(start).isEmpty()) continue;
            Set<String> group = distancesFrom(all, start).keySet();
            seen.addAll(group);
            if (group.size() > largest.size()) largest = group;
        }
        for (String iso : largest) {
            Set<String> kept = new HashSet<>(all.get(iso));
            kept.retainAll(largest);
            links.put(iso, Collections.unmodifiableSet(kept));
            byIso3.put(iso, allByIso3.get(iso));
        }
    }

    private static void link(Map<String, Set<String>> graph, String a, String b) {
        if (a.equals(b)) return;
        graph.get(a).add(b);
        graph.get(b).add(a);
    }

    // -------------------- Queries --------------------

    public boolean isPlayable(CountryBL c) {
        return c != null && c.getIso3() != null && links.containsKey(c.getIso3());
    }

    /** A country that may be a day's start or goal (playable, and not one of the excluded territories). */
    public boolean isEndpointCandidate(String iso3) {
        return links.containsKey(iso3) && !excludedEndpoints.contains(iso3);
    }

    public CountryBL country(String iso3) { return byIso3.get(iso3); }

    public Set<String> neighbors(String iso3) { return links.getOrDefault(iso3, Set.of()); }

    /** Every playable country code, sorted so a date-seeded pick is reproducible. */
    public List<String> playableCodes() {
        List<String> codes = new ArrayList<>(links.keySet());
        Collections.sort(codes);
        return codes;
    }

    /** Number of borders crossed from {@code from} to every playable country. */
    public Map<String, Integer> distancesFrom(String from) {
        return distancesFrom(links, from);
    }

    private static Map<String, Integer> distancesFrom(Map<String, Set<String>> graph, String from) {
        Map<String, Integer> dist = new HashMap<>();
        if (!graph.containsKey(from)) return dist;
        ArrayDeque<String> queue = new ArrayDeque<>();
        dist.put(from, 0);
        queue.add(from);
        while (!queue.isEmpty()) {
            String u = queue.poll();
            for (String v : graph.get(u)) {
                if (dist.containsKey(v)) continue;
                dist.put(v, dist.get(u) + 1);
                queue.add(v);
            }
        }
        return dist;
    }

    /**
     * The cheapest route from {@code from} to {@code to} where stepping onto a country in
     * {@code free} costs nothing and any other country costs one (0-1 breadth-first search).
     * With an empty {@code free} set this is simply a shortest route; with the player's guesses
     * as {@code free} it is the fewest further countries they still need, and its first non-free
     * country is the hint. Returns the route including both ends, or an empty list.
     */
    public List<String> cheapestRoute(String from, String to, Set<String> free) {
        if (!links.containsKey(from) || !links.containsKey(to)) return List.of();
        Map<String, Integer> cost = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        ArrayDeque<String> deque = new ArrayDeque<>();
        cost.put(from, 0);
        deque.add(from);
        while (!deque.isEmpty()) {
            String u = deque.pollFirst();
            if (u.equals(to)) break;
            // Neighbours in a fixed order, so the same puzzle always yields the same route and hint
            List<String> next = new ArrayList<>(links.get(u));
            Collections.sort(next);
            for (String v : next) {
                int step = (free.contains(v) || v.equals(to)) ? 0 : 1;
                int c = cost.get(u) + step;
                if (c < cost.getOrDefault(v, Integer.MAX_VALUE)) {
                    cost.put(v, c);
                    previous.put(v, u);
                    if (step == 0) deque.addFirst(v); else deque.addLast(v);
                }
            }
        }
        if (!cost.containsKey(to)) return List.of();
        LinkedList<String> route = new LinkedList<>();
        for (String at = to; at != null; at = previous.get(at)) route.addFirst(at);
        return route;
    }

    /** A route from {@code from} to {@code to} using only countries in {@code allowed} (plus the two ends), or empty. */
    public List<String> routeWithin(String from, String to, Set<String> allowed) {
        Map<String, String> previous = new HashMap<>();
        Set<String> seen = new HashSet<>(List.of(from));
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) {
            String u = queue.poll();
            if (u.equals(to)) break;
            List<String> next = new ArrayList<>(neighbors(u));
            Collections.sort(next);
            for (String v : next) {
                if (seen.contains(v) || !(allowed.contains(v) || v.equals(to))) continue;
                seen.add(v);
                previous.put(v, u);
                queue.add(v);
            }
        }
        if (!seen.contains(to)) return List.of();
        LinkedList<String> route = new LinkedList<>();
        for (String at = to; at != null; at = previous.get(at)) route.addFirst(at);
        return route;
    }

    /** The countries reachable from {@code from} stepping only on countries in {@code allowed}. */
    public Set<String> reachableWithin(String from, Set<String> allowed) {
        Set<String> seen = new HashSet<>(List.of(from));
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(from));
        while (!queue.isEmpty()) {
            String u = queue.poll();
            for (String v : neighbors(u)) {
                if (allowed.contains(v) && seen.add(v)) queue.add(v);
            }
        }
        return seen;
    }
}
