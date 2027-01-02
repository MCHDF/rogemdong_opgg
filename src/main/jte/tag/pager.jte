@import java.util.function.IntFunction
@import moe.mchdf.web.Model
@param int page
@param int pages
@param IntFunction<String> link
@if(pages > 1)
    <nav class="pager" aria-label="페이지">
        @if(page > 1)<a href="${link.apply(page - 1)}" rel="prev">이전</a>@else<span class="off">이전</span>@endif
        @for(int n : Model.pageNumbers(page, pages))
            @if(n == 0)<span class="gap">…</span>
            @elseif(n == page)<span class="on" aria-current="page">${n}</span>
            @else<a href="${link.apply(n)}">${n}</a>@endif
        @endfor
        @if(page < pages)<a href="${link.apply(page + 1)}" rel="next">다음</a>@else<span class="off">다음</span>@endif
    </nav>
@endif
