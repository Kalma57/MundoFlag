// Game lobbies: a tutorial button under the cards that have a tutorial, and - the first time one
// of those cards is pressed on this device - an offer to take its tutorial first.
// Remembered on the device only (no account needed).
//
// Each lobby says which cards get one, before loading this file:
//   window.TUTORIAL_OFFERS = [{ card: '<selector>', mode: 'EASY', key: 'flags-easy',
//                               link: 'How EASY works ❓', url: '/Flags/tutorial?mode=EASY' }, ...]
(function () {
    const MODES = window.TUTORIAL_OFFERS || [];
    if (!MODES.length) return;
    const PREFIX = 'mundoflag.tutorial.';      // same keys as MundoTutorial.markDone(...)
    const seen = function (key) {
        try { return localStorage.getItem(PREFIX + key) === 'done'; } catch (e) { return true; }  // no storage: don't nag
    };
    const markSeen = function (key) {
        try { localStorage.setItem(PREFIX + key, 'done'); } catch (e) { /* storage blocked */ }
    };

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

    /** A grid slot that holds one card and, for EASY / HARD, its tutorial button under it. */
    function slotFor() {
        const slot = document.createElement('div');
        slot.className = 'mode-slot';
        return slot;
    }

    MODES.forEach(function (m) {
        const card = document.querySelector(m.card);
        if (!card) return;

        // A separate button under the card (a slot holds the card and its button, so the grid
        // keeps one item per mode)
        const slot = slotFor();
        card.parentNode.insertBefore(slot, card);
        slot.appendChild(card);
        const link = document.createElement('a');
        link.className = 'mode-howto';
        link.href = m.url;
        link.textContent = m.link;
        slot.appendChild(link);

        card.addEventListener('click', function (e) {
            if (seen(m.key)) return;
            e.preventDefault();
            offeredKey = m.key;
            title.textContent = 'First time playing ' + m.mode + '?';
            yes.href = m.url;
            no.href = card.getAttribute('href');
            offer.hidden = false;
        });
    });

    // The other cards get an invisible button of the same size, so every card in a row stays
    // the same height (on phones, where cards are stacked, it takes no room)
    document.querySelectorAll('.modes-grid > .mode-card').forEach(function (card) {
        const slot = slotFor();
        card.parentNode.insertBefore(slot, card);
        slot.appendChild(card);
        const spacer = document.createElement('span');
        spacer.className = 'mode-howto mode-howto-spacer';
        spacer.setAttribute('aria-hidden', 'true');
        spacer.textContent = '-';
        slot.appendChild(spacer);
    });
})();
