@import moe.mchdf.web.Model.Viewer
@param Viewer viewer
@template.layout(viewer = viewer, title = "기록 점검 중", nav = "", content = @`
    <section class="empty">
        <h1>지금은 기록을 불러올 수 없어요</h1>
        <p>던전 기록을 읽어 오지 못했어요. 서버 점검 중이거나 아직 기록이 쌓이지 않았을 수 있어요.</p>
        <p>잠시 뒤에 다시 들어와 주세요.</p>
        <a class="btn" href="">다시 불러오기</a>
    </section>
`)
