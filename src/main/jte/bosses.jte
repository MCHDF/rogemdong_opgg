@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param List<BossStat> bosses
@template.layout(title = "보스", nav = "bosses", content = @`
    <h1 class="page-title">보스 기록</h1>
    <p class="lede">층 보스마다 도전 횟수, 처치율, 평균·최단 처치 시간이에요. 최단 기록은 파티 인원과 상관없이 가장 빠른 판이에요.</p>
    @for(var zone : Names.Zone.values())
        <h2 class="section-title zone-title z-${zone.css}">${zone.label}</h2>
        <section class="boss-grid">
            @for(var b : bosses)
                @if(b.boss().zone() == zone)
                    <article class="boss card z-${zone.css}">
                        <header>
                            <h3>${b.boss().name()}</h3>
                            <span class="dim">${Fmt.number(b.fights())}회 도전</span>
                        </header>
                        <div class="bar" title="처치율 ${Fmt.percent(b.killRate())}"><span style="width:${Math.round(b.killRate() * 100)}%"></span></div>
                        <dl class="boss-stats">
                            <div><dt>처치율</dt><dd>${Fmt.percent(b.killRate())}</dd></div>
                            <div><dt>평균</dt><dd>${b.avgKillMs() == null ? "-" : Fmt.clock(b.avgKillMs())}</dd></div>
                            <div><dt>최단</dt><dd class="best">${b.bestMs() == null ? "-" : Fmt.clock(b.bestMs())}</dd></div>
                        </dl>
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
