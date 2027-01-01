// The header's account menu is a <details>: it opens and closes by itself. This also closes it on Escape
// and on a click anywhere else.
(() => {
    const menu = document.querySelector('details.account');
    if (!menu) return;
    document.addEventListener('click', event => {
        if (!menu.contains(event.target)) menu.open = false;
    });
    document.addEventListener('keydown', event => {
        if (event.key !== 'Escape' || !menu.open) return;
        menu.open = false;
        menu.querySelector('summary').focus();
    });
})();
