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


# Parts of a country farther than this from its centre are not counted (France's overseas
# departments, New Zealand's far-off islands...): otherwise France would be "nearest" to
# Madagascar through Réunion, and Tokelau nearer to New Zealand than Australia.
HOME_REGION_KM = 1000


def border_points(centres):
    """Map name -> array of (lat, lon) radians: every vertex of the country's borders near home.

    centres: map name -> (lat, lon) degrees of the country's centre, where known."""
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

    def rings(geometry):
        if geometry["type"] == "Polygon":
            return geometry["arcs"]
        if geometry["type"] == "MultiPolygon":
            return [ring for polygon in geometry["arcs"] for ring in polygon]
        return []

    result = {}
    for g in topo["objects"]["countries"]["geometries"]:
        name = (g.get("properties") or {}).get("name")
        if not name:
            continue
        pieces = []
        for ring in rings(g):
            piece = []
            for index in ring:
                piece.extend(arcs[index if index >= 0 else ~index])
            if piece:
                pieces.append(np.radians(np.array(piece)))
        if not pieces:
            continue
        centre = centres.get(name)
        if centre is not None:
            home = np.radians(np.array([centre]))
            near = [p for p in pieces if km(home, p) <= HOME_REGION_KM]
            pieces = near or pieces
        result[name] = np.concatenate(pieces)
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
    centres = {mapping.get(n, n): (lat, lon) for n, (lat, lon, _) in countries.items() if lat or lon}
    borders = border_points(centres)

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
