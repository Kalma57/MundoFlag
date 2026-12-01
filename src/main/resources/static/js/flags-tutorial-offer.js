// Flags lobby: a short tutorial link inside the EASY and HARD cards, and - the first time one of
// them is pressed on this device - an offer to take that mode's tutorial first.
// Remembered on the device only (no account needed).
(function () {
    const MODES = [
        { card: '.mode-card.easy', mode: 'EASY', key: 'flags-easy', link: '❓ How EASY works' },
        { card: '.mode-card.hard', mode: 'HARD', key: 'flags-hard', link: '❓ How HARD works' },
    ];
    const PREFIX = 'mundoflag.tutorial.';      // same keys as MundoTutorial.markDone(...)
    const seen = function (key) {
        try { return localStorage.getItem(PREFIX + key) === 'done'; } catch (e) { return true; }  // no storage: don't nag
    };
    const markSeen = function (key) {
        try { localStorage.setItem(PREFIX + key, 'done'); } catch (e) { /* storage blocked */ }
    };
    const tutorialUrl = function (mode) { return '/Flags/tutorial?mode=' + mode; };

    // One offer box, filled in for whichever mode was pressed
    const offer = document.createElement('div');
    offer.className = 'tut-offer';
    offer.hidden = true;
    offer.innerHTML =
        '<div class="tut-offer-box" role="dialog" aria-labelledby="tutOfferTitle">' +
        '<h2 id="tutOfferTitle"></h2>' +
        '<p>A 1-minute tutorial shows you how the hints work.</p>' +
        '<a class="tut-offer-yes">Show me how</a>' +
        '<a class="tut-offer-no">Skip, just play</a>' +
        '</div>';
    document.body.appendChild(offer);
    const title = offer.querySelector('h2');
    const yes = offer.querySelector('.tut-offer-yes');
    const no = offer.querySelector('.tut-offer-no');
    let offeredKey = null;

    no.addEventListener('click', function () { if (offeredKey) markSeen(offeredKey); });
    offer.addEventListener('click', function (e) { if (e.target === offer) offer.hidden = true; });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') offer.hidden = true; });

    MODES.forEach(function (m) {
        const card = document.querySelector(m.card);
        if (!card) return;

        // The link sits inside the card (a link can't contain another link, so it is a
        // button-like span that opens the tutorial instead of the game)
        const link = document.createElement('span');
        link.className = 'mode-howto';
        link.setAttribute('role', 'link');
        link.tabIndex = 0;
        link.textContent = m.link;
        const open = function (e) {
            e.preventDefault();
            e.stopPropagation();
            window.location.href = tutorialUrl(m.mode);
        };
        link.addEventListener('click', open);
        link.addEventListener('keydown', function (e) { if (e.key === 'Enter' || e.key === ' ') open(e); });
        card.appendChild(link);

        card.addEventListener('click', function (e) {
            if (seen(m.key)) return;
            e.preventDefault();
            offeredKey = m.key;
            title.textContent = 'First time playing ' + m.mode + '?';
            yes.href = tutorialUrl(m.mode);
            no.href = card.getAttribute('href');
            offer.hidden = false;
        });
    });
})();
