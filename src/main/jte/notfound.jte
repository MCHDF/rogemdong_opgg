@import moe.mchdf.web.Model.Viewer
@param Viewer viewer
@param String message
@template.layout(viewer = viewer, title = "없는 페이지", nav = "", content = @`
    <section class="empty">
        <h1>여기엔 아무것도 없어요</h1>
        <p>${message}</p>
        <a class="btn" href="/">홈으로</a>
    </section>
`)
