@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param int size
@param boolean week
@param List<Entry> entries
@param List<DepthRank> bests
!{String period = week ? "&period=week" : "";}
@template.layout(viewer = viewer, title = "랭킹", nav = "rankings", content = @`
    <h1 class="page-title">깊이 랭킹</h1>
    <p class="lede">끝난 판을 최대 깊이 → 클리어한 회차 → 걸린 시간 순으로 줄 세웠어요. 깊이와 회차가 같으면 포기한 판은 맨 뒤예요.</p>
    <div class="filters">
        <div class="chips">
            <a class="chip ${size == 0 ? "on" : ""}" href="/rankings?size=0${period}">전체</a>
            @for(int s = 1; s <= 4; s++)
                <a class="chip ${size == s ? "on" : ""}" href="/rankings?size=${s}${period}">${Names.partySize(s)}</a>
            @endfor
        </div>
        <div class="chips">
            <a class="chip ${!week ? "on" : ""}" href="/rankings?size=${size}">전체 기간</a>
            <a class="chip ${week ? "on" : ""}" href="/rankings?size=${size}&period=week">이번 주</a>
        </div>
    </div>
    <div class="cols">
        <section>
            <h2 class="section-title">파티 기록</h2>
            @if(entries.isEmpty())
                <p class="dim card pad">조건에 맞는 판이 없어요.</p>
            @else
                <table class="table card">
                    <thead><tr><th>#</th><th>깊이</th><th>회차</th><th>파티</th><th class="num hide-sm">시간</th><th class="num hide-sm">날짜</th></tr></thead>
                    <tbody>
                    @for(var e : entries)
                        !{int rank = entries.indexOf(e) + 1;}
                        <tr class="${rank <= 3 ? "top" + rank : ""}">
                            <td class="rank-no">${rank}</td>
                            <td><a href="${e.url()}">@template.tag.depth(depth = e.maxDepth())</a></td>
                            <td>${e.runsCleared()}</td>
                            <td class="fit"><div class="party-cell">
                                @for(var m : e.members())
                                    @template.tag.player(player = m.player(), size = 20)
                                @endfor
                            </div><small class="dim only-sm">${Fmt.duration(e.durationMs())} · ${Fmt.dateTime(e.startedAt())}</small></td>
                            <td class="num hide-sm">${Fmt.duration(e.durationMs())}</td>
                            <td class="num dim hide-sm">${Fmt.dateTime(e.startedAt())}</td>
                        </tr>
                    @endfor
                    </tbody>
                </table>
            @endif
        </section>
        <aside>
            <h2 class="section-title">개인 최고 깊이</h2>
            <ol class="rank-list card">
                @for(var r : bests)
                    <li class="top${r.rank()}">
                        <span class="rank-no">${r.rank()}</span>
                        @template.tag.player(player = r.player())
                        <a href="/entries/${r.entryId()}">@template.tag.depth(depth = r.depth())</a>
                    </li>
                @endfor
            </ol>
        </aside>
    </div>
`)
