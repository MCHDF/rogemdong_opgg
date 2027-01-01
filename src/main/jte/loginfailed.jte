@import moe.mchdf.web.Model.Viewer
@param Viewer viewer
@template.layout(viewer = viewer, title = "로그인 실패", nav = "", content = @`
    <section class="empty">
        <h1>로그인하지 못했어요</h1>
        <p>디스코드에서 확인을 마치지 못했어요. 잠시 뒤에 다시 시도해 주세요.<br>기록은 로그인하지 않아도 모두 볼 수 있어요.</p>
        <div class="empty-actions">
            <a class="btn" href="${viewer.loginUrl()}" rel="nofollow">다시 로그인</a>
            <a class="back-btn" href="${viewer.here()}">보던 페이지로</a>
        </div>
    </section>
`)
