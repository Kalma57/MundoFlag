// Game setup pages. Shows one line of explanation under each row of choices (for the picked one);
// on phones each row of choices is a drop-down instead (the look is all in setup.css). Remembers the player's choices per game (Flags / Globe / Capital) for the next time.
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

    const el = (tag, className, parent) => {
        const e = document.createElement(tag);
        e.className = className;
        if (parent) parent.append(e);
        return e;
    };
    const textOf = e => e ? e.textContent.trim() : '';

    const pickers = [...document.querySelectorAll('.setup .options-grid, .setup .modes-grid')].map(grid => {
        const section = grid.closest('.section, .difficulty-block');

        const note = el('p', 'option-note');
        note.setAttribute('aria-live', 'polite');
        grid.after(note);

        // phones: the row that opens the list
        const button = el('button', 'pick-btn');
        button.type = 'button';
        button.setAttribute('aria-expanded', 'false');
        el('span', 'pick-name', button).textContent = textOf(section.querySelector('.section-title'));
        const value = el('span', 'pick-value', button);
        const desc = el('span', 'pick-desc', button);
        el('span', 'pick-arrow', button);
        grid.before(button);

        const picker = {
            section, grid, button,
            show() {
                const picked = grid.querySelector('input:checked');
                if (!picked) return;
                const card = picked.parentElement;
                const about = textOf(card.querySelector('.option-desc, .match-type-desc'));
                note.textContent = about;
                value.textContent = textOf(card.querySelector('.option-icon, .match-type-icon')) + ' '
                    + textOf(card.querySelector('.option-title, .match-type-title'));
                desc.textContent = about;
                button.style.setProperty('--accent',
                    getComputedStyle(card.querySelector('label')).getPropertyValue('--accent'));
            },
            toggle(open) {
                section.classList.toggle('open', open);
                section.classList.remove('up');
                button.setAttribute('aria-expanded', String(open));
                if (!open) return;
                // opens to the side with room for it: under the row, or above it
                const row = button.getBoundingClientRect();
                const under = innerHeight - row.bottom - 14, above = row.top - 14;
                const up = grid.scrollHeight > under && above > under;
                section.classList.toggle('up', up);
                grid.style.setProperty('--room', Math.max(up ? above : under, 160) + 'px');
            }
        };
        button.addEventListener('click', () => {
            const open = !section.classList.contains('open');
            pickers.forEach(p => p.toggle(p === picker && open));
        });
        grid.addEventListener('click', e => {
            if (!section.classList.contains('open') || !e.target.closest('label')) return;
            // after the browser has moved the choice to the tapped option
            setTimeout(() => { picker.toggle(false); button.focus({ preventScroll: true }); }, 0);
        });
        return picker;
    });

    const closeAll = () => pickers.forEach(p => p.toggle(false));
    document.addEventListener('click', e => { if (!e.target.closest('.open')) closeAll(); });
    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeAll(); });
    // SPEED / PRECISION and rounds / Blitz explain each other: an explanation with data-blitz reads
    // differently while a Blitz is picked, and one with data-precision while PRECISION is
    const explained = [...document.querySelectorAll('[data-blitz], [data-precision]')].map(e => ({ e, usual: textOf(e) }));
    const picked = name => (document.querySelector('input[name="' + name + '"]:checked') || {}).value || '';
    const refresh = () => {
        const blitz = picked('matchType').startsWith('BLITZ'), precision = picked('rule') === 'PRECISION';
        for (const { e, usual } of explained) {
            e.textContent = (blitz && e.dataset.blitz) || (precision && e.dataset.precision) || usual;
        }
        pickers.forEach(p => p.show());
    };
    document.addEventListener('change', refresh);
    refresh();

    // saved when a game is actually started
    document.addEventListener('submit', e => {
        for (const radio of radios) {
            if (radio.checked && radio.form === e.target) {
                try { localStorage.setItem(key(radio.name), radio.value); } catch (err) { /* ignore */ }
            }
        }
    });
})();
