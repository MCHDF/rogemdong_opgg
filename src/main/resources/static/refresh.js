// The header's refresh button: reloads the records shown on this page without reloading the page.
// It fetches the same address again and swaps in the new <main>, block by block, so the scroll position stays and
// the boss pattern viewer (an iframe) and the page's own scripts are left as they are.
(() => {
    const button = document.getElementById('refresh');
    const status = document.getElementById('refresh-status');
    if (!button) return;
    const label = button.querySelector('.refresh-label');
    let busy = false;
    let settle;

    /** Whether a block is one to keep as it is: an iframe (reloading it would reset it) or a script. */
    const keep = node => node.nodeType === 1 && (node.matches('iframe, script') || node.querySelector('iframe'));

    function swap(oldMain, newMain) {
        const before = [...oldMain.childNodes];
        const after = [...newMain.childNodes];
        const sameShape = before.length === after.length
            && before.every((node, i) => node.nodeType === after[i].nodeType && node.nodeName === after[i].nodeName);
        if (!sameShape || !before.some(keep)) {
            oldMain.replaceChildren(...after);
            return;
        }
        before.forEach((node, i) => {
            if (!keep(node)) node.replaceWith(after[i]);
        });
    }

    function show(state, text, title) {
        button.classList.remove('busy', 'done', 'failed');
        if (state) button.classList.add(state);
        label.textContent = text;
        button.title = title;
        clearTimeout(settle);
        if (state === 'done' || state === 'failed') {
            settle = setTimeout(() => show(null, '새로고침', '페이지는 그대로 두고 기록만 새로 불러와요'), 2400);
        }
    }

    button.addEventListener('click', async () => {
        if (busy) return;
        busy = true;
        show('busy', '불러오는 중', '기록을 불러오는 중이에요');
        const started = performance.now();
        try {
            // 503 is the "records can't be read" notice: shown like any other page.
            const response = await fetch(location.href, {cache: 'no-store', headers: {'Accept': 'text/html'}});
            if (!response.ok && response.status !== 503) throw new Error('HTTP ' + response.status);
            const doc = new DOMParser().parseFromString(await response.text(), 'text/html');
            const fresh = doc.querySelector('main');
            const main = document.querySelector('main');
            if (!fresh || !main) throw new Error('no <main>');
            // A short spin even when the server is quick, so the click is seen to have done something.
            const wait = 350 - (performance.now() - started);
            if (wait > 0) await new Promise(resolve => setTimeout(resolve, wait));
            swap(main, fresh);
            document.title = doc.title;
            const time = new Date().toLocaleTimeString('ko-KR', {hour: '2-digit', minute: '2-digit', second: '2-digit'});
            show('done', '갱신됨', time + '에 기록을 새로 불러왔어요');
            status.textContent = '기록을 새로 불러왔어요.';
        } catch (e) {
            show('failed', '실패', '기록을 불러오지 못했어요. 잠시 뒤에 다시 눌러 주세요.');
            status.textContent = '기록을 불러오지 못했어요.';
        } finally {
            busy = false;
        }
    });
})();
