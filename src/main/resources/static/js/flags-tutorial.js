// Flags EASY tutorial (loaded only during a tutorial round - see FlagsTutorialFragments.html).
//
// Round 1: the secret flag (France) is shown, and three set guesses (Italy, Romania, France)
// show how the hints build up. Round 2: a real game against a well-known flag, with a coloured
// outline around every matching area of each guess (drawn by the server).
//
// The game page knows nothing about the tutorial: it only announces what happens
// (flags:before-guess, flags:guess, flags:win) and this script listens.
(function () {
    const cfg = window.FLAGS_TUTORIAL || {};
    const round = Number(cfg.round || 0);
    if (!round || !window.MundoTutorial || !window.FlagsGame) return;

    const T = window.MundoTutorial;
    const ID = 'flags-easy';
    const form = document.querySelector('.guess-form');
    const input = form.querySelector('input[name="countryName"]');
    const gameId = form.querySelector('input[name="gameId"]').value;
    const list = document.getElementById('guesses');

    // ---------------- Changes to the page (only in the tutorial) ----------------

    if (round === 1) {
        // The secret flag, shown above the game
        const box = document.createElement('div');
        box.className = 'tutorial-target';
        box.id = 'tutorialTarget';
        const label = document.createElement('div');
        label.className = 'guess-label';
        label.textContent = 'The secret flag (shown only in this tutorial)';
        const img = document.createElement('img');
        img.src = cfg.targetFlag;
        img.alt = 'Secret flag';
        box.append(label, img);
        document.querySelector('h1').after(box);

        // No giving up in the demo round
        const giveUp = document.querySelector('form[action="/Flags/giveup"]');
        if (giveUp) giveUp.hidden = true;
    }

    /** Round 2: lays guess number n's outline picture over its flag and over its result. */
    async function addOutlines(row, n) {
        try {
            const res = await fetch('/Flags/tutorial/outlines?gameId=' + encodeURIComponent(gameId) + '&guess=' + n);
            const data = await res.json();
            if (!data.ok) return;
            row.querySelectorAll('.flag img:not(.overlap)').forEach(function (img) {
                const frame = document.createElement('div');
                frame.className = 'flag-frame';
                img.replaceWith(frame);
                frame.appendChild(img);
                const overlay = document.createElement('img');
                overlay.className = 'overlap';
                overlay.alt = '';
                overlay.src = 'data:image/png;base64,' + data.image;
                frame.appendChild(overlay);
            });
        } catch (e) { /* no outlines this time - the game itself still works */ }
    }

    // ---------------- The steps ----------------

    const lastRow = function (part) {
        return function () {
            return document.querySelector(('#guesses .guess-row:last-child ' + (part || '')).trim());
        };
    };

    let expected = null;                       // the guess round 1 wants next
    const expect = function (name) {
        return function () { expected = name; input.value = name; };
    };

    const round1 = [
        { target: '#tutorialTarget', title: 'The goal',
          text: 'Find the country this flag belongs to. In a real game it\'s <b>hidden</b> - here we show it so you can see how the hints work.' },
        { target: '.guess-form input[name="countryName"]', title: 'Make a guess',
          text: 'You type a country here - a list pops up as you type. Let\'s start with <b>Italy</b>, it\'s already filled in.',
          onEnter: expect('Italy') },
        { target: '.guess-btn', title: 'Press GUESS',
          text: 'Press <b>GUESS</b> to try Italy.', waitFor: 'guess' },
        { target: lastRow('.guessed-flag'), title: 'Your guess',
          text: 'On the left: the flag you guessed - Italy.' },
        { target: lastRow('.result-flag'), title: 'The result',
          text: 'On the right: the secret flag, but <b>only where your flag matched it</b>. Italy\'s white and red are in the same places, so they show. <b>Black</b> = not found yet.' },
        { target: '.guess-form', title: 'Use the hint',
          text: 'Only the left part is still black. <b>Romania</b> has blue on the left - press <b>GUESS</b> to try it.',
          onEnter: expect('Romania'), waitFor: 'guess' },
        { target: lastRow('.result-flag'), title: 'It adds up',
          text: 'The blue part appeared! Revealed parts <b>stay revealed</b> from guess to guess, so the picture keeps building up.' },
        { target: '.guess-form', title: 'You know it now',
          text: 'Blue, white, red - that\'s <b>France</b>. Press <b>GUESS</b>.',
          onEnter: expect('France'), waitFor: 'guess' },
        { target: lastRow(), title: 'You got it! 🎉',
          text: 'A correct guess wins the round - the fewer guesses, the better. Now it\'s your turn: in round 2 the flag is hidden.',
          nextLabel: 'Round 2 →' },
    ];

    const round2 = [
        { target: null, title: 'Round 2 - your turn!',
          text: 'Now the flag is hidden, just like in a real game. Don\'t worry - it\'s a well-known one.' },
        { target: '.guess-form', title: 'First guess',
          text: 'Guess any country you like and press <b>GUESS</b>.', waitFor: 'guess' },
        { target: lastRow(), title: 'Coloured outlines',
          text: 'Every area where your flag matched gets its own <b>coloured outline</b> - the same colour on your flag and on the result, so you can see exactly which part was right.' },
        { target: lastRow('.result-flag'), title: 'Keep going',
          text: 'Use what\'s revealed to choose your next guess. Stuck? <b>GIVE UP</b> shows the answer. Good luck!',
          nextLabel: 'Got it' },
    ];

    const tour = T.tour(round === 1 ? round1 : round2, {
        onSkip: function () {
            T.markDone(ID);
            if (round === 1) window.location.href = '/Flags/start?difficulty=EASY';
        },
        onFinish: function () {
            // Round 1 ends with "Round 2 ->": close this game and open round 2 in its place
            if (round === 1) window.FlagsGame.finish('/Flags/tutorial?round=2');
        },
    });

    if (round === 2) T.markDone(ID);           // reaching round 2 = the basics were seen

    // ---------------- Listening to the game ----------------

    // Round 1 only accepts the set guess, and only when a step asks for it
    document.addEventListener('flags:before-guess', function (e) {
        if (round !== 1) return;
        if (!tour.waiting('guess')) { e.preventDefault(); return; }
        if (expected && e.detail.name.toLowerCase() !== expected.toLowerCase()) {
            e.preventDefault();
            tour.nudge('For this demo, please guess <b>' + expected + '</b>.');
            input.value = expected;
        }
    });

    document.addEventListener('flags:guess', function () {
        if (round === 2) addOutlines(list.lastElementChild, list.children.length);
        tour.signal('guess');
    });

    // Round 1: don't jump to the end page - the last step's "Round 2 ->" finishes the game
    document.addEventListener('flags:win', function (e) {
        if (round === 1) e.preventDefault();
    });

    // Round 2 page refreshed: put the outlines back on the guesses already there
    if (round === 2) {
        Array.from(list.children).forEach(function (row, i) { addOutlines(row, i + 1); });
    }

    tour.start();
})();
