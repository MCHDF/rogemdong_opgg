@import gg.jte.Content
@param String title
@param String nav
@param Content content
<!doctype html>
<html lang="ko">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${title} · 로겜동 던전 전적</title>
    <meta property="og:title" content="${title} · 로겜동 던전 전적">
    <meta property="og:description" content="로겜동 서버 던전의 판 기록, 랭킹, 보스 기록">
    <link rel="preconnect" href="https://cdn.jsdelivr.net">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/variable/pretendardvariable-dynamic-subset.min.css">
    <link rel="stylesheet" href="/style.css">
</head>
<body>
<header class="top">
    <div class="wrap top-inner">
        <a class="brand" href="/">
            <span class="brand-mark" aria-hidden="true"></span>
            <span>로겜동 <b>던전 전적</b></span>
        </a>
        <nav class="nav">
            <a href="/" class="${"home".equals(nav) ? "on" : ""}">홈</a>
            <a href="/rankings" class="${"rankings".equals(nav) ? "on" : ""}">랭킹</a>
            <a href="/bosses" class="${"bosses".equals(nav) ? "on" : ""}">보스</a>
            <a href="/players" class="${"players".equals(nav) ? "on" : ""}">플레이어</a>
        </nav>
        <form class="search" action="/players" method="get">
            <input type="search" name="q" placeholder="플레이어 검색" aria-label="플레이어 검색">
        </form>
    </div>
</header>
<main class="wrap">
    ${content}
</main>
<footer class="wrap foot">
    로겜동 MCUtil 던전 기록 · 시각은 한국 시간 기준
</footer>
</body>
</html>
