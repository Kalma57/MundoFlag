// Capital Locations 1v1 / Blitz screens: a short list under the globe of this round's guesses,
// each with its colour and its distance from the answer, closest first - the same feedback the
// REGULAR mode gives, which these screens only showed as a colour on the globe.
//
// The page calls RoundGuesses.add(name, colorHex, distanceKm) after each guess, and
// RoundGuesses.clear() when a new round (or a new capital) starts.
(function () {
    const style = document.createElement('style');
    style.textContent =
        '.round-guesses{max-width:560px;margin:12px auto 0;display:flex;flex-wrap:wrap;gap:8px;justify-content:center;}' +
        '.round-guesses:empty{display:none;}' +
        '.round-guess{display:flex;align-items:center;gap:8px;padding:6px 12px;border-radius:999px;' +
        'background:rgba(255,255,255,.9);box-shadow:0 4px 12px rgba(0,0,0,.08);font-weight:700;font-size:15px;color:#2b2b3a;}' +
        '.round-guess .dot{width:14px;height:14px;border-radius:50%;border:1px solid rgba(0,0,0,.15);flex:none;}' +
        '.round-guess .km{font-weight:800;color:#6b4fbf;white-space:nowrap;}';
    document.head.appendChild(style);

    const list = document.createElement('div');
    list.className = 'round-guesses';
    list.setAttribute('aria-label', 'Your guesses this round');
    const globe = document.querySelector('.globe-wrap') || document.getElementById('globeContainer');
    if (globe) globe.after(list);

    let guesses = [];

    function render() {
        list.innerHTML = '';
        guesses.slice().sort(function (a, b) { return a.distance - b.distance; }).forEach(function (g) {
            const chip = document.createElement('div');
            chip.className = 'round-guess';
            const dot = document.createElement('span');
            dot.className = 'dot';
            dot.style.background = g.color || '#ccc';
            const name = document.createElement('span');
            name.textContent = g.name;
            const km = document.createElement('span');
            km.className = 'km';
            km.textContent = g.distance > 0 ? Math.round(g.distance).toLocaleString() + ' km' : '✓';
            chip.append(dot, name, km);
            list.appendChild(chip);
        });
    }

    window.RoundGuesses = {
        add: function (name, color, distance) {
            if (!name || guesses.some(function (g) { return g.name === name; })) return;
            guesses.push({ name: name, color: color, distance: Number(distance) || 0 });
            render();
        },
        clear: function () {
            guesses = [];
            render();
        }
    };
})();
