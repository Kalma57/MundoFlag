// Capital Locations (REGULAR) tutorial (loaded only during a tutorial round - see
// CapitalGlobeTutorialFragments.html).
//
// Round 1: the capital is Paris; its country (France) is shown and painted blue. The player spins
// the globe, then clicks and confirms set guesses - Brazil, Egypt, Spain (a neighbour), France -
// with the globe turned to each one, walking through the colours, the distance list and the
// neighbour message. Round 2: a real game with a capital that is harder to place, with a
// "Warmer" / "Colder" tag on every guess (compared with the guess before it).
//
// The game page knows nothing about the tutorial: it only announces what happens
// (capitalglobe:ready, :select, :before-guess, :guess, :win, :end) and this script listens.
(function () {
    const cfg = window.CAPITAL_GLOBE_TUTORIAL || {};
    const round = Number(cfg.round || 0);
    if (!round || !window.MundoTutorial) return;

    const T = window.MundoTutorial;
    const ID = 'capital-globe-regular';
    const BLUE = '#3B82F6';                    // the answer in round 1
    const list = document.getElementById('guessesContainer');
    const places = {};                         // round 1: set guess name -> { lat, lon }
    (cfg.guesses || []).forEach(function (p) { places[p.name] = p; });
    const game = function () { return window.CapitalGlobeGame; };

    // ---------------- Changes to the page (only in the tutorial) ----------------

    if (round === 1) {
        // The answer, shown under the question
        const box = document.createElement('div');
        box.className = 'tutorial-target globe-target';
        box.id = 'tutorialTarget';
        const label = document.createElement('div');
        label.className = 'guess-label';
        label.textContent = 'The answer (shown only in this tutorial)';
        const row = document.createElement('div');
        row.className = 'globe-target-row';
        const img = document.createElement('img');
        img.src = cfg.targetFlag;
        img.alt = '';
        const name = document.createElement('span');
        name.textContent = cfg.targetName;
        row.append(img, name);
        box.append(label, row);
        document.querySelector('.prompt-card').after(box);

        // No giving up in the demo round
        const giveUp = document.getElementById('btn-give-up');
        if (giveUp) giveUp.hidden = true;
    }

    // ---------------- Round 2: Warmer / Colder ----------------

    const tags = {};                           // country name -> 'warmer' | 'colder'
    let lastDistance = null;
    let lastName = null;

    /** The list is rebuilt on every guess, so the tags are put back each time it changes. */
    function applyTags() {
        list.querySelectorAll('.guess-row').forEach(function (row) {
            const nameEl = row.querySelector('.guess-name');
            const tag = nameEl && tags[nameEl.textContent];
            if (!tag || row.querySelector('.hotcold')) return;
            const span = document.createElement('span');
            span.className = 'hotcold ' + tag;
            span.textContent = tag === 'warmer' ? '🔥 Warmer' : '❄️ Colder';
            row.querySelector('.guess-right').prepend(span);
        });
    }
    if (round === 2) new MutationObserver(applyTags).observe(list, { childList: true });

    function latestRow() {
        return Array.from(list.querySelectorAll('.guess-row')).find(function (row) {
            const n = row.querySelector('.guess-name');
            return n && n.textContent === lastName;
        }) || null;
    }

    // ---------------- The steps ----------------

    let expected = null;                       // round 1: the country the current step wants
    /** Round 1: wants this country next, and turns the globe so it is right in front. */
    const expect = function (name) {
        return function () {
            expected = name;
            const p = places[name];
            if (p && game()) game().focusOnCountry(p.lat, p.lon);
        };
    };

    const round1 = [
        { target: '.prompt-card', title: 'The question',
          text: 'You get a <b>capital city</b>. Find the <b>country</b> it belongs to on the globe.' },
        { target: '#tutorialTarget', title: 'The answer',
          text: 'Paris is the capital of <b>France</b>. In a real game you work it out yourself - here we show it, and paint it <b>blue</b> on the globe.' },
        { target: '#globeContainer', title: 'Spin the globe',
          text: '<b>Drag the globe</b> to spin it (pinch or scroll to zoom). Try it now!',
          waitFor: 'drag' },
        { target: '#globeContainer', title: 'Pick a country',
          text: 'You answer by <b>clicking a country</b> on the globe. Let\'s start far away - we turned the globe to <b>Brazil</b>. Click it.',
          onEnter: expect('Brazil'), waitFor: 'select' },
        { target: '#guessBtn', title: 'Confirm',
          text: 'Brazil is selected (purple). Press <b>Confirm Guess</b> to send it.', waitFor: 'guess' },
        { target: '#globeContainer', title: 'Colours = distance',
          text: 'Brazil is painted <b>yellow</b>: very far from the answer (8,625 km). The colour always tells how far you are.' },
        { target: '#guessesContainer', title: 'Your guesses',
          text: 'Here you see each guess with its <b>distance in km</b>. The closest guess is always on top.' },
        { target: '#globeContainer', title: 'Get closer',
          text: 'Now click <b>Egypt</b> (we turned the globe to it) and press <b>Confirm Guess</b>.',
          onEnter: expect('Egypt'), waitFor: 'guess' },
        { target: '#globeContainer', title: 'Warmer colours = closer',
          text: '<b>Orange</b> - closer (3,312 km). The warmer the colour, the closer you are.' },
        { target: '#globeContainer', title: 'Even closer',
          text: 'Click <b>Spain</b> and press <b>Confirm Guess</b>.',
          onEnter: expect('Spain'), waitFor: 'guess' },
        { target: '#globeContainer', title: 'A neighbour!',
          text: '<b>Dark red</b> and a message = a <b>neighbour</b>: it shares a border with the answer.' },
        { target: '#globeContainer', title: 'You know it now',
          text: 'Click <b>France</b> and press <b>Confirm Guess</b>.',
          onEnter: function () {
              // Take the blue off first: the game treats a painted country as "already guessed",
              // and a click on it only shows its name instead of picking it
              if (game()) game().colorCountry(cfg.targetName, undefined);
              expect('France')();
          },
          waitFor: 'guess' },
        { target: '#globeContainer', title: 'You got it! 🎉',
          text: '<b>Green</b> = correct. The fewer guesses, the better. In round 2 the capital is harder - follow the colours to find it.',
          nextLabel: 'Round 2 →' },
    ];

    const round2 = [
        { target: '.prompt-card', title: 'Round 2 - your turn!',
          text: 'Not sure where this capital is? That\'s fine - <b>the colours will lead you there</b>.' },
        { target: '#globeContainer', title: 'First guess',
          text: 'Click any country you think could be close, then press <b>Confirm Guess</b>.', waitFor: 'guess' },
        { target: '#globeContainer', title: 'One more',
          text: 'Use the colour to choose where to try next - click a country and press <b>Confirm Guess</b>.', waitFor: 'guess' },
        { target: latestRow, title: 'Warmer or colder?',
          text: '<b>🔥 Warmer</b> = closer than your last guess, <b>❄️ Colder</b> = farther. Keep heading where it gets warmer! You\'ll see these tags <b>only in the tutorial</b>.' },
        { target: '#guessSection', title: 'Keep going',
          text: 'Keep following the colours until you find it. <b>Give Up</b> shows the answer. Good luck!',
          nextLabel: 'Got it' },
    ];

    const tour = T.tour(round === 1 ? round1 : round2, {
        onSkip: function () {
            T.markDone(ID);
            if (round === 1) window.location.href = '/Capital/globe/start';
        },
        onFinish: function () {
            if (round === 1) window.location.href = '/Capital/globe/tutorial?round=2';
        },
    });

    if (round === 2) T.markDone(ID);           // reaching round 2 = the basics were seen

    // ---------------- Listening to the game ----------------

    // Round 1: only the country the step asks for can be picked, and only when a step asks
    document.addEventListener('capitalglobe:select', function (e) {
        if (round !== 1) return;
        if (!tour.waiting('select') && !tour.waiting('guess')) { e.preventDefault(); return; }
        if (expected && e.detail.name !== expected) {
            e.preventDefault();
            tour.nudge('That\'s ' + e.detail.name + '. For this demo, please click <b>' + expected +
                '</b> - the globe is turned to it.');
            expect(expected)();
            return;
        }
        tour.signal('select');
    });

    // Round 1: a guess can only be sent when a step asks for it
    document.addEventListener('capitalglobe:before-guess', function (e) {
        if (round !== 1) return;
        if (!tour.waiting('guess') || (expected && e.detail.name !== expected)) e.preventDefault();
    });

    document.addEventListener('capitalglobe:guess', function (e) {
        const r = e.detail;
        const name = r && r.guessedCountry && r.guessedCountry.name;
        if (round === 2 && name && !(name in tags) && !r.isCorrect) {
            if (lastDistance !== null && r.distance !== lastDistance) {
                tags[name] = r.distance < lastDistance ? 'warmer' : 'colder';
            }
            lastDistance = r.distance;
            lastName = name;
            applyTags();
        }
        tour.signal('guess');
    });

    // Round 1: no win screen - the last step's "Round 2 ->" goes on
    document.addEventListener('capitalglobe:win', function (e) {
        if (round === 1) e.preventDefault();
    });

    // Round 2 over: say so, and make "Play Again" start a normal game
    document.addEventListener('capitalglobe:end', function () {
        if (round !== 2 || document.querySelector('.tutorial-done-line')) return;
        const line = document.createElement('p');
        line.className = 'tutorial-done-line';
        line.textContent = '🎓 Tutorial complete - you\'re ready!';
        const buttons = document.querySelector('.end-screen-buttons');
        if (buttons) buttons.before(line);
        const again = document.getElementById('btn-play-again');
        if (again) again.textContent = 'Play for real';
    });
    document.addEventListener('click', function (e) {
        if (round === 2 && e.target.closest && e.target.closest('#btn-play-again')) {
            e.preventDefault();
            e.stopImmediatePropagation();
            window.location.href = '/Capital/globe/start';
        }
    }, true);

    // Spinning the globe (round 1): a real drag on the globe, not just a click
    let down = null;
    const canvas = document.getElementById('globeCanvas');
    if (canvas) {
        canvas.addEventListener('pointerdown', function (e) { down = { x: e.clientX, y: e.clientY }; });
        window.addEventListener('pointerup', function () { down = null; });
        canvas.addEventListener('pointermove', function (e) {
            if (!down) return;
            if (Math.hypot(e.clientX - down.x, e.clientY - down.y) > 30) {
                down = null;
                tour.signal('drag');
            }
        });
    }

    // ---------------- Start once the globe is ready ----------------

    let started = false;
    function begin() {
        if (started) return;
        started = true;
        if (round === 1 && game() && cfg.targetName) {
            game().colorCountry(cfg.targetName, BLUE);
            if (cfg.targetLat != null) game().focusOnCountry(cfg.targetLat, cfg.targetLon);
        }
        tour.start();
    }
    document.addEventListener('capitalglobe:ready', begin);
    if (game() && game().ready) begin();
})();
