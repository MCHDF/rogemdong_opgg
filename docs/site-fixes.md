# 사이트 점검 결과: 버그와 개선점

2027-01-02에 https://rogem.mchdf.moe 와 이 저장소를 점검하고 적은 것이다. **1~9번은 고쳤고 10~17번이 남았다.** 다음 작업자(또는 다른 Claude 세션)가 이 문서만 보고 이어서 고칠 수 있도록 썼다.

- 줄 번호는 `main`의 `be6096c` 기준이다. 이후 바뀌었으면 인용한 코드로 찾는다.
- 비교한 플러그인은 [MCUtil-26.3](https://github.com/MCHDF/MCUtil-26.3) `031347a`(1.4.0)다. 라이브 서버도 이 버전이다.
- 코드가 적힌 항목은 임시 복사본에 넣어 빌드하고 동작을 확인했다. 시험하지 않은 것은 그렇게 적었다.
- 아래에서 파일 이름만 적은 것은 `src/main/java/moe/mchdf/web/`(`.java`), `src/main/jte/`(`.jte`), `src/main/resources/static/`(`style.css`, `boss-viewer.html`)에 있다.

## 할 일

라이브 사이트에서 보이던 버그, 급한 순서다. 라이브에는 배포한 뒤에 반영된다.

- [x] 1. 파워업 2종이 영어 id로 나온다
- [x] 2. 휴대폰에서 판 상세 페이지의 표가 잘린다
- [x] 9. 휴대폰의 파워업 표에서 평균 깊이와 귀환율이 보이지 않는다
- [x] 3. 보스 정보가 플러그인보다 오래됐다
- [x] 4. 플레이어 검색에서 `_`와 `%`가 아무 글자로 처리된다
- [x] 5. 없는 주소에서 사이트의 404 화면이 나오지 않는다

아직 라이브 기록에는 없고 로컬에서 재현한 버그다.

- [x] 6. 새 보스 공허의 여왕이 사이트에 없다
- [x] 7. 플레이어 페이지의 그래프와 표가 다르다
- [x] 8. 마지막 이름이 같은 계정이 둘이면 한 명의 페이지를 열 수 없다

개선점이다.

- [ ] 10. 파비콘이 없다
- [ ] 11. 목록의 날짜에 연도가 없다
- [ ] 12. 내용 없는 제목과 빈 상자
- [ ] 13. 글자와 간격
- [ ] 14. "어제"가 그저께를 가리킬 수 있다
- [ ] 15. 링크 미리보기가 모든 페이지에서 같다
- [ ] 16. 공개 데모가 옛 버전이다
- [ ] 17. 급하지 않은 것들

[사이트 주인이 정한 것](#사이트-주인이-정한-것) 세 가지도 반영했다.

## 고친 결과

본문의 방법과 다르게 고친 곳이다. 이름이나 표현만 다른 것은 적지 않았다.

- **1번**: 부활의 맹세(`revive_oath`) 설명에도 빠진 조건("층마다 1번, 나에게는 안 돼요")을 더했다.
- **2·9번**: 부록 A의 CSS는 쓰지 않았다. 모든 표의 다섯째 칸부터 숨기던 규칙을 없애고, 템플릿에서 칸마다 클래스로 정한다. 같은 규칙 때문에 값이 숨거나 잘리던 랭킹, 플레이어 목록, 플레이어의 보스 표도 함께 고쳤다.
  - `hide-sm`: 휴대폰에서 숨기는 칸.
  - `only-sm`: 휴대폰에서만 보이는 줄. 숨긴 칸의 값을 다른 칸에 적을 때 쓴다.
  - `fit`: 이름이 들어가는 칸. 남는 폭을 쓰고, 이름이 넘치면 말줄임표로 끝난다.
- **3번**: 보스의 범위를 "주로 D1~2", "주로 D3~4", "주로 D5~", "3회차부터"로 적었다. 1·2회차에는 D2부터 10% 확률로 한 구간 깊은 보스가 나온다(플러그인 `BossModule.pick`). 라이브에서도 `/entries/16`의 D2에 늪지 마녀, `/entries/13`의 D3에 송곳니 대사제가 나왔다.
- **6번**: `hasViewer()` 대신 `Boss.drawn()`을 두었다. 샘플 데이터도 이것으로 공허의 여왕을 뺀다.
- **8번**: 지금 다른 계정이 그 이름을 쓰고 있으면, 옛 계정으로 가는 링크는 UUID 주소로 만든다(`Stats.PLAYER_COLUMNS`). 본문처럼 순서만 바꾸면 옛 계정의 이름을 눌러도 다른 사람의 페이지가 열린다.
- **목록에 없던 것**: 랭킹 1~3위 줄이 머리말과 같은 클래스 `top`을 써서, 스크롤하면 메뉴를 덮었다. 줄에서 그 클래스를 뺐다.

샘플 데이터에 부록 B를 더해 고치기 전과 비교했다.

- 22개 페이지를 320~1280px의 26개 폭에서 쟀을 때 넘치는 표와 잘린 보스 이름이 없었다. 아주 넓은 16자 이름이 모인 파티가 있을 때만 981~1040px의 랭킹 표가 넘친다(원래도 그랬다).
- 내부 링크가 모두 200이고, 플레이어 링크는 모두 그 사람의 페이지를 연다.
- 보스 13종의 모든 패턴에 오류가 없고, 회오리 술사 말고는 플레이어가 뜨는 높이가 그대로다.
- 샘플 데이터 만들기와 데모 내보내기도 된다. 공개 데모(16번)는 새로 만들지 않았다.

---

## 버그

모두 고쳤다. 아래는 고치기 전에 쓴 설명 그대로이고, 다르게 고친 곳은 [고친 결과](#고친-결과)에 있다.

### 1. 파워업 2종이 영어 id로 나온다

플러그인에는 파워업이 35종인데 `Names.java`에는 33종이다. 2026년 12월 16일에 추가된 `overcharge`(과충전)와 `sonic_reach`(멀리 울림)가 빠졌다(플러그인 `16cc972`).

- `/powers` 맨 아래에 "공격" 묶음이 한 번 더 생기고, `sonic_reach`의 평균 개수가 `3.0 / 1`로 나온다.
- `/entries/4`, `/entries/6`, `/entries/8`의 파워업에도 id가 그대로 나온다.
- 날랜 손의 설명이 틀렸다. 같은 커밋에서 공명포 효과가 없어졌다. 긴 팔, 가시, 수호 결속은 중요한 조건이 빠져 있다.

`Names.java`의 149, 150, 154, 170행을 바꾸고, 167행(`resonant_burst`) 다음에 두 줄을 넣는다.

```java
power("quick_hands", "날랜 손", Category.ATTACK, Rarity.COMMON, 4, null, "근접 무기 공격 속도 +10%. 활·공명포에는 효과가 없어요");
power("long_reach", "긴 팔", Category.ATTACK, Rarity.COMMON, 3, null, "근접 공격 사거리 +0.5블록. 활·공명포에는 효과가 없어요");
power("thorns", "가시", Category.DEFENSE, Rarity.COMMON, 3, null, "근접 공격을 받으면 받은 피해의 40%를 되돌려요. 보스에게는 절반");
power("guardian_bond", "수호 결속", Category.PARTY, Rarity.RARE, 1, null, "8블록 안 파티원이 받는 피해의 15%를 대신 받아요. 내가 받는 피해 -10%");

// resonant_burst 다음, tidal 앞
power("overcharge", "과충전", Category.WEAPON, Rarity.COMMON, 4, "resonance", "다 찬 뒤에도 0.5초 더 모으면 피해 최대 +25%");
power("sonic_reach", "멀리 울림", Category.WEAPON, Rarity.COMMON, 4, "resonance", "공명포 사거리 +3블록");
```

`README.md:235`의 "파워업 33종"도 "35종"으로 바꾼다. 이미 있는 33종의 이름·분류·등급·최대 개수·무기와 조합 6종은 플러그인과 같다.

**확인**: `/powers`에 "35종"이 나오고, "공격" 묶음이 하나이며, 영어 id가 없다.

### 2. 휴대폰에서 판 상세 페이지의 표가 잘린다

- 파티 표가 화면보다 넓어 마지막 무기가 잘린다. `body`가 `overflow-x: clip`이라 옆으로 밀 수도 없다. 라이브 18판 중 폭 360px에서 7판, 375px에서 5판이 그렇다. 가장 심한 `/entries/6`은 360px에서 29px 넘친다.
- 쓰러짐과 보상은 640px 이하에서 숨겨진다. `style.css:511`이 모든 표의 다섯째 칸부터 숨기기 때문이다. 휴대폰에서는 보상을 볼 방법이 없다.
- 층별 보스의 이름도 잘린다. `/entries/6`은 360px에서 8개 중 6개다.
- 플레이어 페이지의 판 기록 표는 344px 이하와 641~660px에서 넘친다. `/players`도 이름이 길면 360px 이하에서 넘친다.

고치는 방법:

1. `entry.jte:27`의 `<table class="table card">`에 클래스 `party-table`을 더한다.
2. `players.jte:15`의 `<table class="table card">`에 클래스 `players-table`을 더한다.
3. [부록 A](#부록-a-휴대폰용-css)의 CSS를 `style.css` 맨 끝에 넣는다. 파티원 한 명을 두 줄로 보여 주고, 숨기는 칸이 없어진다.

**확인**: 이 CSS를 입힌 라이브 18판과 플레이어 4명의 페이지를 320~721px의 11개 폭에서 쟀을 때 넘치는 표와 잘린 보스 이름이 없었다.

### 3. 보스 정보가 플러그인보다 오래됐다

**심연 보스가 나오는 때.** 플러그인 `d96d7ea`부터 `BossModule.pick`은 3회차부터 깊이와 상관없이 심연 보스를 고르고, 1·2회차에는 D9 이상이어도 깊은 곳 보스를 고른다. 한 회차가 3~5층이라 3회차는 D7~D11에서 시작한다. `/entries/6`에도 심연의 파수꾼이 D7, 검은 성의 기사가 D8에 있다. 그런데 보스 페이지와 재생기는 아직 "심연 D9~"라고 적는다.

`Names.Zone.range`는 깊이 필터와 홈 차트도 쓰므로 그대로 두고, `Zone` 안에 보스용 범위를 따로 만든다.

```java
/** Where the bosses of this zone come from: BossModule.pick of the plugin goes by the run from the third on. */
public String bossRange() {
    return switch (this) {
        case DEEP -> "D5~";
        case ABYSS -> "3회차부터";
        default -> range;
    };
}
```

- `boss.jte:11`: `${b.zone().range}`를 `${b.zone().bossRange()}`로 바꾼다.
- `boss-viewer.html:139`: `d:'D5~8'`을 `d:'D5~'`로 바꾼다.
- `boss-viewer.html:140`: `d:'D9~'`를 `d:'3회차부터'`로 바꾼다.

**회오리 술사의 바람.** 플러그인 `cc9a238`(12월 31일)부터 바람이 플레이어를 높이 띄우지 않는다. 회오리 기둥은 옆으로 밀고(`PILLAR_PUSH` 0.6, `LIFT` 0.3), 빨아들이기의 폭발은 조금만 띄우고(`LIFT` 0.3), 바람 탄은 바닥을 따라서만 민다(`DungeonManager.onGust`). 재생기는 예전 값이라 플레이어가 5블록 넘게 뜬다.

| `boss-viewer.html` | 지금 | 바꿀 것 |
|---|---|---|
| 474행 | `플레이어를 띄워 올리는 회오리 기둥` | `플레이어를 밀어내는 회오리 기둥` |
| 479행 | `if(e.entity){e.entity.vy=.5}` | `if(e.entity)f.knock(e.entity,e.at,.5,0)` |
| 484행 | `q.vy=.95` | `f.knock(q,p,.6,.3)` |
| 493행 | `위로 띄움(1.5초마다)` | `밀어냄(1.5초마다)` |
| 495행 | `f.knock(q,m,1,.5)` | `f.knock(q,m,1,.3)` |

바람 탄이 미는 세기 `.5`는 바닐라가 정하는 값이라 플러그인에 숫자가 없다. 눈으로 맞춘 값이다.

**확인**: 고친 재생기에서 플레이어가 뜨는 높이는 0.7블록이었고, 보스 13종의 모든 패턴을 돌려 오류가 없었다. 다른 12종의 패턴 파일은 재생기를 만든 뒤 바뀌지 않았다.

### 4. 플레이어 검색에서 `_`와 `%`가 아무 글자로 처리된다

`/players?q=_`와 `/players?q=%25`가 플레이어를 모두 보여 준다. 마인크래프트 이름에는 `_`가 흔해서 엉뚱한 사람이 섞인다. `Stats.players()`가 `LIKE`를 쓰기 때문이다. 전적 페이지의 이름 필터(`Stats.java:109-113`)는 이미 `instr`로 피해 놓았다.

`Stats.java:233`의 `String like = …` 줄을 지우고, 240행의 조건과 243행 끝의 인자를 바꾼다.

```java
                WHERE ? = '' OR instr(lower(p.name), lower(?)) > 0 OR instr(lower(p.nick), lower(?)) > 0
```

```java
                        rs.getLong("last_played")), query, query, query);
```

**확인**: `_`로 찾으면 이름이나 닉네임에 `_`가 있는 사람만 나온다. 한 명뿐이면 그 사람의 페이지로 넘어간다(원래 동작, `App.java:204`).

### 5. 없는 주소에서 사이트의 404 화면이 나오지 않는다

`/nope`처럼 경로가 없는 주소는 흰 바탕에 `Endpoint GET /nope not found`만 나온다. `App.java:83` 다음에 넣는다(`import io.javalin.http.NotFoundResponse;`).

```java
// Only an address without a route ends here: the pages that find no record answer on their own.
config.routes.exception(NotFoundResponse.class, (e, ctx) -> app.notFound(ctx, "주소가 바뀌었거나 없는 페이지예요."));
```

`routes.error(404, …)`는 쓰지 않는다. "그런 판은 없어요." 화면과 얼굴 이미지의 빈 404까지 덮어쓴다.

**확인**: `/nope`은 404와 사이트 화면, `/entries/999999`는 "그런 판은 없어요.", 없는 얼굴 이미지(`/heads/abc.png`)는 그대로 빈 404다.

### 6. 새 보스 공허의 여왕이 사이트에 없다

플러그인 `ed1f25d`(2027년 1월 1일)에서 추가됐다. 3회차부터 그 회차의 마지막 층에 나오고, 파티 모두의 모드가 이 보스를 그릴 수 있어야 한다(플러그인 `BossModule.java:342`).

누가 만나면 판 페이지에 `void_queen`이 그대로 나오고, `/bosses/void_queen`은 404이며, 보스 도감에도 없다. 플레이어 페이지의 "보스 처치" 숫자도 보스별 표의 합과 달라진다.

1. `Names.java:63` 다음에 넣는다.

   ```java
   boss("void_queen", "공허의 여왕", Zone.ABYSS);
   ```

2. `bosses.jte:9`의 `층 보스 13종`을 `층 보스 ${bosses.size()}종`으로 바꾼다.
3. 재생기에는 이 보스가 없고, 모르는 id를 받으면 늪의 사수를 연다. 보스 페이지의 재생기 자리를 안내문으로 바꾼다. `Names.java:45`의 `Boss`에 메서드를 넣고, `boss.jte:26-28`의 세 줄을 `@if`로 감싼다.

   ```java
   /** 공허의 여왕 is drawn by the mod: the pattern viewer has no port of her fight. */
   public boolean hasViewer() {
       return !id.equals("void_queen");
   }
   ```

   ```html
   @if(b.hasViewer())
       <%-- 지금의 26~28행 --%>
   @else
       <h2 class="section-title" id="patterns">패턴</h2>
       <p class="dim card pad">MCUtil 모드가 직접 그리는 보스라 패턴 뷰어가 없어요. 3회차부터 마지막 층에서, 파티 모두에게 모드가 있어야 만날 수 있어요.</p>
   @endif
   ```

4. `tools/demo/export.py:44-46`의 보스 목록에 `void_queen`을 더한다(시험하지 않음).
5. `SampleData.java:207-209`는 구간만 보고 보스를 골라서, 그대로 두면 샘플에서 공허의 여왕이 아무 층에나 나온다. 후보에서 뺀다(시험하지 않음).

### 7. 플레이어 페이지의 그래프와 표가 다르다

"최근 N판 깊이" 그래프는 파티의 깊이와 결과를, 아래 표는 본인의 것을 쓴다. 먼저 나간 사람은 그래프에 D11 귀환, 표에 D2 포기로 나온다. `player.jte`를 바꾼다.

18행:

```java
  int maxDepth = Math.max(1, profile.bestDepth());
```

46~49행:

```html
                @for(var e : history)
                    !{var me = e.members().stream().filter(m -> m.player().uuid().equals(p.uuid())).findFirst().orElseThrow();}
                    <a href="${e.url()}" class="h-bar r-${me.result() == null ? "live" : me.result()}" style="--v:${Math.max(6, Math.round(100.0 * me.depth() / maxDepth))}%"
                       title="D${me.depth()} · ${Names.playerResult(me.result())} · ${Fmt.dateTime(e.startedAt())}"></a>
                @endfor
```

51행:

```html
            <p class="legend"><span class="r-return">귀환</span><span class="r-dead">사망</span><span class="r-gave_up">포기·이탈</span></p>
```

### 8. 마지막 이름이 같은 계정이 둘이면 한 명의 페이지를 열 수 없다

누가 이름을 바꾼 뒤 다른 사람이 그 옛 이름을 쓰면, 첫 사람이 다시 접속할 때까지 둘의 `players.name`이 같다. `Stats.findPlayer()`에 순서가 없어서 둘 다 먼저 저장된 계정의 페이지로 연결된다.

`Stats.java:247`의 SQL 끝에 `ORDER BY last_seen DESC`를 붙인다. 지금 그 이름을 쓰는 계정이 열리고, 옛 계정은 `/players/{uuid}`로 열 수 있다.

```java
        return db.one("SELECT uuid, name, nick FROM players WHERE name = ? COLLATE NOCASE OR uuid = ? ORDER BY last_seen DESC",
```

### 9. 휴대폰의 파워업 표에서 평균 깊이와 귀환율이 보이지 않는다

`/powers`의 두 칸이 640px 이하에서 숨겨진다. "평균 깊이"나 "귀환율"로 정렬해도 그 값을 볼 수 없다. 조합 표에서는 귀환율이 숨겨진다. 템플릿은 `hide-sm`을 붙인 칸만 숨기려 했지만, 2번과 같은 `style.css:511`이 나머지도 숨긴다.

`powers.jte:57`의 `<table class="table card">`에 클래스 `combo-table`을 더하고 [부록 A](#부록-a-휴대폰용-css)의 CSS를 넣는다. 휴대폰에서는 보유율 막대를 빼고 보유율, 평균 깊이, 귀환율의 숫자를 보여 준다.

---

## 개선점

### 10. 파비콘이 없다

`/favicon.ico`가 404이고 링크 태그도 없다. 머리말의 로고와 같은 그림으로 `src/main/resources/static/favicon.svg`를 만든다.

```svg
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 8 8" shape-rendering="crispEdges"><path fill="#5fae4e" d="M0 0h8v2H0z"/><path fill="#7a5537" d="M0 2h8v1H0z"/><path fill="#6fd08c" d="M0 3h6v2H0z"/><path fill="#4fc3e8" d="M0 5h4v2H0z"/><path fill="#ff5f7e" d="M0 7h2v1H0z"/></svg>
```

`layout.jte:16` 앞에 넣는다. 따로 열리는 `boss-viewer.html`과 데모 틀 `tools/demo/shell.html`에도 넣으면 좋다(시험하지 않음).

```html
    <link rel="icon" href="${Assets.url("/favicon.svg")}" type="image/svg+xml">
```

### 11. 목록의 날짜에 연도가 없다

지금 기록은 모두 2026년 것인데 "12월 17일 01:25"로만 나온다. 올해가 아니면 시각 대신 연도를 보여 준다. 판 상세 페이지에는 연도와 시각이 모두 나온다.

`Fmt.java:15`의 `DATE_TIME` 다음에 형식을 더하고, 18~20행의 `dateTime`을 바꾼다.

```java
    /** Another year's entry: the year instead of the time. */
    private static final DateTimeFormatter OTHER_YEAR = DateTimeFormatter.ofPattern("yyyy년 M월 d일");

    public static String dateTime(long millis) {
        ZonedDateTime at = Instant.ofEpochMilli(millis).atZone(KST);
        return (at.getYear() == ZonedDateTime.now(KST).getYear() ? DATE_TIME : OTHER_YEAR).format(at);
    }
```

`style.css:609`의 마지막 칸 `104px`도 `116px`로 넓힌다. 그대로 두면 넓은 화면의 전적 목록에서 날짜가 칸을 넘는다.

### 12. 내용 없는 제목과 빈 상자

보스를 만나지 못한 판(`/entries/2`, 4, 5, 8, 9, 11)에는 "층별 보스" 제목만 있다. `entry.jte:86` 다음에 넣는다.

```html
    @if(fights.isEmpty() && !entry.inProgress())
        <p class="dim card pad">보스를 만나기 전에 끝난 판이에요.</p>
    @endif
```

`/rankings?size=3`과 `size=4`에는 "개인 최고 깊이" 아래에 빈 상자가 나온다. `rankings.jte:56` 다음에 넣는다.

```html
                @if(bests.isEmpty())<li class="dim">아직 기록이 없어요</li>@endif
```

기록이 하나도 없을 때 `/players`는 `""에 맞는 플레이어가 없어요.`라고 적는다. `players.jte:13`을 바꾼다.

```html
        <p class="dim card pad">@if(q.isEmpty())아직 기록이 없어요.@else"${q}"에 맞는 플레이어가 없어요.@endif</p>
```

### 13. 글자와 간격

| 문제 | 고치는 방법 |
|---|---|
| 홈 차트에서 심연이 한 줄이면 "D9~"가 띠 밖으로 나온다 | `style.css:189`의 `.stratum`에 `align-content: center; min-height: 44px;`를 더한다 |
| `/players`의 제목과 검색창이 붙어 있다 | `style.css:96`의 `.search.big`을 `margin: 20px 0;`으로 바꾼다 |
| 진행 중인 판이 "19분 10초 째 진행 중"으로 나온다 | `entry.jte:21`의 `@if(entry.inProgress()) 째`에서 `째` 앞의 빈칸을 뺀다 |
| 휴대폰에서 "시작"이 "시"와 "작"으로 나뉘어 줄이 바뀐다 | `style.css:49` 다음에 `word-break: keep-all; overflow-wrap: break-word;`를 더한다 |

### 14. "어제"가 그저께를 가리킬 수 있다

`Fmt.ago()`는 24~48시간 전을 모두 "어제"라고 한다. `Fmt.java:32`에서 시간이 아니라 날짜로 센다.

```java
        long days = ChronoUnit.DAYS.between(Instant.ofEpochMilli(millis).atZone(KST).toLocalDate(), ZonedDateTime.now(KST).toLocalDate());
```

### 15. 링크 미리보기가 모든 페이지에서 같다

디스코드에 링크를 붙이면 어느 페이지든 같은 설명이 나오고 이미지가 없다. `layout.jte:6` 다음에 기본값이 있는 `description`을 두고, 15행의 `content`에서 쓴다.

```html
@param String description = "로겜동 서버 던전의 판 기록, 랭킹, 보스 기록"
```

```html
    <meta property="og:description" content="${description}">
```

페이지에서는 `nav` 다음에 넘긴다. 예를 들어 `entry.jte:10`에서는 이렇게 쓴다.

```java
description = "D" + entry.maxDepth() + " · " + entry.runsCleared() + "회차 클리어 · " + Names.entryOutcome(entry.outcome())
```

`og:image`는 절대 주소가 필요해서 `SITE_URL`을 함께 써야 한다(시험하지 않음).

### 16. 공개 데모가 옛 버전이다

https://mchdf.github.io/rogemdong_opgg/ 은 12월 16일에 만든 것이라 전적 메뉴가 없고, 홈에 옛 최근 판 목록이 남아 있다. 위의 것을 고친 뒤 README의 "다시 만들기" 절차로 새로 만든다. `docs/demo/pages.json`이 15MB라 다른 수정과 커밋을 나누는 편이 보기 좋다.

### 17. 급하지 않은 것들

- **재생기의 인원**: 파티는 4명까지인데 3명까지만 놓을 수 있다. `boss-viewer.html`의 791행과 850행 자리 목록 끝에 `{x:5.5,z:14}`를 더하고, 814행의 `[1,2,3]`을 `[1,2,3,4]`로 바꾼다. 4명으로 모든 패턴을 돌려 오류가 없었다.
- **귀환율**: 분모에 진행 중인 판도 들어간다(`Stats.java:235`, `Stats.java:253`). `/powers`처럼 끝난 판만 세려면 `COUNT(ep.result)`를 쓴다(시험하지 않음).
- **얼굴 이미지 캐시**: 앱은 `max-age=600`을 보내는데 라이브 응답은 `max-age=14400`이다. Cloudflare의 Browser Cache TTL이 바꾸는 것으로 보인다. "Respect Existing Headers"로 두면 바뀐 스킨이 빨리 보인다. 코드가 아니라 Cloudflare 설정이다.
- **표의 링크**: 랭킹과 플레이어의 판 기록은 깊이 배지만 판으로 연결된다(`rankings.jte:39`, `player.jte:119`). 줄 전체가 눌리면 편하다(시험하지 않음).
- **보안 헤더**: 없지만, 로그인 쿠키가 이미 `HttpOnly`와 `SameSite=Lax`라 급하지 않다. `App.java:74` 앞에 아래를 넣는다. 보스 페이지가 재생기를 iframe으로 넣으므로 `'none'`이나 `DENY`는 쓰면 안 된다.

  ```java
  config.routes.before(ctx -> ctx.header("X-Content-Type-Options", "nosniff").header("Content-Security-Policy", "frame-ancestors 'self'"));
  ```

- **이름표가 다시 어긋나는 것**: `Names.java`는 손으로 옮긴 것이라 플러그인에 파워업이 늘면 1번이 또 생긴다. 모르는 id를 "공격"에 넣지 말고(`Names.java:185`) 따로 묶거나, 플러그인의 `PowerType`·`BossType`과 비교하는 스크립트를 두면 바로 알 수 있다(시험하지 않음).

---

## 사이트 주인이 정한 것

세 가지 모두 추천한 쪽으로 정해 반영했다.

1. **랭킹의 동률: (가)로 정했다.** 고치기 전의 규칙은 깊이, 클리어한 회차, 짧은 시간 순이었다. 회차를 하나도 못 깬 판끼리는 빨리 끝난 쪽이 위라서, 5초 만에 포기한 판 #5가 D1 중에서 가장 높았다(전체 10위). `Stats.java:136`(랭킹), `Stats.java:83`(홈의 인원별 최고 기록), `rankings.jte:13`의 설명을 함께 바꿨다. (가)와 (나)의 SQL은 두 곳 모두에서 돌려 봤다.
   - (가) 깊이와 회차가 같으면 포기한 판을 뒤로 보낸다. 시간 앞에 `e.outcome = 'abandon'`을 넣는다. 빠지는 기록이 없어서 이쪽을 추천한다.
   - (나) 깬 회차가 없으면 시간을 비교하지 않는다. 시간 자리에 `CASE WHEN e.runs_cleared > 0 THEN e.ended_at - e.started_at END`를 쓴다.
   - (다) 포기한 판을 랭킹에서 뺀다.
2. **같은 판에서 같은 깊이까지 간 두 사람: 공동 순위로 정했다.** 개인 최고 깊이에서 2위와 3위로 갈렸다(둘 다 판 #6의 D8). 이제 회차까지 같으면 같은 순위이고, 다음 순위는 그만큼 건너뛴다.
3. **공허의 여왕 재생기: 안내문만 두기로 했다.** 모드가 그리는 싸움이라 재생기로 옮기는 것은 따로 큰 작업이다(플러그인 `BossVoidQueen.java` 651줄).

## 이상이 없던 것

다시 볼 필요는 없다.

- 내부 링크 189개가 모두 200이고, 가장 느린 것이 0.65초였다.
- 홈 통계, 깊이 차트, 보스별 처치율과 최단 기록이 18판을 다시 계산한 값과 같다. 평균값은 비교하지 않았다.
- 11개 페이지를 5개 화면 크기로 열었을 때 스크립트 오류가 없었다. 전적 필터, 이름 필터, 뒤로 가기, 새로고침 버튼도 정상이다.
- 라이브의 재생기로 보스 13종의 모든 패턴·페이즈·각성 조합을 돌려 오류가 없었다.
- 로컬에서 잘못된 id, 쪽 번호, 경로 등 49개 주소를 열어도 500 오류가 없었고, 이름과 검색어의 HTML은 이스케이프된다.
- 관리자의 판 제거(로컬): 로그인, 권한, Origin, 쿠키 서명을 모두 확인하고 사본도 남긴다.
- `dungeon.db`가 없으면 503 안내가, 비어 있으면 정상 페이지가 나온다.
- 스키마와 파워업 출처 이름은 플러그인과 같다.

## 확인하지 못한 것

- 디스코드 로그인을 끝까지 하는 것
- 라이브에서의 판 제거(실제 기록을 지우게 되므로 일부러 하지 않았다)
- 실제 휴대폰, Safari, Firefox(크기는 Chromium에서 흉내 냈다)

---

## 부록 A. 휴대폰용 CSS

**쓰지 않았다.** 2번과 9번은 다른 방법으로 고쳤다([고친 결과](#고친-결과)).

```css
/* ---- phones and narrow tablets: nothing is cut off or left out of the tables ---- */
@media (max-width: 720px) {
    .table th, .table td { padding-left: 8px; padding-right: 8px; }
    /* A party member takes two lines: name, result and depth, then the weapon, the downs and the rewards. */
    .party-table, .party-table tbody { display: block; }
    .party-table thead { display: none; }
    .party-table tr { display: flex; flex-wrap: wrap; align-items: center; gap: 8px 10px; padding: 12px 14px; }
    .party-table tr + tr { border-top: 1px solid var(--line); }
    .party-table td, .party-table td:nth-child(n+5) { display: block; padding: 0; border: 0; text-align: left; }
    .party-table td:first-child { flex: 1 1 calc(100% - 140px); overflow: hidden; }
    .party-table td:nth-child(5)::before { content: "쓰러짐 "; color: var(--dim); }
    .party-table .reward { margin-left: 0; }
}
@media (max-width: 640px) {
    .players-table td:first-child { width: 100%; max-width: 0; }
    .players-table .player { max-width: 100%; }
    .players-table .player > span:last-child { overflow: hidden; text-overflow: ellipsis; }
    .fight { gap: 8px; padding: 10px 12px; }
    .fight .floor, .fight-result, .fight .num { width: auto; }
    /* The power-up tables hide only their .hide-sm columns, so what a list is sorted by can be seen. */
    .power-table :is(th, td):nth-child(n+5):not(.hide-sm), .combo-table :is(th, td):nth-child(n+5) { display: table-cell; }
    .power-table .rate { grid-template-columns: 1fr; min-width: 44px; }
    .power-table .rate .bar { display: none; }
}
@media (max-width: 340px) { .fight .floor { display: none; } }
```

## 부록 B. 재현용 데이터

라이브에 없는 경우(6, 7, 8, 12, 13번)를 로컬에서 보려면 샘플 DB에 세 판을 더한다.

```bash
./gradlew seed
python3 - <<'PY'
import sqlite3
db = sqlite3.connect("dungeon.db")
db.executescript("""
INSERT INTO players (uuid, name, last_seen) VALUES
  ('00000000-aaaa-0000-0000-000000000001', 'SameName', (strftime('%s','now') - 7776000) * 1000),
  ('00000000-bbbb-0000-0000-000000000002', 'SameName', strftime('%s','now') * 1000);
INSERT INTO entries (id, started_at, ended_at, party_size, outcome, runs_cleared, max_depth) VALUES
  (9001, (strftime('%s','now') - 7200) * 1000, (strftime('%s','now') - 3600) * 1000, 2, 'return', 3, 11),
  (9002, (strftime('%s','now') - 1150) * 1000, NULL, 1, NULL, 0, 1),
  (9003, (strftime('%s','now') - 34560000) * 1000, (strftime('%s','now') - 34559940) * 1000, 1, 'abandon', 0, 1);
INSERT INTO entry_players (entry_id, uuid, result, depth, runs_cleared) VALUES
  (9001, '00000000-aaaa-0000-0000-000000000001', 'gave_up', 2, 0),
  (9001, '00000000-bbbb-0000-0000-000000000002', 'return', 11, 3),
  (9002, '00000000-bbbb-0000-0000-000000000002', NULL, 1, 0),
  (9003, '00000000-aaaa-0000-0000-000000000001', 'gave_up', 1, 0);
INSERT INTO boss_fights VALUES (9001, 11, 3, 3, 'void_queen', 1, 1, 'kill', (strftime('%s','now') - 4000) * 1000, 200000);
INSERT INTO entry_powers VALUES
  (9001, '00000000-bbbb-0000-0000-000000000002', 1, 1, 'overcharge', 'floor', (strftime('%s','now') - 7000) * 1000),
  (9001, '00000000-bbbb-0000-0000-000000000002', 2, 1, 'sonic_reach', 'floor', (strftime('%s','now') - 6900) * 1000);
""")
PY
./gradlew run    # http://localhost:7070
```

| 주소 | 지금 | 고친 뒤 |
|---|---|---|
| `/entries/9001` | `void_queen`, `overcharge`, `sonic_reach` | 공허의 여왕, 과충전, 멀리 울림 |
| `/bosses/void_queen` | 404 | 보스 페이지와 안내문 |
| `/players/SameName` | 최고 깊이 D2(옛 계정) | 최고 깊이 D11 |
| `/players/00000000-aaaa-0000-0000-000000000001` | 그래프는 D11 귀환, 표는 D2 포기 | 둘 다 D2 포기 |
| `/entries/9002` | "… 째 진행 중" | "…째 진행 중" |
| `/entries/9003` | "층별 보스" 아래가 비어 있음 | 안내문 |

클라우드 세션에서 빌드할 때 Maven Central이 429를 주면 동시 요청을 줄이고 다시 시도하게 한다.

```bash
./gradlew installDist --max-workers=2 -Dorg.gradle.internal.repository.max.retries=8 -Dorg.gradle.internal.repository.initial.backoff=1500
```
