// The filters of the entry list: applied as they change, without loading the page again. The list, the count and
// the links that carry the filters (every data-part block) are swapped; the boxes being typed in are left alone.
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
        request?.abort();
        request = new AbortController();
        try {
            const response = await fetch(url, {signal: request.signal, headers: {'Accept': 'text/html'}});
            const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
            const parts = doc.querySelectorAll('[data-part]');
            if (!response.ok || !parts.length) throw new Error('HTTP ' + response.status);
            for (const part of parts) {
                document.querySelector(`[data-part="${part.dataset.part}"]`)?.replaceWith(part);
            }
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
})();
