// Flags tutorials, EASY and HARD (loaded only during a tutorial round - see FlagsTutorialFragments.html).
//
// Round 1: the secret flag (France) is shown, and three set guesses (Italy, Romania, France)
// show how the hints work. Round 2: a real game against a well-known flag, with an extra picture
// on every guess (drawn by the server):
//   EASY - a third picture, "what's new": the areas this guess revealed for the first time;
//   HARD - a coloured outline around each matching area of the guessed flag.
//
// The game page knows nothing about the tutorial: it only announces what happens
// (flags:before-guess, flags:guess, flags:win) and this script listens.
(function () {
    const cfg = window.FLAGS_TUTORIAL || {};
    const round = Number(cfg.round || 0);
    const mode = cfg.mode === 'HARD' ? 'HARD' : 'EASY';
    if (!round || !window.MundoTutorial || !window.FlagsGame) return;

    const T = window.MundoTutorial;
    const ID = mode === 'HARD' ? 'flags-hard' : 'flags-easy';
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

    /** Puts img in a frame with a transparent picture laid exactly on top of it. */
    function overlay(img, base64) {
        const frame = document.createElement('div');
        frame.className = 'flag-frame';
        img.replaceWith(frame);
        frame.appendChild(img);
        const top = document.createElement('img');
        top.className = 'overlap';
        top.alt = '';
        top.src = 'data:image/png;base64,' + base64;
        frame.appendChild(top);
    }

    /** Round 2: adds the extra picture of guess number n to its row. */
    async function addPicture(row, n) {
        try {
            const res = await fetch('/Flags/tutorial/picture?gameId=' + encodeURIComponent(gameId) + '&guess=' + n);
            const data = await res.json();
            if (!data.ok || !row) return;

            if (mode === 'HARD') {
                // Outlines on the guessed flag only (HARD results don't build up, so the green
                // there already shows the same areas)
                const guessed = row.querySelector('.guessed-flag img:not(.overlap)');
                if (guessed) overlay(guessed, data.image);
                return;
            }

            // EASY: a third box, "what's new", built on a copy of this guess's result
            const result = row.querySelector('.result-flag img');
            if (!result || row.querySelector('.new-flag')) return;
            const box = document.createElement('div');
            box.className = 'flag new-flag';
            const label = document.createElement('div');
            label.className = 'guess-label';
            label.textContent = data.newPercent > 0 ? 'new: +' + data.newPercent + '%' : 'nothing new';
            const img = document.createElement('img');
            img.alt = 'What this guess revealed';
            img.src = result.src;
            box.append(label, img);
            row.appendChild(box);
            row.classList.add('has-new');
            overlay(img, data.image);
        } catch (e) { /* no picture this time - the game itself still works */ }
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

    const goal = { target: '#tutorialTarget', title: 'The goal',
        text: 'Find the country this flag belongs to. In a real game it\'s <b>hidden</b> - here we show it so you can see how the hints work.' };
    const typeHere = { target: '.guess-form input[name="countryName"]', title: 'Make a guess',
        text: 'You type a country here - a list pops up as you type. Let\'s start with <b>Italy</b>, it\'s already filled in.',
        onEnter: expect('Italy') };
    const pressGuess = { target: '.guess-btn', title: 'Press GUESS',
        text: 'Press <b>GUESS</b> to try Italy.', waitFor: 'guess' };
    const yourGuess = { target: lastRow('.guessed-flag'), title: 'Your guess',
        text: 'On the left: the flag you guessed - Italy.' };
    const youGotIt = { target: lastRow(), title: 'You got it! 🎉',
        text: 'A correct guess wins the round - the fewer guesses, the better. Now it\'s your turn: in round 2 the flag is hidden.',
        nextLabel: 'Round 2 →' };

    const easyRound1 = [
        goal, typeHere, pressGuess, yourGuess,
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
        youGotIt,
    ];

    const hardRound1 = [
        goal, typeHere, pressGuess, yourGuess,
        { target: lastRow('.result-flag'), title: 'The result',
          text: '<b>Green</b> = your flag matches the secret flag there. <b>Black</b> = it doesn\'t. In HARD the secret flag\'s colours are never shown.' },
        { target: '.guess-form', title: 'Use the hint',
          text: 'The middle and right matched, the left didn\'t. <b>Romania</b> has the same red on the right and a different left - press <b>GUESS</b>.',
          onEnter: expect('Romania'), waitFor: 'guess' },
        { target: lastRow('.result-flag'), title: 'Each guess stands alone',
          text: 'Now the left and right are green. In HARD nothing carries over - <b>compare your guesses</b> to put the clues together.' },
        { target: '.guess-form', title: 'Put it together',
          text: 'Italy\'s white middle matched, Romania\'s blue left matched, both reds matched: blue, white, red - <b>France</b>!',
          onEnter: expect('France'), waitFor: 'guess' },
        youGotIt,
    ];

    const yourTurn = { target: null, title: 'Round 2 - your turn!',
        text: 'Now the flag is hidden, just like in a real game. Don\'t worry - it\'s a well-known one.' };
    const firstGuess = { target: '.guess-form', title: 'First guess',
        text: 'Guess any country you like and press <b>GUESS</b>.', waitFor: 'guess' };
    const keepGoing = { target: lastRow('.result-flag'), title: 'Keep going',
        text: 'Use the hints to choose your next guess. Stuck? <b>GIVE UP</b> shows the answer. Good luck!',
        nextLabel: 'Got it' };

    const easyRound2 = [
        yourTurn, firstGuess,
        { target: lastRow('.new-flag'), title: 'What\'s new',
          text: 'This extra picture shows only what <b>this guess revealed for the first time</b> (striped). Everything else is faded. You\'ll see it <b>only in the tutorial</b>.' },
        keepGoing,
    ];

    const hardRound2 = [
        yourTurn, firstGuess,
        { target: lastRow('.guessed-flag'), title: 'Coloured outlines',
          text: 'Every area of your flag that matched gets a <b>coloured outline</b>, so you can see exactly which parts of it were right. No outline = nothing matched. The outlines are <b>only in the tutorial</b>.' },
        keepGoing,
    ];

    const steps = round === 1
        ? (mode === 'HARD' ? hardRound1 : easyRound1)
        : (mode === 'HARD' ? hardRound2 : easyRound2);

    const tour = T.tour(steps, {
        onSkip: function () {
            T.markDone(ID);
            if (round === 1) window.location.href = '/Flags/start?difficulty=' + mode;
        },
        onFinish: function () {
            // Round 1 ends with "Round 2 ->": close this game and open round 2 in its place
            if (round === 1) window.FlagsGame.finish('/Flags/tutorial?round=2&mode=' + mode);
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

    document.addEventListener('flags:guess', async function () {
        // Round 2: wait for the extra picture, so the next step can point at it
        if (round === 2) await addPicture(list.lastElementChild, list.children.length);
        tour.signal('guess');
    });

    // Round 1: don't jump to the end page - the last step's "Round 2 ->" finishes the game
    document.addEventListener('flags:win', function (e) {
        if (round === 1) e.preventDefault();
    });

    // Round 2 page refreshed: put the pictures back on the guesses already there
    if (round === 2) {
        Array.from(list.children).forEach(function (row, i) { addPicture(row, i + 1); });
    }

    tour.start();
})();
