@import java.util.List
@import moe.mchdf.web.Model.*
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Viewer viewer
@param Totals totals
@param Descent descent
@param List<SizeRecord> records
@param List<Entry> recent
@param List<DepthRank> weekly
@template.layout(viewer = viewer, title = "홈", nav = "home", content = @`
    <section class="hero">
        <div class="hero-text">
            <p class="eyebrow">MCUtil · /던전</p>
            @if(descent.halfDepth() > 0)
                <h1>판의 절반은<br><span class="depth-word z-${Names.Zone.of(descent.halfDepth()).css}">D${descent.halfDepth()}</span>에 닿기 전에 끝나요</h1>
            @else
                <h1>얼마나 깊이 내려갔나요?</h1>
            @endif
            <p class="lede">끝난 ${Fmt.number(descent.total())}판을 땅 아래 깊이별로 쌓았어요. 막대는 그 깊이까지 내려간 판의 비율이고, 점선이 절반이에요.</p>
            <dl class="stats">
                <div><dt>전체 판</dt><dd>${Fmt.number(totals.entries())}</dd></div>
                <div><dt>이번 주</dt><dd>${Fmt.number(totals.entriesThisWeek())}</dd></div>
                <div><dt>보스 처치</dt><dd>${Fmt.number(totals.bossKills())}</dd></div>
                <div><dt>회차 클리어</dt><dd>${Fmt.number(totals.runsCleared())}</dd></div>
                <div><dt>참여 인원</dt><dd>${Fmt.number(totals.players())}</dd></div>
            </dl>
        </div>
        <figure class="strata" aria-label="깊이별 도달 비율">
            <div class="strata-row ground" aria-hidden="true">
                <span class="track"><span class="mid">50%</span></span>
            </div>
            @for(var zone : Names.Zone.values())
                !{var rows = descent.steps(zone);}
                @if(!rows.isEmpty())
                    <div class="stratum z-${zone.css}">
                        <p class="stratum-name"><b>${zone.label}</b><span>${zone.range}</span></p>
                        @for(var st : rows)
                            <div class="strata-row ${st.depth() == descent.halfDepth() ? "half" : ""}"
                                 title="D${st.depth()}${st.andDeeper() ? " 이상" : ""}까지 ${Fmt.number(st.reached())}판 (${Fmt.percent(st.share())})">
                                <span class="d">${st.label()}</span>
                                <span class="track"><span class="bar" style="width:${st.width()}%"></span></span>
                                <span class="pct">${Fmt.percent(st.share())}</span>
                                <span class="n">${Fmt.number(st.reached())}판</span>
                            </div>
                        @endfor
                    </div>
                @endif
            @endfor
            <p class="strata-key">
                <span><b>D7</b><span>한 판에서 내려간 층 수예요. 회차가 바뀌어도 이어서 세요.</span></span>
                <span><b>44%</b><span>그 층까지 내려간 판의 비율이에요.<span class="n-key"> 옆의 숫자는 판 수예요.</span></span></span>
            </p>
            <figcaption>
                @if(descent.halfDepth() > 0)<span><i class="half-key z-${Names.Zone.of(descent.halfDepth()).css}"></i>D${descent.halfDepth()}부터 절반 아래</span>@endif
                <span>가장 깊은 기록 D${descent.deepest()}</span>
            </figcaption>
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
