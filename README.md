# rogemdong_opgg — 로겜동 던전 전적 사이트 (프로토타입)

[MCUtil](https://github.com/MCHDF/MCUtil-26.3) 플러그인이 쌓는 `dungeon.db`(SQLite)를 **읽기 전용**으로 열어 던전 전적을 보여 주는 웹 서버.
플러그인과 같은 Java·Gradle·HikariCP·sqlite-jdbc를 쓰고, 화면은 서버에서 렌더링한다(Javalin 7 + jte).

**데모: https://mchdf.github.io/rogemdong_opgg/** (샘플 데이터로 만든 정적 페이지)

## 실행

```bash
./gradlew seed          # 샘플 데이터로 dungeon.db 생성 (플러그인 연동 전 테스트용)
./gradlew run           # http://localhost:7070
```

배포용 묶음은 `./gradlew installDist` → `build/install/mcutil-web/bin/mcutil-web`.

| 환경 변수 | 기본값 | 설명 |
|---|---|---|
| `MCUTIL_DB` | `./dungeon.db` | 플러그인이 쓰는 DB 경로 (예: `/srv/mc/plugins/util/dungeon.db`) |
| `PORT` | `7070` | |
| `HOST` | `0.0.0.0` | 리버스 프록시 뒤라면 `127.0.0.1` |

MC 서버와 **같은 머신**에서 돌린다. 플러그인이 WAL 모드로 쓰는 동안에도 사이트는 막힘 없이 읽는다.

## 데모 (정적 페이지)

[https://mchdf.github.io/rogemdong_opgg/](https://mchdf.github.io/rogemdong_opgg/)에 공개돼 있다. `docs/demo/`는 샘플 데이터로 돌린 사이트를 통째로 긁어 만든 정적 데모라서 서버 없이 열린다.

- 공개 설정: 저장소 Settings → Pages → Source **Deploy from a branch**, Branch **`main` / `/docs`** (켜져 있음). 루트 주소는 `demo/`로 넘어간다. `main`에 푸시하면 몇 분 안에 다시 배포된다.
- 로컬에서 보기: `python3 -m http.server -d docs` 후 `http://localhost:8000/demo/` (`pages.json`을 fetch하므로 파일을 바로 열면 안 된다).
- 다시 만들기: 사이트를 띄운 상태에서
  ```bash
  ./gradlew seed && ./gradlew installDist && build/install/mcutil-web/bin/mcutil-web &
  python3 tools/demo/export.py dungeon.db docs/demo src/main/resources/static/style.css
  ```
  `tools/demo/shell.html`이 데모의 틀(메뉴·검색·해시 라우팅)이고, `export.py`가 모든 페이지·정렬·쪽 번호 조합을 `pages.json`에 담는다. 플레이어 얼굴은 데이터 URL로, 패턴 뷰어와 Three.js 묶음은 파일로 복사한다.

## 페이지

- `/` 전체 통계, 인원별 최고 기록, 최근 판, 이번 주 개인 최고 깊이
- `/rankings?size=0..4&period=week` 파티 깊이 랭킹(깊이 → 회차 → 시간), 개인 최고 깊이
- `/bosses` 보스 도감: 구간별 보스의 도전 수, 처치율, 평균·최단 처치 시간과 그 파티
- `/bosses/{id}` 보스 한 명: 인원별·각성 기록, 가장 빠른 처치와 최근 도전, 패턴 뷰어
- `/boss-viewer.html?boss={id}` 패턴 뷰어 단독 화면. 플러그인의 보스 패턴(`BossFight`·`Boss*`)을 자바스크립트로 옮긴 것이라 패턴 수치를 바꾸면 이 파일도 맞춰야 해요. `&embed`를 붙이면 머리말과 보스 목록을 숨기고 높이를 부모 창에 알려요. `&view=cctv`는 CCTV 보기, `&view=fp`는 P1의 1인칭 보기로 열어요.
- CCTV·1인칭 보기는 `static/vendor/three-viewer.min.js`(Three.js 0.187.0에서 쓰는 클래스만 esbuild로 묶은 것, MIT, `three-LICENSE.txt`)로 그려요. 둘 중 하나를 처음 누를 때만 받아요.
- `/powers?sort=category|rate|depth|return` 파워업 33종과 조합 6종: 끝난 판 중 보유율, 평균 개수, 처음 고른 깊이, 가진 판의 평균 깊이·귀환율
- `/players`, `/players/{이름}` 프로필: 깊이 추이, 무기, 자주 고른 파워업, 보스별 기록, 자주 함께한 파티원, 판 목록
- `/entries/{id}` 한 판: 파티원별 결과·무기·보상, 파워업(최종 빌드·조합·깊이별 고른 순서), 층별 보스 타임라인(진행 중인 판 포함)

## 데이터 계약 — `src/main/resources/schema.sql`

플러그인 쪽 구현 방법(훅 위치, 값 규칙, 구현 스케치, 확인 방법)은 [`docs/plugin-integration.md`](docs/plugin-integration.md)에 정리했다.

플러그인이 이 스키마로 테이블을 만들고 쓴다. 사이트는 읽기만 한다.

| 테이블 | 언제 쓰나 (플러그인 쪽) |
|---|---|
| `players` | 입장할 때 UUID·이름·닉네임 갱신. `skin`에는 스킨 PNG(접속한 플레이어의 `PlayerProfile` 텍스처 URL에서 받은 것)를 넣는다 |
| `entries` | 입장 때 한 줄 INSERT(`ended_at` NULL), 판이 끝날 때 결과·회차·최대 깊이 UPDATE |
| `entry_players` | 입장 때 INSERT, 그 플레이어가 나갈 때(`finish`) 결과·깊이·무기·보상 UPDATE |
| `boss_fights` | 보스 처치 또는 전멸 때 INSERT |
| `entry_powers` | 파워업을 하나 받을 때마다 INSERT(중첩 하나에 한 줄). `seq`는 판 안에서 그 플레이어의 1, 2, 3… |
| `entry_players.combos` | 조합이 켜지거나 꺼질 때(`PowerState.combos`가 바뀔 때) 켜진 조합 이름을 소문자로, 쉼표로 이어 UPDATE |

플러그인 구현 시 주의:
- `DungeonRun.id`는 슬롯 번호라 재사용된다 → `entries.id`(AUTOINCREMENT)를 `DungeonRun`에 따로 들고 있을 것.
- 쓰기는 `ShopStore`처럼 단일 백그라운드 스레드에서(메인 스레드 DB 입출력 금지). `PRAGMA journal_mode = WAL`.
- 판 상태는 재시작을 넘기지 않으므로, 시작 시 `ended_at IS NULL`인 판은 `abandon`으로 닫는다.
- `Names.java`의 보스·무기·단계·파워업·조합 이름표는 플러그인 `BossType`·`WeaponFamily`·`WeaponSpec`·`PowerType`·`PowerCombo`를 옮긴 것 → 하나를 추가하면 함께 고친다.
- 파워업 기록을 넣을 자리: `PowerModule`에서 고른 파워업이 `PowerState.counts`에 더해지는 곳(제단·보물방·층·회차·보스 보상의 `openPick` 선택, 상점 구매 모두). `source`는 `PickSpec.key`의 앞부분으로 정한다: `power:floor:` → `floor`, `power:run:` → `run`, `boss:` → `boss`, `treasure:` → `treasure`, `altar:` → `altar`, `secret:` → `secret`, `blessing` → `blessing`, 상점 → `shop`. `power`는 `PowerType.id`, `combos`는 `PowerCombo.name().toLowerCase()`.
- 예전 `dungeon.db`에 `entry_powers` 테이블이나 `combos` 열이 없어도 사이트는 열린다(파워업 칸만 비어 보인다). 기존 파일에는 플러그인이 `ALTER TABLE entry_players ADD COLUMN combos TEXT`를 한 번 실행해야 한다.

## 플레이어 머리

`/heads/{uuid}.png`가 `players.skin`에서 얼굴(머리 앞면 + 모자 레이어)을 잘라 64×64 PNG로 준다(`Heads.java`, 5분 캐시).
스킨이 없으면 404이고, 화면은 이름 첫 글자 아이콘으로 대체한다. 외부 스킨 서비스에 의존하지 않는다.

## 외부 자원

브라우저가 jsDelivr에서 Pretendard(본문)와 Galmuri(숫자·깊이 배지용 픽셀 글꼴, OFL)를 불러온다. 못 불러오면 시스템 글꼴로 대체된다.
