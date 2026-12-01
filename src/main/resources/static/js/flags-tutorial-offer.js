// Flags lobby: a "How to play" link, and - the first time EASY is pressed on this device - an
// offer to take the tutorial first. Remembered on the device only (no account needed).
(function () {
    const KEY = 'mundoflag.tutorial.flags-easy';   // same key as MundoTutorial.markDone('flags-easy')
    const seen = function () {
        try { return localStorage.getItem(KEY) === 'done'; } catch (e) { return true; }  // no storage: don't nag
    };
    const markSeen = function () {
        try { localStorage.setItem(KEY, 'done'); } catch (e) { /* storage blocked */ }
    };

    const grid = document.querySelector('.modes-grid');
    const easy = document.querySelector('.mode-card.easy');
    if (!grid || !easy) return;

    const link = document.createElement('a');
    link.className = 'how-to-play';
    link.href = '/Flags/tutorial';
    link.textContent = '❓ New here? How to play';
    grid.after(link);

    const offer = document.createElement('div');
    offer.className = 'tut-offer';
    offer.hidden = true;
    offer.innerHTML =
        '<div class="tut-offer-box" role="dialog" aria-labelledby="tutOfferTitle">' +
        '<h2 id="tutOfferTitle">First time playing?</h2>' +
        '<p>A 1-minute tutorial shows you how the hints work.</p>' +
        '<a class="tut-offer-yes" href="/Flags/tutorial">Show me how</a>' +
        '<a class="tut-offer-no" href="/Flags/start?difficulty=EASY">Skip, just play</a>' +
        '</div>';
    document.body.appendChild(offer);

    easy.addEventListener('click', function (e) {
        if (seen()) return;
        e.preventDefault();
        offer.hidden = false;
    });
    offer.querySelector('.tut-offer-no').addEventListener('click', markSeen);
    offer.addEventListener('click', function (e) { if (e.target === offer) offer.hidden = true; });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') offer.hidden = true; });
})();
