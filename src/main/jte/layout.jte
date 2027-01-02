@import gg.jte.Content
@import moe.mchdf.web.Assets
@import moe.mchdf.web.Model.Viewer
@param Viewer viewer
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
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/pretendard@1.3.9/dist/web/variable/pretendardvariable-dynamic-subset.css">
    <link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/galmuri@2.40.3/dist/galmuri.css">
    <link rel="stylesheet" href="${Assets.url("/style.css")}">
    <script src="${Assets.url("/refresh.js")}" defer></script>
    @if(viewer.account() != null)<script src="${Assets.url("/account.js")}" defer></script>@endif
</head>
<body>
<header class="top">
    <div class="wrap top-inner">
        <a class="brand" href="/">
            <svg class="brand-mark" viewBox="0 0 8 8" aria-hidden="true" shape-rendering="crispEdges">
                <rect x="0" y="0" width="8" height="2" fill="#5fae4e"/><rect x="0" y="2" width="8" height="1" fill="#7a5537"/>
                <rect x="0" y="3" width="6" height="2" fill="#6fd08c"/><rect x="0" y="5" width="4" height="2" fill="#4fc3e8"/>
                <rect x="0" y="7" width="2" height="1" fill="#ff5f7e"/>
            </svg>
            <span>로겜동 <b>던전 전적</b></span>
        </a>
        <nav class="nav">
            <a href="/" class="${"home".equals(nav) ? "on" : ""}">홈</a>
            <a href="/entries" class="${"entries".equals(nav) ? "on" : ""}">전적</a>
            <a href="/rankings" class="${"rankings".equals(nav) ? "on" : ""}">랭킹</a>
            <a href="/bosses" class="${"bosses".equals(nav) ? "on" : ""}">보스</a>
            <a href="/powers" class="${"powers".equals(nav) ? "on" : ""}">파워업</a>
            <a href="/players" class="${"players".equals(nav) ? "on" : ""}">플레이어</a>
        </nav>
        <div class="tools">
            <button type="button" class="refresh" id="refresh" title="페이지는 그대로 두고 기록만 새로 불러와요">
                <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M20 12a8 8 0 1 1-2.34-5.66M20 4v5h-5" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                <span class="refresh-label">새로고침</span>
            </button>
            <form class="search" action="/players" method="get">
                <input type="search" name="q" placeholder="플레이어 검색" aria-label="플레이어 검색">
            </form>
        </div>
        @if(viewer.canLogin())@template.tag.account(viewer = viewer)@endif
        <p class="sr-only" id="refresh-status" aria-live="polite"></p>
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
