// Game lobbies: a tutorial button under the cards that have a tutorial.
//
// Each lobby says which cards get one, before loading this file:
//   window.TUTORIAL_OFFERS = [{ card: '<selector>', link: 'How EASY works ❓',
//                               url: '/Flags/tutorial?mode=EASY' }, ...]
(function () {
    const MODES = window.TUTORIAL_OFFERS || [];
    if (!MODES.length) return;

    /** A grid slot that holds one card and, for the cards with a tutorial, its button under it. */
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
