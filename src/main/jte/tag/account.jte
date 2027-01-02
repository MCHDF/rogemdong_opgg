@import moe.mchdf.web.Model.*
@param Viewer viewer
<%-- The header's Discord sign-in button, or the signed-in account and its menu. --%>
@if(viewer.account() == null)
    <a class="account login" href="${viewer.loginUrl()}" rel="nofollow" aria-label="디스코드로 로그인">
        @template.tag.discord()
        <span><span class="long">디스코드 </span>로그인</span>
    </a>
@else
    !{Account me = viewer.account();}
    <details class="account">
        <summary aria-label="내 계정, ${me.name()}">
            @template.tag.face(account = me, size = 28)
            <span class="account-name">${me.name()}</span>
            <svg class="chevron" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 9l6 6 6-6" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/></svg>
        </summary>
        <div class="account-menu">
            <div class="account-me">
                @template.tag.face(account = me, size = 40)
                <div>
                    <b>${me.name()}</b>
                    @if(viewer.admin())<span class="admin-tag">관리자</span>@endif
                    <span class="dim">@template.tag.discord()<span>${me.username()}</span></span>
                </div>
            </div>
            <form action="/logout" method="post">
                <input type="hidden" name="to" value="${viewer.here()}">
                <button type="submit">
                    <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M9 4H5v16h4M15 8l4 4-4 4M19 12H9" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                    로그아웃
                </button>
            </form>
        </div>
    </details>
@endif
