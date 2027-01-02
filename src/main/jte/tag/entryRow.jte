@import moe.mchdf.web.Model.Entry
@import moe.mchdf.web.Model.EntryFilter
@import moe.mchdf.web.Names
@import moe.mchdf.web.Fmt
@param Entry entry
@param EntryFilter filter
<a class="entry-row log" href="${entry.url()}">
    <span class="pill o-${entry.outcomeCss()}">${Names.entryOutcome(entry.outcome())}</span>
    @template.tag.depth(depth = entry.maxDepth())
    <span class="runs ${entry.runsCleared() == 0 ? "dim" : ""}">${entry.runsCleared()}회차</span>
    <span class="party">
        <span class="stack">
        @for(var m : entry.members())
            @template.tag.avatar(player = m.player(), size = 24)
        @endfor
        </span>
        <span class="party-names">@for(var m : entry.members())<span class="${filter.names(m.player()) ? "hit" : ""}">${m.player().display()}</span>@endfor</span>
    </span>
    <span class="took">${entry.inProgress() ? Fmt.soFar(entry.durationMs()) : Fmt.duration(entry.durationMs())}</span>
    <span class="at">${Fmt.dateTime(entry.startedAt())}</span>
</a>
