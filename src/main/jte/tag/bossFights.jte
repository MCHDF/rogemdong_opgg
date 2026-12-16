@import java.util.List
@import moe.mchdf.web.Model.BossFight
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param List<BossFight> fights
@param String empty
@if(fights.isEmpty())
    <p class="dim card pad">${empty}</p>
@else
    <div class="list">
        @for(var f : fights)
            <a class="entry-row boss-fight" href="/entries/${f.entryId()}">
                <span class="pill r-${f.result()}">${Names.fightResult(f.result())}</span>
                @template.tag.depth(depth = f.depth())
                <span class="runs">${f.run()}회차 ${f.floor()}층@if(f.awakened()) <span class="awakened">각성</span>@endif</span>
                <span class="party">
                    <span class="stack">@for(var p : f.party())@template.tag.avatar(player = p, size = 24)@endfor</span>
                    <span class="party-names">@for(var p : f.party())<span>${p.display()}</span>@endfor</span>
                </span>
                <span class="meta"><b>${Fmt.clock(f.durationMs())}</b><span class="ago"> · ${Fmt.ago(f.startedAt())}</span></span>
            </a>
        @endfor
    </div>
@endif
