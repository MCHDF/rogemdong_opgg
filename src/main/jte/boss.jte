@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param BossDetail d
!{var s = d.stat(); var b = s.boss();}
@template.layout(viewer = viewer, title = b.name(), nav = "bosses", content = @`
    <header class="boss-head">
        <div>
            <p class="crumbs"><a href="/bosses">보스 도감</a> · <span class="zone-tag z-${b.zone().css}">${b.zone().label} ${b.zone().bossRange()}</span></p>
            <h1 class="page-title boss-title z-${b.zone().css}">${b.name()}</h1>
        </div>
        <a class="back-btn" href="/bosses">← 목록으로</a>
    </header>

    <dl class="tiles wide">
        <div><dt>도전</dt><dd>${Fmt.number(s.fights())}</dd></div>
        <div><dt>처치</dt><dd>${Fmt.number(s.kills())}</dd></div>
        <div><dt>처치율</dt><dd>${Fmt.percent(s.killRate())}</dd></div>
        <div><dt>평균 처치</dt><dd>${s.avgKillMs() == null ? "-" : Fmt.clock(s.avgKillMs())}</dd></div>
        <div><dt>최단 처치</dt><dd class="best">${s.bestMs() == null ? "-" : Fmt.clock(s.bestMs())}</dd></div>
        <div><dt>각성 처치</dt><dd>${Fmt.number(d.awakenedKills())}<small> / ${Fmt.number(d.awakenedFights())}</small></dd></div>
    </dl>

    @if(b.drawn())
    <h2 class="section-title" id="patterns">패턴</h2>
    <p class="dim card pad">MCUtil 모드가 직접 그리는 보스라 패턴 뷰어가 없어요. 3회차부터 각 회차의 마지막 층에서, 파티 모두에게 모드가 있어야 만날 수 있어요.</p>
    @else
    <h2 class="section-title" id="patterns">패턴 <a class="more" href="/boss-viewer.html?boss=${b.id()}" target="_blank" rel="noopener">새 창에서 보기</a></h2>
    <p class="lede viewer-lede">보스 방을 위에서 내려다본 모습이에요. 패턴을 고르면 예고와 공격을 플러그인과 같은 틱 단위로 재생하고, P1을 끌거나 방을 누른 뒤 WASD로 움직여 피해 볼 수 있어요.</p>
    <iframe class="boss-viewer" src="/boss-viewer.html?boss=${b.id()}&embed" title="${b.name()} 패턴 뷰어" loading="lazy"></iframe>
    @endif

    <div class="cols">
        <section>
            <h2 class="section-title">가장 빠른 처치</h2>
            @template.tag.bossFights(fights = d.fastest(), empty = "아직 처치한 파티가 없어요.")
            <h2 class="section-title">최근 도전</h2>
            @template.tag.bossFights(fights = d.recent(), empty = "아직 도전한 파티가 없어요.")
        </section>
        <aside>
            <h2 class="section-title">파티 인원별</h2>
            <table class="table card">
                <thead><tr><th>인원</th><th class="num">도전</th><th class="num">처치율</th><th class="num">최단</th></tr></thead>
                <tbody>
                @for(var r : d.sizes())
                    <tr class="${r.fights() == 0 ? "faded" : ""}">
                        <td>${Names.partySize(r.partySize())}</td>
                        <td class="num">${Fmt.number(r.fights())}</td>
                        <td class="num">${r.fights() == 0 ? "-" : Fmt.percent(r.killRate())}</td>
                        <td class="num">${r.bestMs() == null ? "-" : Fmt.clock(r.bestMs())}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </aside>
    </div>
    <script>
        // The viewer reports its height so the frame never scrolls on its own.
        addEventListener('message', e => {
            if (e.data && e.data.type === 'boss-viewer-height')
                for (const f of document.querySelectorAll('iframe.boss-viewer'))
                    if (f.contentWindow === e.source) f.style.height = Math.ceil(e.data.h) + 'px';
        });
    </script>
`)
