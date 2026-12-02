// Globe CLASSIC tutorial (loaded only during a tutorial round - see GlobeTutorialFragments.html).
//
// Round 1: the secret country (Germany) is shown and painted blue, the player spins the globe,
// then set guesses (Brazil, Spain, France, Germany) walk through the colours, the distance list
// and the neighbour message. Round 2: a real game against a big, well-known country, with a
// "Warmer" / "Colder" tag on every guess (compared with the guess before it).
//
// The game page knows nothing about the tutorial: it only announces what happens
// (globe:ready, globe:before-guess, globe:guess, globe:win, globe:end) and this script listens.
(function () {
    const cfg = window.GLOBE_TUTORIAL || {};
    const round = Number(cfg.round || 0);
    if (!round || !window.MundoTutorial) return;

    const T = window.MundoTutorial;
    const ID = 'globe-classic';
    const BLUE = '#3B82F6';                    // the secret country in round 1
    const input = document.getElementById('countryInput');
    const list = document.getElementById('guessesContainer');

    // ---------------- Changes to the page (only in the tutorial) ----------------

    if (round === 1) {
        // The secret country, shown above the game
        const box = document.createElement('div');
        box.className = 'tutorial-target globe-target';
        box.id = 'tutorialTarget';
        const label = document.createElement('div');
        label.className = 'guess-label';
        label.textContent = 'The secret country (shown only in this tutorial)';
        const row = document.createElement('div');
        row.className = 'globe-target-row';
        const img = document.createElement('img');
        img.src = cfg.targetFlag;
        img.alt = '';
        const name = document.createElement('span');
        name.textContent = cfg.targetName;
        row.append(img, name);
        box.append(label, row);
        document.querySelector('h1').after(box);

        // No hints or giving up in the demo round
        ['btn-hint', 'btn-give-up'].forEach(function (id) {
            const b = document.getElementById(id);
            if (b) b.hidden = true;
        });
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

    function rowOf(name) {
        return Array.from(list.querySelectorAll('.guess-row')).find(function (row) {
            const n = row.querySelector('.guess-name');
            return n && n.textContent === name;
        }) || null;
    }

    // ---------------- The steps ----------------

    let expected = null;                       // the guess round 1 wants next
    const expect = function (name) {
        return function () { expected = name; input.value = name; };
    };
    const latestRow = function () { return rowOf(lastName); };

    const round1 = [
        { target: '#tutorialTarget', title: 'The goal',
          text: 'Find the secret country. In a real game it\'s <b>hidden</b> - here we show it, and paint it <b>blue</b> on the globe, so you can see how the hints work.' },
        { target: '#globeContainer', title: 'Spin the globe',
          text: '<b>Drag the globe</b> to spin it (pinch or scroll to zoom). Try it now!',
          waitFor: 'drag' },
        { target: '#countryInput', title: 'Make a guess',
          text: 'You guess by <b>typing a country</b> here - not by tapping the globe. Let\'s start far away: <b>Brazil</b>, it\'s already filled in.',
          onEnter: expect('Brazil') },
        { target: '#guessBtn', title: 'Press Guess',
          text: 'Press <b>Guess</b> to try Brazil.', waitFor: 'guess' },
        { target: '#globeContainer', title: 'Colours = distance',
          text: 'Brazil is painted on the globe. Its colour tells how far it is from the secret country: <b>light yellow = very, very far</b>.' },
        { target: '#guessesContainer', title: 'Your guesses',
          text: 'Here you see each guess with its <b>distance in km</b>. The closest guess is always on top.' },
        { target: '.guess-controls', title: 'Get closer',
          text: 'Let\'s move towards Europe: <b>Spain</b>. Press <b>Guess</b>.',
          onEnter: expect('Spain'), waitFor: 'guess' },
        { target: '#globeContainer', title: 'Warmer colours = closer',
          text: '<b>Orange</b> - much closer (1,615 km). The warmer the colour, the closer you are.' },
        { target: '.guess-controls', title: 'Even closer',
          text: '<b>France</b> is right next to the secret country - press <b>Guess</b>.',
          onEnter: expect('France'), waitFor: 'guess' },
        { target: '#globeContainer', title: 'A neighbour!',
          text: '<b>Dark red</b> and a message = a <b>neighbour</b>: it shares a border with the secret country.' },
        { target: '.guess-controls', title: 'You know it now',
          text: 'Now you know it: <b>Germany</b>. Press <b>Guess</b>.',
          onEnter: expect('Germany'), waitFor: 'guess' },
        { target: '#globeContainer', title: 'You got it! 🎉',
          text: '<b>Green</b> = correct. The fewer guesses, the better. Now it\'s your turn: in round 2 the country is hidden.',
          nextLabel: 'Round 2 →' },
    ];

    const round2 = [
        { target: null, title: 'Round 2 - your turn!',
          text: 'Now the country is hidden, just like in a real game. Don\'t worry - it\'s a <b>big country</b> everyone knows.' },
        { target: '.guess-controls', title: 'First guess',
          text: 'Guess any country you like and press <b>Guess</b>.', waitFor: 'guess' },
        { target: '.guess-controls', title: 'One more',
          text: 'Use the colour to choose your next guess, and press <b>Guess</b> again.', waitFor: 'guess' },
        { target: latestRow, title: 'Warmer or colder?',
          text: '<b>🔥 Warmer</b> = closer than your last guess, <b>❄️ Colder</b> = farther. Keep heading where it gets warmer! You\'ll see these tags <b>only in the tutorial</b>.' },
        { target: '#guessSection', title: 'Keep going',
          text: 'Stuck? <b>💡 Hint</b> reveals a letter of the name - but if every letter gets revealed, you lose. <b>Give Up</b> shows the answer. Good luck!',
          nextLabel: 'Got it' },
    ];

    const tour = T.tour(round === 1 ? round1 : round2, {
        onSkip: function () {
            T.markDone(ID);
            if (round === 1) window.location.href = '/Globe/start';
        },
        onFinish: function () {
            if (round === 1) window.location.href = '/Globe/tutorial?round=2';
        },
    });

    if (round === 2) T.markDone(ID);           // reaching round 2 = the basics were seen

    // ---------------- Listening to the game ----------------

    // Round 1 only accepts the set guess, and only when a step asks for it
    document.addEventListener('globe:before-guess', function (e) {
        if (round !== 1) return;
        if (!tour.waiting('guess')) { e.preventDefault(); return; }
        if (expected && e.detail.name.toLowerCase() !== expected.toLowerCase()) {
            e.preventDefault();
            tour.nudge('For this demo, please guess <b>' + expected + '</b>.');
            input.value = expected;
        }
    });

    document.addEventListener('globe:guess', function (e) {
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
    document.addEventListener('globe:win', function (e) {
        if (round === 1) e.preventDefault();
    });

    // Round 2 over: say so, and make "Play Again" start a normal game
    document.addEventListener('globe:end', function () {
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
            window.location.href = '/Globe/start';
        }
    }, true);

    // Spinning the globe (round 1): a real drag on the globe, not just a tap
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
        if (round === 1 && window.GlobeGame && cfg.targetName) {
            window.GlobeGame.colorCountry(cfg.targetName, BLUE);
            if (cfg.targetLat != null) window.GlobeGame.focusOnCountry(cfg.targetLat, cfg.targetLon);
        }
        tour.start();
    }
    document.addEventListener('globe:ready', begin);
    if (window.GlobeGame && window.GlobeGame.ready) begin();
})();
