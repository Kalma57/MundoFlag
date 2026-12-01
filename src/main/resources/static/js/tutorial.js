// MundoFlag tutorial engine, shared by every game's tutorial.
// Dims the page, leaves a lit window around one element and shows a short bubble next to it.
// A step either waits for Next, or for something the player does in the game: the game's
// tutorial script calls tour.signal('guess') and the step moves on by itself.
(function () {
    const KEY = 'mundoflag.tutorial.';

    function el(tag, className) {
        const node = document.createElement(tag);
        node.className = className;
        return node;
    }

    function Tour(steps, options) {
        this.steps = steps;
        this.options = options || {};
        this.index = -1;
        this.active = false;
    }

    Tour.prototype.start = function () {
        this.blocker = el('div', 'tut-blocker');   // stops clicks on the game during "read" steps
        this.spot = el('div', 'tut-spot');         // the lit window; its huge shadow dims the rest
        this.bubble = el('div', 'tut-bubble');
        this.bubble.setAttribute('role', 'dialog');
        this.bubble.innerHTML =
            '<div class="tut-progress"></div>' +
            '<h3 class="tut-title"></h3>' +
            '<p class="tut-text"></p>' +
            '<div class="tut-actions">' +
            '<button type="button" class="tut-skip">Skip tutorial</button>' +
            '<button type="button" class="tut-next">Next</button>' +
            '</div>';
        document.body.append(this.blocker, this.spot, this.bubble);
        this.bubble.querySelector('.tut-next').addEventListener('click', () => this.show(this.index + 1));
        this.bubble.querySelector('.tut-skip').addEventListener('click', () => {
            this.end();
            if (this.options.onSkip) this.options.onSkip();
        });

        this.active = true;
        this.show(0);
        const self = this;
        (function follow() {                       // keep the window on its element as the page moves
            if (!self.active) return;
            self.place();
            requestAnimationFrame(follow);
        })();
    };

    Tour.prototype.target = function () {
        const t = this.steps[this.index].target;
        if (!t) return null;
        return typeof t === 'function' ? t() : document.querySelector(t);
    };

    Tour.prototype.show = function (i) {
        if (i >= this.steps.length) {
            this.end();
            if (this.options.onFinish) this.options.onFinish();
            return;
        }
        this.index = i;
        const step = this.steps[i];
        if (step.onEnter) step.onEnter();

        this.bubble.querySelector('.tut-progress').textContent = (i + 1) + ' / ' + this.steps.length;
        this.bubble.querySelector('.tut-title').textContent = step.title || '';
        this.bubble.querySelector('.tut-text').innerHTML = step.text;
        // A step that waits for something in the game has no buttons at all: no Next (the action
        // moves it on), and no Skip - the player's finger is aimed at the game right next to the
        // bubble, where a missed tap must not end the tutorial. Skip is back on the next step.
        this.bubble.querySelector('.tut-actions').hidden = !!step.waitFor;
        const next = this.bubble.querySelector('.tut-next');
        next.textContent = step.nextLabel || 'Next';
        // While the step waits for the player, let clicks reach the game
        this.blocker.style.pointerEvents = step.waitFor ? 'none' : 'auto';

        const target = this.target();
        if (target) target.scrollIntoView({ block: 'center', behavior: 'smooth' });
        this.bubble.classList.remove('tut-pop');
        void this.bubble.offsetWidth;              // restart the pop-in animation
        this.bubble.classList.add('tut-pop');
        this.place();
    };

    /** Is the current step waiting for this action? */
    Tour.prototype.waiting = function (name) {
        return this.active && this.steps[this.index].waitFor === name;
    };

    /** The game reports an action; a step waiting for it moves on. */
    Tour.prototype.signal = function (name) {
        if (this.waiting(name)) this.show(this.index + 1);
    };

    /** A short "not that one" message in the bubble (the step stays the same). */
    Tour.prototype.nudge = function (html) {
        this.bubble.querySelector('.tut-text').innerHTML = html;
        this.bubble.classList.remove('tut-shake');
        void this.bubble.offsetWidth;
        this.bubble.classList.add('tut-shake');
    };

    Tour.prototype.place = function () {
        const view = window.visualViewport;        // smaller while the phone keyboard is open
        const vw = view ? view.width : window.innerWidth;
        const vh = view ? view.height : window.innerHeight;
        const pad = 8, gap = 12, margin = 12;
        const b = this.bubble.getBoundingClientRect();
        const target = this.target();

        if (!target) {                             // no element: dim everything, bubble in the middle
            Object.assign(this.spot.style, { left: '50%', top: '50%', width: '0px', height: '0px' });
            this.bubble.style.left = Math.max(margin, (vw - b.width) / 2) + 'px';
            this.bubble.style.top = Math.max(margin, (vh - b.height) / 2) + 'px';
            return;
        }
        const r = target.getBoundingClientRect();
        Object.assign(this.spot.style, {
            left: (r.left - pad) + 'px', top: (r.top - pad) + 'px',
            width: (r.width + pad * 2) + 'px', height: (r.height + pad * 2) + 'px'
        });
        // Below the element if it fits, else above it, else at the bottom of the screen
        let top = r.bottom + pad + gap;
        if (top + b.height > vh - margin) top = r.top - pad - gap - b.height;
        if (top < margin) top = vh - b.height - margin;
        let left = r.left + r.width / 2 - b.width / 2;
        left = Math.min(Math.max(margin, left), vw - b.width - margin);
        this.bubble.style.left = left + 'px';
        this.bubble.style.top = top + 'px';
    };

    Tour.prototype.end = function () {
        this.active = false;
        [this.blocker, this.spot, this.bubble].forEach(function (node) { if (node) node.remove(); });
    };

    window.MundoTutorial = {
        isDone: function (id) {
            try { return localStorage.getItem(KEY + id) === 'done'; } catch (e) { return true; }
        },
        markDone: function (id) {
            try { localStorage.setItem(KEY + id, 'done'); } catch (e) { /* storage blocked */ }
        },
        /**
         * steps: [{ target: '.selector' | () => element | null (null = bubble in the middle),
         *           title, text (HTML), waitFor: 'guess' (optional), nextLabel (optional),
         *           onEnter: () => {} (optional) }]
         * options: { onSkip, onFinish }
         */
        tour: function (steps, options) { return new Tour(steps, options); }
    };
})();
