// Game setup pages. Shows one line of explanation under each row of choices (for the picked one),
// and remembers the player's choices per game (Flags / Globe / Capital) for the next time.
(function () {
    'use strict';

    const game = location.pathname.split('/')[1];
    const key = name => 'setup:' + game + ':' + name;
    const inUrl = new URLSearchParams(location.search);
    const radios = [...document.querySelectorAll('.option-card input[type="radio"], .match-type-card input[type="radio"]')];

    // A choice written in the link wins over the remembered one. A remembered choice this page
    // doesn't offer is skipped, so the page's own default stays.
    for (const radio of radios) {
        if (inUrl.has(radio.name)) continue;
        try {
            if (localStorage.getItem(key(radio.name)) === radio.value) radio.checked = true;
        } catch (e) { /* storage blocked - defaults are fine */ }
    }

    document.querySelectorAll('.setup .options-grid, .setup .modes-grid').forEach(grid => {
        const note = document.createElement('p');
        note.className = 'option-note';
        note.setAttribute('aria-live', 'polite');
        grid.after(note);
        const show = () => {
            const picked = grid.querySelector('input:checked');
            const desc = picked && picked.parentElement.querySelector('.option-desc, .match-type-desc');
            note.textContent = desc ? desc.textContent.trim() : '';
        };
        grid.addEventListener('change', show);
        show();
    });

    // lets the page's own listeners (e.g. Blitz greys out SPEED / PRECISION) see the restored choices
    radios.filter(r => r.checked).forEach(r => r.dispatchEvent(new Event('change', { bubbles: true })));

    // saved when a game is actually started
    document.addEventListener('submit', e => {
        for (const radio of radios) {
            if (radio.checked && radio.form === e.target) {
                try { localStorage.setItem(key(radio.name), radio.value); } catch (err) { /* ignore */ }
            }
        }
    });
})();
