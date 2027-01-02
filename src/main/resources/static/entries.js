// The filters of the entry list: applied as they change, without loading the page again. The list, the count and
// the links that carry the filters (every data-part block) are swapped; the boxes being typed in are left alone.
// For an admin, also the ticks and the removal of the ticked entries.
// Listeners sit on the document because the refresh button replaces the contents of <main>.
(() => {
    const TYPING_MS = 250;
    let timer;
    let request;

    async function apply(form) {
        clearTimeout(timer);
        const params = new URLSearchParams();
        for (const [key, value] of new FormData(form)) {
            if (value.trim()) params.set(key, value.trim());
        }
        const query = params.toString();
        const url = form.getAttribute('action') + (query ? '?' + query : '');
        await load(url);
    }

    /** Shows the list at another address of this page, or the same one again. */
    async function load(url) {
        request?.abort();
        request = new AbortController();
        try {
            const response = await fetch(url, {signal: request.signal, cache: 'no-store', headers: {'Accept': 'text/html'}});
            const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
            const parts = doc.querySelectorAll('[data-part]');
            if (!response.ok || !parts.length) throw new Error('HTTP ' + response.status);
            for (const part of parts) {
                document.querySelector(`[data-part="${part.dataset.part}"]`)?.replaceWith(part);
            }
            count();
            history.replaceState(null, '', url);
        } catch (e) {
            if (e.name !== 'AbortError') location.assign(url); // Let the page itself say what is wrong.
        }
    }

    const formOf = event => event.target.closest?.('#entry-filters');

    document.addEventListener('input', event => {
        const form = formOf(event);
        if (!form || event.target.name !== 'name') return;
        clearTimeout(timer);
        timer = setTimeout(() => apply(form), TYPING_MS);
    });
    document.addEventListener('change', event => {
        const form = formOf(event);
        if (form && event.target.matches('select')) apply(form);
    });
    document.addEventListener('submit', event => {
        const form = formOf(event);
        if (!form) return;
        event.preventDefault();
        apply(form);
    });
    document.addEventListener('click', event => {
        const form = formOf(event);
        const link = form && event.target.closest('a');
        // A click meant for a new tab or window goes the ordinary way.
        if (!link || event.button || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
        event.preventDefault();
        if (link.matches('.name-clear')) {
            form.elements.name.value = '';
            form.elements.name.focus();
        } else {
            const part = link.closest('[data-part]').dataset.part; // Named after the parameter it sets.
            form.elements[part].value = new URL(link.href).searchParams.get(part) ?? '';
        }
        apply(form);
    });

    /* ---- an admin's ticks ---- */

    const ticks = () => document.getElementById('entry-ticks');
    const boxes = () => [...ticks().querySelectorAll('.tick input')];
    const ticked = () => boxes().filter(box => box.checked);

    /** Brings the bar under the list in line with the ticks. */
    function count() {
        if (!ticks()) return;
        const n = ticked().length;
        const all = ticks().querySelector('.tick-all input');
        all.checked = n > 0 && n === boxes().length;
        all.indeterminate = n > 0 && !all.checked;
        const label = ticks().querySelector('.tick-count');
        label.textContent = n ? n + '판 선택' : label.dataset.rest;
        ticks().querySelector('[data-ask]').disabled = n === 0;
    }

    function ask() {
        const dialog = ticks().querySelector('dialog');
        const chosen = ticked();
        dialog.querySelector('h2').textContent = chosen.length + '판을 제거할까요?';
        dialog.querySelector('ul').replaceChildren(...chosen.map(box => {
            const row = box.closest('.tick-row');
            const item = document.createElement('li');
            const names = [...row.querySelectorAll('.party-names span')].map(name => name.textContent).join(', ');
            item.append(row.querySelector('.depth').cloneNode(true), names, row.querySelector('.at').cloneNode(true));
            return item;
        }));
        dialog.querySelector('.remove-error').hidden = true;
        dialog.showModal();
    }

    async function remove() {
        const dialog = ticks().querySelector('dialog');
        const buttons = dialog.querySelectorAll('button');
        const error = dialog.querySelector('.remove-error');
        buttons.forEach(button => button.disabled = true);
        error.hidden = true;
        try {
            const response = await fetch('/entries/remove', {
                method: 'POST', body: new URLSearchParams(ticked().map(box => ['id', box.value])),
            });
            if (!response.ok) throw response.status;
            const done = await response.text() + '판을 제거했어요';
            dialog.close();
            await load(location.href);
            const label = ticks()?.querySelector('.tick-count');
            if (label) label.textContent = done;
            document.getElementById('refresh-status').textContent = done; // Read out by screen readers.
        } catch (status) {
            error.textContent = status === 403 ? '관리자로 확인되지 않았어요. 다시 로그인해 주세요.'
                : '제거하지 못했어요. 잠시 뒤에 다시 시도해 주세요.';
            error.hidden = false;
        } finally {
            buttons.forEach(button => button.disabled = false);
        }
    }

    document.addEventListener('change', event => {
        if (!ticks()?.contains(event.target)) return;
        if (event.target.closest('.tick-all')) boxes().forEach(box => box.checked = event.target.checked);
        count();
    });
    document.addEventListener('click', event => {
        const button = ticks()?.contains(event.target) && event.target.closest('button');
        if (!button) return;
        if ('ask' in button.dataset) ask();
        else if ('cancel' in button.dataset) button.closest('dialog').close();
        else if ('remove' in button.dataset) remove();
    });
    count();
})();
