@import moe.mchdf.web.Assets
@import moe.mchdf.web.Fmt
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@param Viewer viewer
@param EntryLog log
!{var f = log.filter();}
<%-- entries.js swaps the data-part blocks as the filters change; without it the links and the form still work. --%>
@template.layout(viewer = viewer, title = "전적", nav = "entries", content = @`
    <h1 class="page-title">전적</h1>
    <p class="lede">던전에 들어간 판을 최근 순으로 모았어요. 판을 누르면 층별 보스와 빌드를 볼 수 있어요.</p>
    <form class="filters entry-filters" id="entry-filters" action="/entries" method="get" autocomplete="off">
        <div class="chips" role="group" aria-label="인원" data-part="size">
            <a class="chip ${f.size() == 0 ? "rest" : ""}" href="${f.withSize(0).url()}">모든 인원</a>
            @for(int s = 1; s <= 4; s++)
                <a class="chip ${f.size() == s ? "on" : ""}" href="${f.withSize(s).url()}">${Names.partySize(s)}</a>
            @endfor
        </div>
        <div class="chips" role="group" aria-label="결과" data-part="result">
            <a class="chip ${f.outcome() == null ? "rest" : ""}" href="${f.withOutcome(null).url()}">모든 결과</a>
            @for(var o : EntryFilter.OUTCOMES)
                <a class="chip ${o.equals(f.outcome()) ? "on" : ""}" href="${f.withOutcome(o).url()}">${Names.entryOutcome(o)}</a>
            @endfor
        </div>
        <span class="filter-break"></span>
        <div class="chips" role="group" aria-label="깊이" data-part="zone">
            <a class="chip ${f.zone() == null ? "rest" : ""}" href="${f.withZone(null).url()}">모든 깊이</a>
            @for(var z : Names.Zone.values())
                <a class="chip zone-chip z-${z.css} ${z == f.zone() ? "on" : ""}" href="${f.withZone(z).url()}">${z.label}<span class="range">${z.range}</span></a>
            @endfor
        </div>
        <%-- On a phone these stand in for the chips. --%>
        <label class="filter-pick"><select name="size" aria-label="인원">
            <option value="">모든 인원</option>
            @for(int s = 1; s <= 4; s++)<option value="${s}" selected="${f.size() == s}">${Names.partySize(s)}</option>@endfor
        </select></label>
        <label class="filter-pick"><select name="result" aria-label="결과">
            <option value="">모든 결과</option>
            @for(var o : EntryFilter.OUTCOMES)<option value="${o}" selected="${o.equals(f.outcome())}">${Names.entryOutcome(o)}</option>@endfor
        </select></label>
        <label class="filter-pick"><select name="zone" aria-label="깊이">
            <option value="">모든 깊이</option>
            @for(var z : Names.Zone.values())<option value="${z.css}" selected="${z == f.zone()}">${z.label} ${z.range}</option>@endfor
        </select></label>
        <div class="name-filter">
            <input type="text" name="name" value="${f.name()}" maxlength="40" placeholder="닉네임 입력" aria-label="닉네임으로 거르기" spellcheck="false">
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8ZM4.5 20a7.5 7.5 0 0 1 15 0" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/></svg>
            <a class="name-clear" href="${f.withoutName().url()}" aria-label="닉네임 지우기"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"/></svg></a>
        </div>
        <noscript><button class="back-btn">적용</button></noscript>
        <span class="entry-total" aria-live="polite"><span data-part="total"><b>${Fmt.number(log.total())}</b>판</span></span>
    </form>
    <div data-part="list">
        @if(!log.live().isEmpty())
            <section class="live-now">
                <div>
                    <h2>지금</h2>
                    <p>던전 안 · ${log.live().size()}팀</p>
                </div>
                <div class="list">
                    @for(var e : log.live())
                        @template.tag.entryRow(entry = e, filter = f)
                    @endfor
                </div>
            </section>
        @endif
        @if(!log.finished().isEmpty() && viewer.admin())
            <%-- Not a <form>, which the Enter key could send without asking: entries.js asks first, then sends. --%>
            <div id="entry-ticks">
                <div class="card entry-log">
                    @for(var e : log.finished())
                        <div class="tick-row">
                            <label class="tick"><input type="checkbox" value="${e.id()}" autocomplete="off" aria-label="${Fmt.dateTime(e.startedAt())} 판 선택"></label>
                            @template.tag.entryRow(entry = e, filter = f)
                        </div>
                    @endfor
                </div>
                <div class="tick-bar">
                    <label class="tick-all"><input type="checkbox" autocomplete="off"> 이 쪽 모두 선택</label>
                    <span class="tick-count" data-rest="제거할 판을 골라 주세요">제거할 판을 골라 주세요</span>
                    <button type="button" class="danger-btn" data-ask disabled>제거</button>
                </div>
                <dialog class="remove-dialog" aria-labelledby="remove-title">
                    <h2 id="remove-title"></h2>
                    <ul></ul>
                    <p>랭킹과 플레이어 기록, 보스와 파워업 통계에서도 빠져요. 사이트에서는 되돌릴 수 없어요.</p>
                    <p class="remove-error" role="alert" hidden></p>
                    <div>
                        <button type="button" class="back-btn" data-cancel autofocus>취소</button>
                        <button type="button" class="danger-btn" data-remove>제거</button>
                    </div>
                </dialog>
            </div>
        @elseif(!log.finished().isEmpty())
            <div class="card entry-log">
                @for(var e : log.finished())
                    @template.tag.entryRow(entry = e, filter = f)
                @endfor
            </div>
        @elseif(log.total() == 0)
            <p class="card entry-none">@if(f.any())아직 기록이 없어요.@else조건에 맞는 판이 없어요.<a class="back-btn" href="/entries">필터 지우기</a>@endif</p>
        @endif
        @template.tag.pager(page = log.page(), pages = log.pages(), link = f::url)
    </div>
    <script src="${Assets.url("/entries.js")}" defer></script>
`)
