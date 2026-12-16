@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Totals totals
@param Descent descent
@param List<SizeRecord> records
@param List<Entry> recent
@param List<DepthRank> weekly
@template.layout(title = "홈", nav = "home", content = @`
    <section class="hero">
        <div class="hero-text">
            <p class="eyebrow">MCUtil · /던전</p>
            @if(descent.halfDepth() > 0)
                <h1>판의 절반은<br><span class="depth-word z-${Names.Zone.of(descent.halfDepth()).css}">D${descent.halfDepth()}</span>에 닿기 전에 끝나요</h1>
            @else
                <h1>얼마나 깊이 내려갔나요?</h1>
            @endif
            <p class="lede">끝난 ${Fmt.number(descent.total())}판 가운데 가장 깊이 간 기록은 D${totals.bestDepth()}이에요. 오른쪽 기둥은 각 깊이까지 살아서 내려간 판의 비율이에요.</p>
            <dl class="stats">
                <div><dt>전체 판</dt><dd>${Fmt.number(totals.entries())}</dd></div>
                <div><dt>이번 주</dt><dd>${Fmt.number(totals.entriesThisWeek())}</dd></div>
                <div><dt>보스 처치</dt><dd>${Fmt.number(totals.bossKills())}</dd></div>
                <div><dt>회차 클리어</dt><dd>${Fmt.number(totals.runsCleared())}</dd></div>
                <div><dt>참여 인원</dt><dd>${Fmt.number(totals.players())}</dd></div>
            </dl>
        </div>
        <figure class="shaft" aria-label="깊이별 도달 비율">
            <div class="ground" aria-hidden="true"></div>
            <div class="cols-chart">
                @for(var st : descent.steps())
                    <div class="col z-${st.zone().css} ${st.depth() == descent.halfDepth() ? "half" : ""}"
                         style="--v:${Math.max(2, Math.round(st.share() * 1000) / 10.0)}%"
                         title="D${st.depth()} · ${Fmt.percent(st.share())} (${Fmt.number(st.reached())}판)">
                        <span class="bar"></span>
                        @if(st.labeled())<span class="pct">${Fmt.percent(st.share())}</span>@endif
                    </div>
                @endfor
            </div>
            <div class="axis">
                @for(var st : descent.steps())
                    <span>@if(st.labeled())D${st.depth()}@endif</span>
                @endfor
            </div>
            <div class="zones">
                @for(var zone : Names.Zone.values())
                    @if(descent.span(zone) > 0)
                        <span class="z-${zone.css}" style="flex:${descent.span(zone)}">${zone.label}</span>
                    @endif
                @endfor
            </div>
        </figure>
    </section>

    <h2 class="section-title">인원별 최고 기록</h2>
    <section class="records">
        @for(int size = 1; size <= 4; size++)
            !{int s = size; SizeRecord rec = records.stream().filter(r -> r.partySize() == s).findFirst().orElse(null);}
            <article class="record">
                <header><span class="record-size">${Names.partySize(size)}</span>
                    @if(rec != null)<a class="more" href="${rec.entry().url()}">판 보기</a>@endif
                </header>
                @if(rec == null)
                    <p class="dim">아직 기록이 없어요</p>
                @else
                    <div class="record-main">
                        @template.tag.depth(depth = rec.entry().maxDepth(), big = true)
                        <div>
                            <b>${rec.entry().runsCleared()}회차 클리어</b>
                            <span class="dim">${Fmt.duration(rec.entry().durationMs())} · ${Fmt.dateTime(rec.entry().startedAt())}</span>
                        </div>
                    </div>
                    <div class="record-party">
                        @for(var m : rec.entry().members())
                            @template.tag.player(player = m.player())
                        @endfor
                    </div>
                @endif
            </article>
        @endfor
    </section>

    <div class="cols">
        <section>
            <h2 class="section-title">최근 판 <a class="more" href="/rankings">랭킹 보기</a></h2>
            <div class="list">
                @for(var e : recent)
                    @template.tag.entryRow(entry = e)
                @endfor
            </div>
        </section>
        <aside>
            <h2 class="section-title">이번 주 개인 최고 깊이</h2>
            @if(weekly.isEmpty())
                <p class="dim card pad">이번 주에는 아직 끝난 판이 없어요.</p>
            @else
                <ol class="rank-list card">
                    @for(var r : weekly)
                        <li>
                            <span class="rank-no">${weekly.indexOf(r) + 1}</span>
                            @template.tag.player(player = r.player())
                            <a href="/entries/${r.entryId()}">@template.tag.depth(depth = r.depth())</a>
                        </li>
                    @endfor
                </ol>
            @endif
        </aside>
    </div>
`)
