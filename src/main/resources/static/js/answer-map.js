// "SEE ON MAP" for the Globe matches: folds a result window (round over / match over) into a small
// bar at the bottom of the screen, and shows the answer on the globe - centered, green and named.
import { colorCountry, focusOnCountry, setMarkers } from '/js/globe.js?v=2066';

export function showAnswerOnMap(overlay, answer) {
    if (!answer || typeof answer.lat !== 'number' || typeof answer.lon !== 'number') return;
    const panel = overlay.querySelector('.overlay-panel');
    let title = panel.querySelector('.peek-title');
    if (!title) {
        title = document.createElement('div');
        title.className = 'peek-title';
        panel.prepend(title);
        const back = document.createElement('button');
        back.type = 'button';
        back.className = 'overlay-btn secondary peek-back';
        back.textContent = '◀ RESULT';
        back.addEventListener('click', () => overlay.classList.remove('map-peek'));
        panel.querySelector('.overlay-actions').prepend(back);
    }
    title.textContent = '📍 ' + answer.name;
    colorCountry(answer.name, '#25C267');
    // the pin matters for tiny islands, whose own shape is too small to see even when colored
    setMarkers([
        { text: '', lat: answer.lat, lng: answer.lon, className: 'answer-pin' },
        { text: answer.name, lat: answer.lat, lng: answer.lon, className: 'answer' }
    ]);
    focusOnCountry(answer.lat, answer.lon);
    overlay.classList.add('map-peek');
    document.getElementById('globeContainer').scrollIntoView({ behavior: 'smooth', block: 'center' });
}

/** Back to a normal game: called when the next round or a new match starts. */
export function clearAnswerFromMap(...overlays) {
    const wasOnMap = overlays.some(o => o.classList.contains('map-peek'));
    overlays.forEach(o => o.classList.remove('map-peek'));
    // the page was scrolled down to the globe - bring the guess box back
    if (wasOnMap) window.scrollTo({ top: 0, behavior: 'smooth' });
    setMarkers([]);
}
