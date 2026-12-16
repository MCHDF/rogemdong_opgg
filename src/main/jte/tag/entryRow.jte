@import moe.mchdf.web.Model.Entry
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Entry entry
<a class="entry-row" href="${entry.url()}">
    <span class="pill o-${entry.outcomeCss()}">${Names.entryOutcome(entry.outcome())}</span>
    @template.tag.depth(depth = entry.maxDepth())
    <span class="runs">@if(entry.runsCleared() > 0)${entry.runsCleared()}회차@else<span class="dim">0회차</span>@endif</span>
    <span class="party">
        <span class="stack">
        @for(var m : entry.members())
            @template.tag.avatar(player = m.player(), size = 24)
        @endfor
        </span>
        <span class="party-names">@for(var m : entry.members())<span>${m.player().display()}</span>@endfor</span>
    </span>
    <span class="meta">${Fmt.duration(entry.durationMs())} · ${Fmt.ago(entry.startedAt())}</span>
</a>
