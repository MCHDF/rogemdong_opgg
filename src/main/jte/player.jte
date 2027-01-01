@import java.util.List
@import java.util.ArrayList
@import java.util.Collections
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@import moe.mchdf.web.Stats.EntryOrder
@param Viewer viewer
@param Profile profile
@param List<Count> weapons
@param List<PlayerBoss> bosses
@param List<Partner> partners
@param List<PlayerPower> powers
@param List<Entry> recent
@param EntryPage list
!{var p = profile.player();
  var history = new ArrayList<>(recent); Collections.reverse(history);
  int maxDepth = Math.max(1, history.stream().mapToInt(Entry::maxDepth).max().orElse(1));
  long weaponTotal = Math.max(1, weapons.stream().mapToLong(Count::count).sum());}
@template.layout(viewer = viewer, title = p.display(), nav = "players", content = @`
    <section class="profile">
        @template.tag.avatar(player = p, size = 96)
        <div>
            <h1>${p.display()}</h1>
            <p class="dim">${p.name()}@if(profile.lastPlayed() != null) · 마지막 판 ${Fmt.ago(profile.lastPlayed())}@endif</p>
        </div>
        <div class="profile-best">
            <span class="dim">최고 깊이</span>
            @template.tag.depth(depth = profile.bestDepth(), big = true)
        </div>
    </section>

    <dl class="tiles wide">
        <div><dt>판</dt><dd>${profile.entries()}</dd></div>
        <div><dt>귀환율</dt><dd>${Fmt.percent(profile.returnRate())}</dd></div>
        <div><dt>최다 회차</dt><dd>${profile.bestRuns()}</dd></div>
        <div><dt>보스 처치</dt><dd>${Fmt.number(profile.bossKills())}</dd></div>
        <div><dt>쓰러짐</dt><dd>${profile.downs()}</dd></div>
        <div><dt>받은 인장</dt><dd>${Fmt.number(profile.seals())}<small> + 상위 ${profile.upperSeals()}</small></dd></div>
    </dl>

    <div class="cols">
        <section>
            <h2 class="section-title">최근 ${history.size()}판 깊이</h2>
            <div class="history card">
                @for(var e : history)
                    <a href="${e.url()}" class="h-bar o-${e.outcomeCss()}" style="--v:${Math.max(6, Math.round(100.0 * e.maxDepth() / maxDepth))}%"
                       title="D${e.maxDepth()} · ${Names.entryOutcome(e.outcome())} · ${Fmt.dateTime(e.startedAt())}"></a>
                @endfor
            </div>
            <p class="legend"><span class="o-return">귀환</span><span class="o-wipe">전멸</span><span class="o-abandon">포기</span></p>

            <h2 class="section-title">보스별 기록</h2>
            <table class="table card">
                <thead><tr><th>보스</th><th>구간</th><th class="num">도전</th><th class="num">처치</th><th class="num">최단</th></tr></thead>
                <tbody>
                @for(var b : bosses)
                    <tr class="${b.fights() == 0 ? "faded" : ""}">
                        <td>${b.boss().name()}</td>
                        <td><span class="zone-tag z-${b.boss().zone().css}">${b.boss().zone().label}</span></td>
                        <td class="num">${b.fights()}</td>
                        <td class="num">${b.kills()}</td>
                        <td class="num">${b.bestMs() == null ? "-" : Fmt.clock(b.bestMs())}</td>
                    </tr>
                @endfor
                </tbody>
            </table>
        </section>
        <aside>
            <h2 class="section-title">마지막에 든 무기</h2>
            <div class="card pad weapons">
                @for(var w : weapons)
                    <div class="weapon-row">
                        <span>${Names.weapon(w.key())}</span>
                        <div class="bar"><span style="width:${Math.round(100.0 * w.count() / weaponTotal)}%"></span></div>
                        <span class="num dim">${w.count()}</span>
                    </div>
                @endfor
            </div>
            @if(!powers.isEmpty())
                <h2 class="section-title">자주 고른 파워업</h2>
                <ol class="rank-list card">
                    @for(var pw : powers)
                        <li>@template.tag.power(power = pw.power())<span class="dim">${pw.entries()}판 · ${Fmt.percent((double) pw.entries() / Math.max(1, profile.entries()))}</span></li>
                    @endfor
                </ol>
            @endif
            <h2 class="section-title">자주 함께한 파티원</h2>
            <ol class="rank-list card">
                @for(var pt : partners)
                    <li>@template.tag.player(player = pt.player())<span class="dim">${pt.together()}판</span></li>
                @endfor
                @if(partners.isEmpty())<li class="dim">늘 혼자였어요</li>@endif
            </ol>
        </aside>
    </div>

    <h2 class="section-title" id="records">판 기록 <span class="count">${Fmt.number(list.total())}판</span></h2>
    <div class="list-tools">
        <nav class="chips" aria-label="정렬">
            @for(var o : EntryOrder.values())
                <a class="chip ${o == list.order() ? "on" : ""}" href="${list.sortBy(o)}"
                   title="${o == list.order() ? "누르면 반대로" : ""}">${o.label}@if(o == list.order())<span class="dir">${list.ascending() ? "↑" : "↓"}</span>@endif</a>
            @endfor
        </nav>
        <span class="dim">${list.describe()}</span>
    </div>
    @if(list.entries().isEmpty())
        <p class="dim card pad">아직 기록이 없어요.</p>
    @else
    !{var sorted = list.order();}
    <table class="table card records-table">
        <thead><tr><th>결과</th><th>깊이</th><th>회차</th><th>무기</th><th>파티</th><th class="num">시간</th><th class="num">날짜</th></tr></thead>
        <tbody>
        @for(var e : list.entries())
            !{var me = e.members().stream().filter(m -> m.player().uuid().equals(p.uuid())).findFirst().orElse(null);}
            <tr>
                <td><span class="pill r-${me == null || me.result() == null ? "live" : me.result()}">${Names.playerResult(me == null ? null : me.result())}</span></td>
                <td class="${sorted == EntryOrder.DEPTH ? "sorted" : ""}"><a href="${e.url()}">@template.tag.depth(depth = me == null ? e.maxDepth() : me.depth())</a></td>
                <td class="${sorted == EntryOrder.RUNS ? "sorted" : ""}">${me == null ? 0 : me.runsCleared()}</td>
                <td>@if(me != null && me.weaponTier() != null)<span class="tier t${me.weaponTier()}">${Names.weaponName(me.weapon(), me.weaponTier())}</span>@endif</td>
                <td><div class="party-cell">
                    @for(var m : e.members())
                        @if(!m.player().uuid().equals(p.uuid()))@template.tag.player(player = m.player(), size = 20)@endif
                    @endfor
                    @if(e.partySize() == 1)<span class="dim">솔로</span>@endif
                </div></td>
                <td class="num ${sorted == EntryOrder.TIME ? "sorted" : ""}">@if(e.inProgress())<span class="dim">진행 중</span>@else${Fmt.duration(e.durationMs())}@endif</td>
                <td class="num dim ${sorted == EntryOrder.DATE ? "sorted" : ""}">${Fmt.dateTime(e.startedAt())}</td>
            </tr>
        @endfor
        </tbody>
    </table>
    @endif
    @if(list.pages() > 1)
        <nav class="pager" aria-label="페이지">
            @if(list.page() > 1)<a href="${list.page(list.page() - 1)}" rel="prev">이전</a>@else<span class="off">이전</span>@endif
            @for(int n : list.numbers())
                @if(n == 0)<span class="gap">…</span>
                @elseif(n == list.page())<span class="on" aria-current="page">${n}</span>
                @else<a href="${list.page(n)}">${n}</a>@endif
            @endfor
            @if(list.page() < list.pages())<a href="${list.page(list.page() + 1)}" rel="next">다음</a>@else<span class="off">다음</span>@endif
        </nav>
    @endif
`)
