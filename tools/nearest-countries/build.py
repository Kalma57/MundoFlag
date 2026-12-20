"""
Builds src/main/resources/data/nearest-countries.json: for every country in the DB that has no
land neighbours (islands, island nations, territories), the 3 countries nearest to it - measured
coast to coast on the real map borders (static/assets/countries-50m.json, the globe's own map),
not centre to centre. The Daily Quiz uses it for stage 2 ("name its neighbours") when the
country of the day has no land neighbours.

Why: centre-to-centre distance puts the wrong countries first. Aruba's nearest were the
Dominican Republic, Puerto Rico and Haiti, while Venezuela - 27 km from Aruba's coast - lost
because its centre is 770 km away.

Run from the repository root (needs Python 3 and numpy):
    python3 tools/nearest-countries/build.py
"""
import json
import math
import re
import sqlite3
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "src/main/resources"
COUNT = 3

# Not countries a player would name as a neighbour (or not a place on the map at all)
NOT_A_NEIGHBOUR = {"European Union", "United Nations", "Antarctica"}


def db_countries():
    con = sqlite3.connect(RES / "data/MundoFlag.db")
    rows = con.execute("select CountryName, Latitude, Longitude, neighborList from Countries").fetchall()
    return {name: (lat, lon, (nb or "").strip()) for name, lat, lon, nb in rows}


def js_object(source, var_name):
    """The "key": "value" / "key": { lat, lon } pairs of one object literal in globe.js."""
    start = source.index("const " + var_name + " = {")
    end = source.index("\n};", start)
    return source[start:end]


def map_names():
    """DB name -> map name, and map name -> (lat, lon) for the tiny places drawn as points."""
    source = (RES / "static/js/globe.js").read_text(encoding="utf-8")
    mapping = dict(re.findall(r'"([^"]+)":\s*"([^"]+)"', js_object(source, "countryNameMapping")))
    points = {name: (float(lat), float(lon)) for name, lat, lon in re.findall(
        r'"([^"]+)":\s*\{\s*lat:\s*(-?[\d.]+),\s*lon:\s*(-?[\d.]+)\s*\}', js_object(source, "tinyCountriesExtras"))}
    return mapping, points


# Parts of a country farther than this from its home (its largest part) are not counted -
# France's overseas departments, New Zealand's far-off islands, Ascension for St Helena:
# otherwise France would be "nearest" to Madagascar through Réunion, and Liberia to St Helena
# through Ascension.
HOME_REGION_KM = 1000


def area(piece):
    """Rough area of one ring (degrees squared, shoelace on lon * cos(lat), lat) - only used
    to tell which part of a country is the biggest."""
    lat = piece[:, 0]
    lon = piece[:, 1] * np.cos(lat)
    return abs(float(np.dot(lon, np.roll(lat, -1)) - np.dot(lat, np.roll(lon, -1)))) / 2


def detached_parts():
    """Map name -> {part index: territory}: overseas parts that globe.js shows as their own
    country (Réunion, Guadeloupe... out of France; Svalbard and Jan Mayen out of Norway) -
    read from globe.js's DETACHED_SUBPOLYGONS, so both see the same countries."""
    source = (RES / "static/js/globe.js").read_text(encoding="utf-8")
    block = js_object(source, "DETACHED_SUBPOLYGONS")
    parts = {}
    for parent, body in re.findall(r'"([^"]+)":\s*\{(.*?)\n    \}', block, re.S):
        for territory, indices in re.findall(r'"([^"]+)":\s*\[([\d,\s]+)\]', body):
            for i in indices.split(","):
                parts.setdefault(parent, {})[int(i)] = territory
    return parts


def border_points():
    """Map name -> array of (lat, lon) radians: every vertex of the country's borders near home."""
    topo = json.loads((RES / "static/assets/countries-50m.json").read_text(encoding="utf-8"))
    sx, sy = topo["transform"]["scale"]
    tx, ty = topo["transform"]["translate"]
    arcs = []
    for arc in topo["arcs"]:
        x = y = 0
        pts = []
        for dx, dy in arc:
            x += dx
            y += dy
            pts.append((y * sy + ty, x * sx + tx))      # (lat, lon) in degrees
        arcs.append(pts)

    detached = detached_parts()
    pieces_of = {}
    for g in topo["objects"]["countries"]["geometries"]:
        name = (g.get("properties") or {}).get("name")
        if not name:
            continue
        polygons = [g["arcs"]] if g["type"] == "Polygon" else g["arcs"] if g["type"] == "MultiPolygon" else []
        for i, polygon in enumerate(polygons):
            piece = [pt for ring in polygon[:1] for index in ring for pt in arcs[index if index >= 0 else ~index]]
            if piece:
                owner = detached.get(name, {}).get(i, name)
                pieces_of.setdefault(owner, []).append(np.radians(np.array(piece)))

    result = {}
    for name, pieces in pieces_of.items():
        home = max(pieces, key=area)
        result[name] = np.concatenate([p for p in pieces if km(home, p) <= HOME_REGION_KM])
    return result


def km(a, b):
    """Smallest distance in km between any point of a and any point of b (arrays of radians)."""
    lat1, lon1 = a[:, None, 0], a[:, None, 1]
    lat2, lon2 = b[None, :, 0], b[None, :, 1]
    h = np.sin((lat2 - lat1) / 2) ** 2 + np.cos(lat1) * np.cos(lat2) * np.sin((lon2 - lon1) / 2) ** 2
    return float(6371 * 2 * np.arcsin(np.sqrt(np.clip(h, 0, 1))).min())


def main():
    countries = db_countries()
    mapping, tiny_points = map_names()
    borders = border_points()

    # Where each DB country is: its map borders, else its point on the globe, else its DB centre
    shape = {}
    for name, (lat, lon, _) in countries.items():
        map_name = mapping.get(name, name)
        if map_name in borders:
            shape[name] = borders[map_name]
        elif map_name in tiny_points:
            shape[name] = np.radians(np.array([tiny_points[map_name]]))
        elif lat or lon:
            shape[name] = np.radians(np.array([(lat, lon)]))
    # Coarse copy of each shape (every 8th point) for a fast first pass
    coarse = {name: pts[::8] if len(pts) > 64 else pts for name, pts in shape.items()}

    nearest = {}
    for name, (_, _, neighbours) in sorted(countries.items()):
        if neighbours or name not in shape or name in NOT_A_NEIGHBOUR:
            continue
        candidates = [c for c in shape if c != name and c not in NOT_A_NEIGHBOUR]
        rough = sorted(candidates, key=lambda c: km(coarse[name], coarse[c]))[:12]
        exact = sorted(rough, key=lambda c: km(shape[name], shape[c]))
        nearest[name] = exact[:COUNT]

    out = RES / "data/nearest-countries.json"
    out.write_text(json.dumps(nearest, ensure_ascii=False, indent=1, sort_keys=True) + "\n", encoding="utf-8")
    print(f"{len(nearest)} countries written to {out.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
