/**
 * VirtualBank 4-digit PIN keypad terminal controller.
 * The PIN lives only in this closure while the user is typing.
 */
function mountPinPad(root, options) {
    const opts = options || {};
    const onFull = typeof opts.onFull === 'function' ? opts.onFull : null;
    const onSubmit = typeof opts.onSubmit === 'function' ? opts.onSubmit : null;
    let buffer = '';

    function digits() {
        return buffer;
    }

    function clear() {
        buffer = '';
        paint();
    }

    function wipe() {
        buffer = '';
        paint();
    }

    function push(d) {
        if (buffer.length >= 4) return;
        if (!/^\d$/.test(d)) return;
        buffer += d;
        paint();
        if (buffer.length === 4 && onFull) onFull(buffer);
    }

    function back() {
        buffer = buffer.slice(0, -1);
        paint();
    }

    function paint() {
        const dots = root.querySelectorAll('[data-pin-dot]');
        dots.forEach((el, i) => {
            el.classList.toggle('is-on', i < buffer.length);
        });
        const goButtons = root.querySelectorAll('[data-pin-go], [data-pin-key="go"]');
        goButtons.forEach((go) => {
            go.disabled = buffer.length !== 4;
        });
        const row = root.querySelector('[data-pin-dots]');
        if (row) row.classList.remove('is-err', 'is-ok');
        const msg = document.getElementById('pin-msg');
        if (msg && buffer.length > 0) {
            msg.textContent = '';
            msg.className = 'pin-msg';
        }
    }

    root.querySelectorAll('[data-pin-key]').forEach((btn) => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-pin-key');
            if (key === 'back') back();
            else if (key === 'clear') clear();
            else if (key === 'go') {
                if (buffer.length === 4 && onSubmit) onSubmit(buffer);
            } else push(key);
        });
    });

    const goBtn = root.querySelector('[data-pin-go]');
    if (goBtn) {
        goBtn.addEventListener('click', () => {
            if (buffer.length === 4 && onSubmit) onSubmit(buffer);
        });
    }

    function onKey(e) {
        if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA')) return;
        if (e.key >= '0' && e.key <= '9') {
            e.preventDefault();
            push(e.key);
        } else if (e.key === 'Backspace') {
            e.preventDefault();
            back();
        } else if (e.key === 'Escape' || e.key === 'c' || e.key === 'C') {
            e.preventDefault();
            clear();
        } else if (e.key === 'Enter' && buffer.length === 4 && onSubmit) {
            e.preventDefault();
            onSubmit(buffer);
        }
    }
    document.addEventListener('keydown', onKey);

    paint();

    return {
        digits,
        clear,
        wipe,
        markError() {
            const row = root.querySelector('[data-pin-dots]');
            if (row) {
                row.classList.add('is-err', 'pin-shake');
                setTimeout(() => row.classList.remove('pin-shake'), 360);
            }
            wipe();
        },
        markOk() {
            const row = root.querySelector('[data-pin-dots]');
            if (row) row.classList.add('is-ok');
        },
        destroy() {
            document.removeEventListener('keydown', onKey);
            wipe();
        }
    };
}

function pinDotsHtml() {
    return `
        <div class="pin-dots-wrapper">
            <div class="pin-dots" data-pin-dots aria-hidden="true">
                <span class="pin-dot" data-pin-dot></span>
                <span class="pin-dot" data-pin-dot></span>
                <span class="pin-dot" data-pin-dot></span>
                <span class="pin-dot" data-pin-dot></span>
            </div>
            <div class="pin-req-text">4 digits required</div>
        </div>`;
}

function pinPadHtml(withCheck) {
    const bottomRow = withCheck
        ? `<button type="button" class="pin-key is-fn" data-pin-key="back" aria-label="Backspace">⌫</button>
           <button type="button" class="pin-key" data-pin-key="0">0</button>
           <button type="button" class="pin-key is-go" data-pin-key="go" aria-label="Confirm">✓</button>`
        : `<button type="button" class="pin-key is-fn is-clear" data-pin-key="clear" aria-label="Clear">C</button>
           <button type="button" class="pin-key" data-pin-key="0">0</button>
           <button type="button" class="pin-key is-fn" data-pin-key="back" aria-label="Backspace">⌫</button>`;
    return `
        <div class="pin-pad" role="group" aria-label="PIN numeric keypad">
            <button type="button" class="pin-key" data-pin-key="1">1</button>
            <button type="button" class="pin-key" data-pin-key="2">2</button>
            <button type="button" class="pin-key" data-pin-key="3">3</button>
            <button type="button" class="pin-key" data-pin-key="4">4</button>
            <button type="button" class="pin-key" data-pin-key="5">5</button>
            <button type="button" class="pin-key" data-pin-key="6">6</button>
            <button type="button" class="pin-key" data-pin-key="7">7</button>
            <button type="button" class="pin-key" data-pin-key="8">8</button>
            <button type="button" class="pin-key" data-pin-key="9">9</button>
            ${bottomRow}
        </div>`;
}

function isFourDigitPin(value) {
    return /^\d{4}$/.test(String(value || ''));
}
