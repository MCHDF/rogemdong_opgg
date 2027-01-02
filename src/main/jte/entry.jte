@import java.util.List
@import java.util.Map
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param Entry entry
@param List<Fight> fights
@param Map<String, Build> builds
@template.layout(viewer = viewer, title = "판 #" + entry.id(), nav = "entries", content = @`
    <section class="entry-head">
        <div>
            <p class="eyebrow">판 #${entry.id()} · ${Names.partySize(entry.partySize())}</p>
            <h1>
                <span class="pill big o-${entry.outcomeCss()}">${Names.entryOutcome(entry.outcome())}</span>
                @if(entry.inProgress())던전 안에 있어요
                @elseif(entry.runsCleared() == 0)클리어한 회차 없음
                @else${entry.runsCleared()}회차 클리어
                @endif
            </h1>
            <p class="dim">${Fmt.fullDateTime(entry.startedAt())} 시작 · ${Fmt.duration(entry.durationMs())}@if(entry.inProgress()) 째 진행 중@endif</p>
        </div>
        @template.tag.depth(depth = entry.maxDepth(), big = true)
    </section>

    <h2 class="section-title">파티</h2>
    <table class="table card party-table">
        <thead><tr><th>플레이어</th><th>결과</th><th>깊이</th><th>마지막 무기</th><th class="num">쓰러짐</th><th class="num">보상</th></tr></thead>
        <tbody>
        @for(var m : entry.members())
            <tr>
                <td>@template.tag.player(player = m.player(), size = 28)</td>
                <td><span class="pill r-${m.result() == null ? "live" : m.result()}">${Names.playerResult(m.result())}</span></td>
                <td>@template.tag.depth(depth = m.depth())</td>
                <td>@if(m.weaponTier() != null)<span class="tier t${m.weaponTier()}">${Names.weaponName(m.weapon(), m.weaponTier())}</span>@endif</td>
                <td class="num">${m.downs()}</td>
                <td class="num">
                    @if(m.seals() + m.upperSeals() + m.feathers() == 0)<span class="dim">-</span>
                    @else
                        <span class="reward">인장 ${m.seals()}</span>
                        @if(m.upperSeals() > 0)<span class="reward up">상위 ${m.upperSeals()}</span>@endif
                        @if(m.feathers() > 0)<span class="reward">깃털 ${m.feathers()}</span>@endif
                    @endif
                </td>
            </tr>
        @endfor
        </tbody>
    </table>

    @if(!builds.isEmpty())
        <h2 class="section-title">파워업</h2>
        <div class="builds">
            @for(var m : entry.members())
                !{var b = builds.get(m.player().uuid());}
                <article class="card build">
                    <header>
                        @template.tag.player(player = m.player(), size = 24)
                        <span class="dim">${b == null ? 0 : b.total()}개 고름</span>
                    </header>
                    @if(b == null)
                        <p class="dim">고른 파워업이 없어요.</p>
                    @else
                        <div class="power-list">
                            @for(var st : b.stacks())@template.tag.power(power = st.power(), count = st.count(), maxed = st.maxed())@endfor
                        </div>
                        @if(!m.combos().isEmpty())
                            <div class="combos">
                                @for(var c : m.combos())<span class="combo" title="${c.text()}">조합 · ${c.name()}</span>@endfor
                            </div>
                        @endif
                        <details class="picks">
                            <summary>고른 순서</summary>
                            <ol>
                                @for(var g : b.byDepth())
                                    <li><span class="pick-depth z-${Names.Zone.of(g.depth()).css}">D${g.depth()}</span>
                                        <span class="pick-row">@for(var pk : g.picks())<span class="pick"><i>${Names.pickSource(pk.source())}</i>@template.tag.power(power = pk.power())</span>@endfor</span></li>
                                @endfor
                            </ol>
                        </details>
                    @endif
                </article>
            @endfor
        </div>
    @endif

    <h2 class="section-title">층별 보스</h2>
    <ol class="timeline">
        @for(var f : fights)
            @if(f.floor() == 1)
                <li class="run-mark">${f.run()}회차</li>
            @endif
            <li class="fight r-${f.result()}">
                @template.tag.depth(depth = f.depth())
                <span class="dim floor">${f.floor()}층</span>
                <b>${f.boss().name()}</b>
                @if(f.awakened())<span class="awakened">각성</span>@endif
                <span class="dim size">${Names.partySize(f.partySize())}</span>
                <span class="fight-result">${Names.fightResult(f.result())}</span>
                <span class="num">${Fmt.clock(f.durationMs())}</span>
            </li>
        @endfor
        @if(entry.inProgress())
            <li class="fight live"><span class="pulse"></span> 다음 층 진행 중</li>
        @endif
    </ol>
`)
