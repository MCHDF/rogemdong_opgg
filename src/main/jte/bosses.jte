@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param List<BossStat> bosses
@template.layout(viewer = viewer, title = "보스 도감", nav = "bosses", content = @`
    <h1 class="page-title">보스 도감</h1>
    <p class="lede">층 보스 ${bosses.size()}종의 기록이에요. 보스를 누르면 패턴을 직접 재생해 볼 수 있어요(공허의 여왕 제외). 최단 기록은 파티 인원과 상관없이 가장 빠른 판이에요.</p>
    @for(var zone : Names.Zone.values())
        <h2 class="section-title zone-title z-${zone.css}">${zone.label}</h2>
        <section class="boss-grid">
            @for(var b : bosses)
                @if(b.boss().zone() == zone)
                    <article class="boss card z-${zone.css}">
                        <header>
                            <h3><a class="boss-link" href="/bosses/${b.boss().id()}">${b.boss().name()}</a></h3>
                            <span class="dim">${Fmt.number(b.fights())}회 도전</span>
                        </header>
                        <div class="bar" title="처치율 ${Fmt.percent(b.killRate())}"><span style="width:${Math.round(b.killRate() * 100)}%"></span></div>
                        <dl class="boss-stats">
                            <div><dt>처치율</dt><dd>${Fmt.percent(b.killRate())}</dd></div>
                            <div><dt>평균</dt><dd>${b.avgKillMs() == null ? "-" : Fmt.clock(b.avgKillMs())}</dd></div>
                            <div><dt>최단</dt><dd class="best">${b.bestMs() == null ? "-" : Fmt.clock(b.bestMs())}</dd></div>
                        </dl>
                        <a class="boss-open" href="/bosses/${b.boss().id()}">${b.boss().drawn() ? "도감 보기" : "도감 · 패턴 보기"}</a>
                        @if(b.bestEntryId() != null)
                            <a class="boss-best" href="/entries/${b.bestEntryId()}">
                                <span class="dim">최단 · ${Names.partySize(b.bestPartySize())}</span>
                                <span class="party">
                                    <span class="stack">@for(var p : b.bestParty())@template.tag.avatar(player = p, size = 22)@endfor</span>
                                    <span class="party-names">@for(var p : b.bestParty())<span>${p.display()}</span>@endfor</span>
                                </span>
                            </a>
                        @endif
                    </article>
                @endif
            @endfor
        </section>
    @endfor
`)
