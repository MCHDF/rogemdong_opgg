@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param String q
@param List<PlayerRow> rows
@template.layout(viewer = viewer, title = "플레이어", nav = "players", content = @`
    <h1 class="page-title">플레이어</h1>
    <form class="search big" action="/players" method="get">
        <input type="search" name="q" value="${q}" placeholder="이름이나 닉네임" aria-label="플레이어 검색">
    </form>
    @if(rows.isEmpty())
        <p class="dim card pad">"${q}"에 맞는 플레이어가 없어요.</p>
    @else
        <table class="table card">
            <thead><tr><th>플레이어</th><th class="num">판</th><th class="num">최고 깊이</th><th class="num">귀환율</th><th class="num hide-sm">마지막 판</th></tr></thead>
            <tbody>
            @for(var r : rows)
                <tr>
                    <td class="fit">@template.tag.player(player = r.player())@if(r.player().hasNick())<span class="dim small"> ${r.player().name()}</span>@endif<small class="dim only-sm">마지막 판 ${Fmt.ago(r.lastPlayed())}</small></td>
                    <td class="num">${r.entries()}</td>
                    <td class="num">@template.tag.depth(depth = r.bestDepth())</td>
                    <td class="num">${Fmt.percent(r.entries() == 0 ? 0 : (double) r.returns() / r.entries())}</td>
                    <td class="num dim hide-sm">${Fmt.ago(r.lastPlayed())}</td>
                </tr>
            @endfor
            </tbody>
        </table>
    @endif
`)
