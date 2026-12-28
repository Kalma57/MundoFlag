import * as THREE from 'three';
import { OrbitControls } from '/controls/OrbitControls.js';
import ThreeGlobe from 'three-globe';
import { __setPrecomputedPolygonGeometry } from 'three-conic-polygon-geometry';

// Country name mapping - critical for matching between DB and map
const countryNameMapping = {
    // Cases of "&" vs "and" and abbreviations
    "Antigua & Barbuda": "Antigua and Barb.",
    "Trinidad & Tobago": "Trinidad and Tobago",
    "Bosnia & Herzegovina": "Bosnia and Herz.",
    "São Tomé & Príncipe": "São Tomé and Principe",
    "St Vincent & the Grenadines": "St. Vin. and Gren.",
    "St Kitts & Nevis": "St. Kitts and Nevis",
    "St Lucia": "Saint Lucia",
    "St Martin": "St-Martin",
    "St Barthélemy": "St-Barthélemy",
    "St Helena": "Saint Helena",
    "St Pierre & Miquelon": "St. Pierre and Miquelon",
    "Turks & Caicos Islands": "Turks and Caicos Is.",
    "Wallis & Futuna": "Wallis and Futuna Is.",
    "Svalbard & Jan Mayen": "Svalbard and Jan Mayen",
    "South Georgia & South Sandwich Islands": "S. Geo. and the Is.",
    "Heard & McDonald Islands": "Heard I. and McDonald Is.",

    // United States (DB says "United States", map says "United States of America").
    // "United Kingdom" needs no entry at all - the DB and map names already match exactly.
    // (Stale "USA"/"UK" aliases used to live here too, but neither is the DB's real name -
    // they only ever silently broke the reverse map-name -> DB-name lookup this click-based
    // game depends on, redirecting a correct click to a name the DB doesn't have.)
    "United States": "United States of America",

    // Republic name changes (TopoJSON uses abbreviations)
    "Central African Republic": "Central African Rep.",
    "Dominican Republic": "Dominican Rep.",
    "Equatorial Guinea": "Eq. Guinea",

    // Congo
    "Congo - Kinshasa": "Dem. Rep. Congo",
    "Congo - Brazzaville": "Congo",

    // Political and regional adjustments
    "North Macedonia": "Macedonia",
    "Myanmar (Burma)": "Myanmar",
    "Western Sahara": "W. Sahara",
    "South Sudan": "S. Sudan",
    "Eswatini": "eSwatini",
    "Cape Verde": "Cabo Verde",
    "Falkland Islands": "Falkland Is.",
    "French Southern Territories": "Fr. S. Antarctic Lands",
    "Solomon Islands": "Solomon Is.",

    // Apostrophe fix (your DB uses a curly apostrophe ’, the map expects a straight one ')
    "Côte d’Ivoire": "Côte d'Ivoire",

    // Chinese territories
    "Macao SAR China": "Macao",
    "Hong Kong SAR China": "Hong Kong",

    // Small islands/territories present as real polygons in the map data, just under a more
    // abbreviated name than our DB uses (previously unmapped, so clicking them always failed).
    "British Virgin Islands": "British Virgin Is.",
    "Cayman Islands": "Cayman Is.",
    "Cook Islands": "Cook Is.",
    "French Polynesia": "Fr. Polynesia",
    "Marshall Islands": "Marshall Is.",
    "Northern Mariana Islands": "N. Mariana Is.",
    "Pitcairn Islands": "Pitcairn Is.",
    "Vatican City": "Vatican",
    "Faroe Islands": "Faeroe Is.",
    "US Virgin Islands": "U.S. Virgin Is.",
    "British Indian Ocean Territory": "Br. Indian Ocean Ter."
};

// Coordinates for micro-states that are too small to appear as their own
// polygon in the world-atlas dataset. These are rendered as point markers
// instead, but only for names actually missing from the loaded map data
// (checked at runtime in initGlobe) — everything else is a real vector
// polygon now, so it stays crisp and visible at any zoom level.
const tinyCountriesExtras = {
    "Trinidad and Tobago": { lat: 10.69, lon: -61.22 },
    "St. Vin. and Gren.": { lat: 12.98, lon: -61.28 },
    "Grenada": { lat: 12.11, lon: -61.67 },
    "Saint Lucia": { lat: 13.90, lon: -60.97 },
    "Barbados": { lat: 13.19, lon: -59.54 },
    "Luxembourg": { lat: 49.81, lon: 6.12 },
    "Monaco": { lat: 43.75, lon: 7.41 },
    "Malta": { lat: 35.93, lon: 14.37 },
    "Andorra": { lat: 42.54, lon: 1.60 },
    "Anguilla": { lat: 18.22, lon: -63.06 },
    "Aruba": { lat: 12.52, lon: -69.96 },
    "Bermuda": { lat: 32.32, lon: -64.75 },
    "Gibraltar": { lat: 36.13, lon: -5.34 },
    "Guernsey": { lat: 49.46, lon: -2.58 },
    "Isle of Man": { lat: 54.23, lon: -4.54 },
    "Jersey": { lat: 49.21, lon: -2.13 },
    "Liechtenstein": { lat: 47.16, lon: 9.55 },
    "Macau": { lat: 22.19, lon: 113.54 },
    "Nauru": { lat: -0.52, lon: 166.93 },
    "San Marino": { lat: 43.94, lon: 12.45 },
    "Singapore": { lat: 1.35, lon: 103.81 },
    "Tuvalu": { lat: -7.10, lon: 177.64 },
    // no polygon of their own in the map data (Christmas and Cocos share one "Indian Ocean Ter.")
    "Bouvet Island": { lat: -54.42, lon: 3.41 },
    "Tokelau": { lat: -8.97, lon: -171.86 },
    "Christmas Island": { lat: -10.45, lon: 105.69 },
    "Cocos (Keeling) Islands": { lat: -12.16, lon: 96.87 }
};

// Some countries' map polygon is a MultiPolygon that includes overseas territories our own DB
// models as their OWN separate country (own capital, own flag) - Mayotte/Réunion/Martinique/
// Guadeloupe/French Guiana are all real rows in the Countries table, not just parts of France,
// and Svalbard & Jan Mayen is its own row too, not just part of Norway. Left in place, clicking
// (or coloring a guess of) the parent would wrongly claim that territory. Indices found by
// inspecting the actual /assets/countries-50m.json - see tools/ for how to re-derive these if
// the map data file is ever swapped out.
const DETACHED_SUBPOLYGONS = {
    "France": {
        "Mayotte": [3],
        "Réunion": [4],
        "Martinique": [5],
        "Guadeloupe": [6, 7, 8],
        "French Guiana": [9]
    },
    "Norway": {
        "Svalbard and Jan Mayen": [22, 23, 24, 25, 26, 27, 28, 29, 30, 31]
    }
};

// Takes each detached territory's sub-polygons OUT of the parent and re-adds them as their OWN
// feature named exactly like our DB row. Previously they were only stripped, so no polygon
// existed for them at all: guessing e.g. French Guiana stored a color nobody ever drew, and
// clicking it hit nothing. The precomputed geometry is keyed by the coordinates of each single
// polygon (not by country), so these re-added polygons still hit polygon-geometry.bin.
function stripDetachedSubPolygons(data) {
    const added = [];
    for (const feature of data.features) {
        const territories = DETACHED_SUBPOLYGONS[feature.properties.name];
        if (!territories || feature.geometry.type !== 'MultiPolygon') continue;
        const original = feature.geometry.coordinates;
        const stripped = new Set();
        for (const [territoryName, indices] of Object.entries(territories)) {
            added.push({
                type: 'Feature',
                properties: { name: territoryName },
                geometry: { type: 'MultiPolygon', coordinates: indices.map(i => original[i]) }
            });
            indices.forEach(i => stripped.add(i));
        }
        feature.geometry.coordinates = original.filter((_, i) => !stripped.has(i));
    }
    data.features.push(...added);
}

/**
 * A few countries (Russia, Fiji, Antarctica) have a ring that crosses the antimeridian
 * (e.g. one vertex at 179.9°, the next at -179.9° - a real ~0.2° hop, but a naive point-in-
 * polygon test sees a fake ~359.8° edge spanning nearly the whole globe's longitude range).
 * That turns into false-positive hits at the SAME latitude but completely unrelated
 * longitudes (verified: a click near Jan Mayen at 71°N, 8°W was wrongly resolving to Russia,
 * whose Arctic coast sits at a similar latitude on the other side of the date line).
 * Fixed once here by "unwrapping" each ring's longitudes into a continuous sequence (letting
 * them run past ±180° instead of snapping back) - findCountryAtLatLon then tests the click
 * point at its normal longitude plus/minus 360° so it still matches whichever "copy" the ring
 * ended up unwrapped into.
 */
function unwrapAntimeridianRings(data) {
    for (const feature of data.features) {
        const geom = feature.geometry;
        if (!geom) continue;
        const polys = geom.type === 'Polygon' ? [geom.coordinates] : geom.type === 'MultiPolygon' ? geom.coordinates : [];
        for (const poly of polys) {
            for (const ring of poly) {
                let offset = 0;
                let prevRawLon = ring[0][0];
                for (let i = 1; i < ring.length; i++) {
                    const rawLon = ring[i][0];
                    const diff = rawLon - prevRawLon;
                    if (diff > 180) offset -= 360;
                    else if (diff < -180) offset += 360;
                    if (offset !== 0) ring[i][0] = rawLon + offset;
                    prevRawLon = rawLon;
                }
            }
        }
    }
}

// Real map polygons with no corresponding row in our own Countries DB at all (disputed
// territories, uninhabited possessions, autonomous regions never modeled as their own
// "country" here) - a click here can never be confirmed, so it should never even register as
// a selection in the first place rather than letting the player pick something and then
// silently fail on Confirm.
const NON_PLAYABLE_TERRITORIES = new Set([
    "Ashmore and Cartier Is.", "Indian Ocean Ter.",
    "N. Cyprus", "Palestine", "Siachen Glacier", "Somaliland", "Åland"
]);

// Reverse of countryNameMapping (map-name -> DB-name) - built once below, used to translate
// a clicked polygon's map-dataset name back into the name our own DB/backend expects.
const reverseCountryNameMapping = {};
for (const [dbName, mapName] of Object.entries(countryNameMapping)) {
    reverseCountryNameMapping[mapName] = dbName;
}
function mapNameToDbName(mapName) {
    return reverseCountryNameMapping[mapName] || mapName;
}

const SKY_COLOR = 0xffffff;

let scene, camera, renderer, controls, world;
let countriesData = null;
let guessedCountriesColors = {};
let missingPolygonNames = new Set();
let guessedPoints = [];
let selectedMapName = null;
let countryClickCallback = null;

/** Camera distance at which the whole globe (radius 100 + atmosphere) fits the canvas, in its narrower direction. */
function fitDistance(canvas) {
    const aspect = canvas.clientWidth / Math.max(1, canvas.clientHeight);
    const vHalf = (50 / 2) * Math.PI / 180;                      // camera fov is 50deg vertical
    const hHalf = Math.atan(Math.tan(vHalf) * aspect);
    return Math.max(200, (100 * 1.12) / Math.sin(Math.min(vHalf, hHalf)));
}

/** Where the camera starts (and returns to on Play Again): desktop keeps its usual 200, phones fit the whole globe. */
function startDistance(canvas) {
    return canvas && canvas.clientWidth < 600 ? fitDistance(canvas) : 200;
}

export async function initGlobe() {
    const canvas = document.getElementById('globeCanvas');
    if (!canvas) return;

    scene = new THREE.Scene();
    scene.background = new THREE.Color(SKY_COLOR);

    camera = new THREE.PerspectiveCamera(50, canvas.clientWidth / canvas.clientHeight, 0.1, 2000);
    camera.position.set(0, 0, 200);

    renderer = new THREE.WebGLRenderer({ canvas, antialias: true });
    // Cap the pixel ratio — on 3x/4x-DPI screens rendering at the full
    // native ratio multiplies the pixel count for little visible gain
    // and was a real contributor to the frame-rate lag.
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    // false = leave the canvas's CSS size to the page; only the drawing buffer follows it
    renderer.setSize(canvas.clientWidth, canvas.clientHeight, false);

    // Phones: the desktop camera distance (200) crops the top and bottom of the globe in a small,
    // squarer frame - start far enough back that the whole globe fits.
    camera.position.set(0, 0, startDistance(canvas));

    // Keep the picture sharp and undistorted when the frame changes size (phone rotation,
    // window resize, the layout settling after fonts load) - it used to be sized only once.
    if (window.ResizeObserver) {
        new ResizeObserver(() => {
            const w = canvas.clientWidth, h = canvas.clientHeight;
            if (!w || !h) return;
            renderer.setSize(w, h, false);
            camera.aspect = w / h;
            camera.updateProjectionMatrix();
            renderer.render(scene, camera);
        }).observe(canvas);
    }

    // Soft fill light + a "sun" so the sphere shows a realistic lit/shaded side
    scene.add(new THREE.AmbientLight(0xffffff, 1.3));
    const sun = new THREE.DirectionalLight(0xffffff, 1.1);
    sun.position.set(-2, 1, 1);
    scene.add(sun);

    world = new ThreeGlobe()
        .globeImageUrl('/assets/earth-day.jpg')
        .showAtmosphere(true)
        .atmosphereColor('#ffffff')
        .atmosphereAltitude(0.18)
        .polygonCapColor(capColorFor)
        .polygonSideColor(sideColorFor)
        .polygonStrokeColor(strokeColorFor)
        .polygonAltitude(altitudeFor)
        .polygonsTransitionDuration(200)
        .pointLat('lat')
        .pointLng('lng')
        .pointColor('color')
        .pointAltitude(0.012)
        .pointRadius(0.45)
        .pointResolution(24)
        .pointsMerge(false)
        .pointsData([]);

    scene.add(world);

    controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = false;
    controls.rotateSpeed = 0.25;
    // GLOBE_RADIUS is hardcoded to 100 inside three-globe — going below
    // that puts the camera inside the (backface-culled) sphere, which
    // renders as a blank white screen. 118 keeps a safe margin outside
    // the atmosphere shell (radius 100 * 1.18) while still allowing a
    // close zoom on small countries.
    controls.minDistance = 118;
    controls.maxDistance = 480;

    setupClickDetection(canvas);

    try {
        const [topoResponse, manifest, geometryBuffer] = await Promise.all([
            fetch('/assets/countries-50m.json').then(r => r.json()),
            fetch('/assets/polygon-geometry-manifest.json?v=2').then(r => r.json()),
            fetch('/assets/polygon-geometry.bin?v=2').then(r => r.arrayBuffer())
        ]);
        countriesData = topojson.feature(topoResponse, topoResponse.objects.countries);
        stripDetachedSubPolygons(countriesData);
        unwrapAntimeridianRings(countriesData);

        // Only micro-states genuinely missing a polygon in this dataset need
        // the point-marker fallback — everything else renders as a real,
        // true-to-scale vector polygon.
        const featureNames = new Set(countriesData.features.map(f => f.properties.name));
        missingPolygonNames = new Set(
            Object.keys(tinyCountriesExtras).filter(name => !featureNames.has(name))
        );

        // Supplies the precomputed cap/side triangulation for every country so
        // the browser never has to build it live (~7.5s of blocking work for
        // all 241 countries otherwise) — see tools/globe-geometry-build.
        __setPrecomputedPolygonGeometry(manifest, geometryBuffer);

        world.polygonsData(paintedFeatures());
    } catch (error) {
        console.error("Globe Error:", error);
    }

    animate();
}

// Only the countries that are actually painted (guessed, revealed or selected) are handed to the
// globe's polygon layer. An unpainted country is fully transparent anyway, but as a polygon it
// was still built and drawn on every frame - all 1616 of them, invisible, with their sides and
// border lines - which made every frame heavy, the globe sluggish and the first seconds after
// loading look stuck. Clicks don't need these meshes: findCountryAtLatLon() tests the click
// against countriesData directly.
function paintedFeatures() {
    if (!countriesData) return [];
    return countriesData.features.filter(f =>
        f.properties.name === selectedMapName || guessedCountriesColors[f.properties.name] !== undefined);
}

function capColorFor(feat) {
    if (feat.properties.name === selectedMapName) return 'rgba(124,77,255,0.55)';
    return guessedCountriesColors[feat.properties.name] || 'rgba(0,0,0,0)';
}

function sideColorFor(feat) {
    if (feat.properties.name === selectedMapName) return 'rgba(124,77,255,0.3)';
    return guessedCountriesColors[feat.properties.name] ? 'rgba(0,0,0,0.25)' : 'rgba(0,0,0,0)';
}

function strokeColorFor(feat) {
    if (feat.properties.name === selectedMapName) return '#7c4dff';
    return guessedCountriesColors[feat.properties.name] ? '#222222' : 'rgba(0,0,0,0)';
}

function altitudeFor(feat) {
    if (feat.properties.name === selectedMapName) return 0.006;
    return guessedCountriesColors[feat.properties.name] ? 0.006 : 0;
}

/**
 * Click-to-select support (used by the Capital Locations globe game). The bare `three-globe`
 * package (as opposed to the higher-level `globe.gl`) has no built-in onPolygonClick - it's
 * just a THREE.Object3D meant to be dropped into your own scene, so hit-testing is done by
 * hand here: raycast against the globe to find the clicked (lat, lng) - using the exact
 * inverse of three-globe's own polar2Cartesian formula so it lines up with the rendered
 * polygons - then a standard point-in-polygon test against the same GeoJSON features
 * colorCountry() already paints finds which country was clicked.
 */
const raycaster = new THREE.Raycaster();
const pointerNDC = new THREE.Vector2();
let pointerDownPos = null;

function setupClickDetection(canvas) {
    canvas.addEventListener('pointerdown', (e) => {
        pointerDownPos = { x: e.clientX, y: e.clientY };
    });
    canvas.addEventListener('pointerup', (e) => {
        if (!pointerDownPos) return;
        const dx = e.clientX - pointerDownPos.x;
        const dy = e.clientY - pointerDownPos.y;
        pointerDownPos = null;
        // Only a near-stationary press counts as a click - anything more was a
        // drag-to-rotate gesture and must never register as a guess. A fingertip wobbles more
        // than a mouse during a tap, so touch gets a little more room.
        const maxMove = e.pointerType === 'touch' ? 12 : 6;
        if (Math.sqrt(dx * dx + dy * dy) > maxMove) return;
        handleCanvasClick(e, canvas);
    });
}

function handleCanvasClick(event, canvas) {
    if (!world || !countriesData || !camera) return;

    const rect = canvas.getBoundingClientRect();
    pointerNDC.x = ((event.clientX - rect.left) / rect.width) * 2 - 1;
    pointerNDC.y = -((event.clientY - rect.top) / rect.height) * 2 + 1;

    raycaster.setFromCamera(pointerNDC, camera);
    // Where the tap meets the globe's surface: a direct ray/sphere calculation against the globe
    // ball (radius 100, centred at the origin - three-globe's GLOBE_RADIUS; the world object is
    // never moved, only the camera). This used to test the ray against every one of the globe's
    // meshes (hundreds of country shapes plus the atmosphere shell) on each tap, which was the
    // slow part of a tap on a phone; the country is found from the lat/lng afterwards anyway.
    // Missing the ball (tapping the space around it) is not a click on anything.
    if (!raycaster.ray.intersectSphere(GLOBE_SURFACE, globeHitPoint)) return;

    const { lat, lng } = cartesianToLatLon(globeHitPoint);
    const feature = findCountryAtLatLon(lat, lng);
    if (!feature || NON_PLAYABLE_TERRITORIES.has(feature.properties.name)) return;
    const dbName = mapNameToDbName(feature.properties.name);

    // A country that's already colored (guessed, revealed or found) shows its name where it was
    // tapped, so the player can tell which colored shape is which and how close it is.
    if (guessedCountriesColors[feature.properties.name] !== undefined) {
        showCountryNameLabel(dbName, event.clientX, event.clientY);
    }
    if (countryClickCallback) {
        countryClickCallback(dbName);
    }
}

const GLOBE_SURFACE = new THREE.Sphere(new THREE.Vector3(0, 0, 0), 100);
const globeHitPoint = new THREE.Vector3();

/* Small name label shown for 2 seconds at the tap point (one element, reused). */
let countryNameLabel = null;
let countryNameLabelTimer = null;
function showCountryNameLabel(name, x, y) {
    if (!countryNameLabel) {
        countryNameLabel = document.createElement('div');
        countryNameLabel.setAttribute('role', 'status');
        countryNameLabel.style.cssText = 'position:fixed;z-index:150;pointer-events:none;' +
            'transform:translate(-50%,-100%);padding:6px 12px;border-radius:999px;white-space:nowrap;' +
            'background:rgba(33,33,33,0.88);color:#fff;font:700 15px Nunito,"Segoe UI",sans-serif;' +
            'box-shadow:0 4px 14px rgba(0,0,0,0.25);transition:opacity 0.25s;opacity:0;';
        document.body.appendChild(countryNameLabel);
    }
    countryNameLabel.textContent = '📍 ' + name;
    // Keep the label on screen near the edges: measure it, then clamp its centre.
    const half = countryNameLabel.offsetWidth / 2;
    const left = Math.min(Math.max(x, half + 8), window.innerWidth - half - 8);
    countryNameLabel.style.left = left + 'px';
    countryNameLabel.style.top = Math.max(y - 14, countryNameLabel.offsetHeight + 8) + 'px';
    countryNameLabel.style.opacity = '1';
    clearTimeout(countryNameLabelTimer);
    countryNameLabelTimer = setTimeout(() => { countryNameLabel.style.opacity = '0'; }, 2000);
}

/** Exact inverse of three-globe's own polar2Cartesian(lat, lng, alt) -> {x, y, z}. */
function cartesianToLatLon({ x, y, z }) {
    const r = Math.sqrt(x * x + y * y + z * z);
    const phi = Math.acos(y / r);
    const theta = Math.atan2(z, x);
    return {
        lat: 90 - phi * 180 / Math.PI,
        lng: 90 - theta * 180 / Math.PI - (theta < -Math.PI / 2 ? 360 : 0)
    };
}

function findCountryAtLatLon(lat, lng) {
    // Try the click's longitude as-is, and shifted a full turn either way, so it still lines
    // up with whichever "copy" an antimeridian-unwrapped ring (see unwrapAntimeridianRings)
    // ended up sitting at.
    for (const lngVariant of [lng, lng + 360, lng - 360]) {
        for (const feature of countriesData.features) {
            const geom = feature.geometry;
            if (!geom) continue;
            if (geom.type === 'Polygon' && pointInPolygonRings(lngVariant, lat, geom.coordinates)) return feature;
            if (geom.type === 'MultiPolygon') {
                for (const poly of geom.coordinates) {
                    if (pointInPolygonRings(lngVariant, lat, poly)) return feature;
                }
            }
        }
    }
    return null;
}

/** rings[0] is the outer boundary, any further rings are holes to subtract - standard GeoJSON. */
function pointInPolygonRings(lon, lat, rings) {
    if (!pointInRing(lon, lat, rings[0])) return false;
    for (let i = 1; i < rings.length; i++) {
        if (pointInRing(lon, lat, rings[i])) return false;
    }
    return true;
}

/** Standard even-odd ray-casting point-in-polygon test. */
function pointInRing(lon, lat, ring) {
    let inside = false;
    for (let i = 0, j = ring.length - 1; i < ring.length; j = i++) {
        const [xi, yi] = ring[i];
        const [xj, yj] = ring[j];
        const intersects = ((yi > lat) !== (yj > lat)) &&
            (lon < (xj - xi) * (lat - yi) / (yj - yi) + xi);
        if (intersects) inside = !inside;
    }
    return inside;
}

/** Registers the callback fired with a DB country name whenever the player clicks the globe. */
export function onCountryClick(callback) {
    countryClickCallback = callback;
}

/** True if this country has already been colored (a guess was already made/revealed on it). */
export function isCountryColored(dbCountryName) {
    if (!dbCountryName) return false;
    const cleanName = dbCountryName.trim();
    const mapName = countryNameMapping[cleanName] || cleanName;
    return guessedCountriesColors[mapName] !== undefined;
}

/** Highlights one country as "selected but not yet confirmed" - pass null to clear it. */
export function setSelectedCountry(dbCountryName) {
    if (!dbCountryName) {
        selectedMapName = null;
    } else {
        const cleanName = dbCountryName.trim();
        selectedMapName = countryNameMapping[cleanName] || cleanName;
    }
    scheduleColorRefresh();
}

export function colorCountry(dbCountryName, hexColor) {
    if (!world || !countriesData) return;

    const cleanName = dbCountryName.trim();
    const mapName = countryNameMapping[cleanName] || cleanName;
    guessedCountriesColors[mapName] = hexColor;

    if (missingPolygonNames.has(mapName)) {
        const coords = tinyCountriesExtras[mapName];
        if (coords) {
            const existing = guessedPoints.find(p => p.name === mapName);
            if (existing) {
                existing.color = hexColor;
            } else {
                guessedPoints.push({ name: mapName, lat: coords.lat, lng: coords.lon, color: hexColor });
            }
            world.pointsData(guessedPoints);
        }
    }

    scheduleColorRefresh();
}

// Re-running the polygon layer's full digest (world.polygonsData(...)) is by
// far the most expensive part of coloring a country - it re-evaluates the
// cap/side/stroke/altitude accessors for every one of the ~350 country
// sub-polygons on the globe, not just the single one that actually changed,
// which is what made every guess feel like it "stuck" for a moment right as
// the color/zoom feedback was supposed to appear. Deferring the refresh to
// the next animation frame (and coalescing any back-to-back colorCountry()
// calls into a single refresh) lets the synchronous guess-handling code that
// runs right after colorCountry() - including the instant camera jump in
// focusOnCountry() - finish and paint first, so the globe's heavier repaint
// no longer blocks the guess from feeling immediate.
let colorRefreshScheduled = false;
function scheduleColorRefresh() {
    if (colorRefreshScheduled) return;
    colorRefreshScheduled = true;
    requestAnimationFrame(() => {
        colorRefreshScheduled = false;
        if (world && countriesData) world.polygonsData(paintedFeatures());
    });
}

function animate() {
    requestAnimationFrame(animate);
    if (controls) controls.update();
    if (renderer && scene && camera) renderer.render(scene, camera);
    if (markers.length) positionMarkers();
}

// ---------- Name labels pinned to places on the globe (Border Hop's start and goal) ----------
// Plain HTML elements laid over the canvas and moved every frame to where their spot projects
// on screen - only a couple of them, so this costs next to nothing - and hidden while their
// spot is on the far side of the globe.
let markers = [];
const markerPoint = new THREE.Vector3();

/** Replaces the labels: [{ text, lat, lng, className }]. Pass [] to remove them. */
export function setMarkers(list) {
    markers.forEach(m => m.el.remove());
    markers = [];
    const canvas = renderer && renderer.domElement;
    if (!canvas || !canvas.parentElement) return;
    (list || []).forEach(item => {
        const el = document.createElement('div');
        el.className = 'globe-marker' + (item.className ? ' ' + item.className : '');
        el.textContent = item.text;
        el.style.position = 'absolute';
        el.style.pointerEvents = 'none';
        el.style.transform = 'translate(-50%, -120%)';
        el.style.zIndex = '2';
        canvas.parentElement.appendChild(el);
        markers.push({ el, lat: item.lat, lng: item.lng });
    });
    if (markers.length) positionMarkers();
}

function positionMarkers() {
    if (!world || !camera || !renderer) return;
    const canvas = renderer.domElement;
    const camDir = camera.position.clone().normalize();
    markers.forEach(m => {
        const c = world.getCoords(m.lat, m.lng, 0.02);
        markerPoint.set(c.x, c.y, c.z);
        const facing = markerPoint.clone().normalize().dot(camDir);
        if (facing < 0.2) { m.el.style.display = 'none'; return; }
        markerPoint.project(camera);
        m.el.style.display = '';
        m.el.style.left = (canvas.offsetLeft + (markerPoint.x + 1) / 2 * canvas.clientWidth) + 'px';
        m.el.style.top = (canvas.offsetTop + (1 - markerPoint.y) / 2 * canvas.clientHeight) + 'px';
    });
}

/** Turns the globe to face a point from a chosen distance (altitude in globe radii, e.g. 1.6). */
export function showPoint(lat, lng, altitude = 1.6) {
    if (!world || !camera) return;
    const { x, y, z } = world.getCoords(lat, lng, altitude);
    camera.position.set(x, y, z);
    camera.lookAt(0, 0, 0);
    if (controls) controls.update();
}

export function resetGlobeColors() {
    guessedCountriesColors = {};
    guessedPoints = [];
    selectedMapName = null;
    if (world) {
        world.pointsData(guessedPoints);
        if (countriesData) world.polygonsData(paintedFeatures());
    }
}

export function focusOnCountry(lat, lon) {
    if (!world || !camera) return;

    // getCoords(lat, lng, altitude) returns the point on the globe's surface
    // scaled out by (1 + altitude) globe-radii — reused directly as a close-up
    // camera position so tiny countries fill much more of the screen.
    const { x, y, z } = world.getCoords(lat, lon, 0.9);
    camera.position.set(x, y, z);
    camera.lookAt(0, 0, 0);
    if (controls) controls.update();
}

/** Puts the camera back at its starting distance/angle - used when a new game starts in place. */
export function resetCamera() {
    if (!camera) return;
    camera.position.set(0, 0, startDistance(renderer && renderer.domElement));
    camera.lookAt(0, 0, 0);
    if (controls) controls.update();
}
