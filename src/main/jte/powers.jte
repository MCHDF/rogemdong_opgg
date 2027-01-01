@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@import moe.mchdf.web.Stats.PowerOrder
@param Viewer viewer
@param PowerTable t
!{double top = Math.max(0.0001, t.rows().stream().mapToDouble(PowerStat::rate).max().orElse(0));}
@template.layout(viewer = viewer, title = "파워업", nav = "powers", content = @`
    <h1 class="page-title">파워업</h1>
    <p class="lead dim">던전에서 고른 파워업 ${Names.POWERS.size()}종과 조합 ${Names.COMBOS.size()}종의 기록이에요. 판이 끝났을 때 가지고 있던 것을 셌어요.</p>

    <dl class="tiles four">
        <div><dt>끝난 판 (플레이어별)</dt><dd>${Fmt.number(t.base())}</dd></div>
        <div><dt>고른 파워업</dt><dd>${Fmt.number(t.picks())}</dd></div>
        <div><dt>전체 평균 깊이</dt><dd>D${String.format("%.1f", t.baseDepth())}</dd></div>
        <div><dt>전체 귀환율</dt><dd>${Fmt.percent(t.baseReturn())}</dd></div>
    </dl>

    @if(t.picks() == 0)
        <p class="card pad dim">아직 파워업 기록이 없어요. 플러그인이 기록을 남기기 시작하면 여기에 나와요.</p>
    @endif

    <div class="list-tools">
        <nav class="chips" aria-label="정렬">
            @for(var o : PowerOrder.values())
                <a class="chip ${o == t.order() ? "on" : ""}" href="${o.link()}">${o.label}</a>
            @endfor
        </nav>
        <span class="dim">보유율 = 끝난 판 중 그 파워업을 가지고 끝낸 비율</span>
    </div>
    <div class="table-scroll">
    <table class="table card power-table">
        <thead><tr><th>파워업</th><th class="hide-sm">분류</th><th>보유율</th><th class="num hide-sm">평균 개수</th><th class="num hide-sm">처음 고른 깊이</th><th class="num">평균 깊이</th><th class="num">귀환율</th></tr></thead>
        <tbody>
        !{Names.Category last = null;}
        @for(var r : t.rows())
            @if(t.order() == PowerOrder.CATEGORY && r.power().category() != last)
                !{last = r.power().category();}
                <tr class="group"><th colspan="7">${last.label}</th></tr>
            @endif
            <tr class="${r.holders() == 0 ? "faded" : ""}">
                <td><div class="power-cell">@template.tag.power(power = r.power())<small class="dim">${r.power().text()}</small></div></td>
                <td class="hide-sm dim">${r.power().category().label}@if(r.power().family() != null) · ${Names.weapon(r.power().family())}@endif</td>
                <td><div class="rate"><div class="bar"><span class="r-${r.power().rarity().css}" style="width:${Math.round(100 * r.rate() / top)}%"></span></div><span class="num">${Fmt.percent(r.rate())}</span></div></td>
                <td class="num hide-sm">${r.holders() == 0 ? "-" : String.format("%.1f", r.stacks())}<small class="dim"> / ${r.power().max()}</small></td>
                <td class="num hide-sm">${r.firstDepth() == null ? "-" : String.format("D%.1f", r.firstDepth())}</td>
                <td class="num">${r.depth() == null ? "-" : String.format("D%.1f", r.depth())}</td>
                <td class="num">${r.holders() == 0 ? "-" : Fmt.percent(r.returnRate())}</td>
            </tr>
        @endfor
        </tbody>
    </table>
    </div>
    <p class="legend-note dim">깊이 갈수록 파워업을 더 많이 고르기 때문에, 가진 사람의 평균 깊이는 전체 평균(D${String.format("%.1f", t.baseDepth())})보다 높게 나오는 편이에요. 파워업끼리 비교할 때 보세요.</p>

    <h2 class="section-title">조합</h2>
    <table class="table card">
        <thead><tr><th>조합</th><th class="hide-sm">조건</th><th class="num">달성률</th><th class="num">평균 깊이</th><th class="num">귀환율</th></tr></thead>
        <tbody>
        @for(var c : t.combos())
            <tr class="${c.holders() == 0 ? "faded" : ""}">
                <td><div class="power-cell"><span class="combo">${c.combo().name()}</span><small class="dim">${c.combo().text()}</small></div></td>
                <td class="hide-sm">
                    @for(var part : c.combo().parts())
                        !{var kv = part.split(":"); int need = Integer.parseInt(kv[1]);}
                        @template.tag.power(power = Names.power(kv[0]), count = need)
                    @endfor
                </td>
                <td class="num">${Fmt.percent(c.rate())}<small class="dim"> · ${c.holders()}</small></td>
                <td class="num">${c.depth() == null ? "-" : String.format("D%.1f", c.depth())}</td>
                <td class="num">${c.holders() == 0 ? "-" : Fmt.percent(c.returnRate())}</td>
            </tr>
        @endfor
        </tbody>
    </table>
`)
