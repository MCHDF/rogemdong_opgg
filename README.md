# rogemdong_opgg — 로겜동 던전 전적 사이트 (프로토타입)

[MCUtil](https://github.com/MCHDF/MCUtil-26.3) 플러그인이 쌓는 `dungeon.db`(SQLite)를 **읽기 전용**으로 열어 던전 전적을 보여 주는 웹 서버. 쓰는 것은 [관리자](#관리자)가 판을 제거할 때뿐이다.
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
| `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET` | (없음) | 둘 다 있으면 [디스코드 로그인](#디스코드-로그인)이 켜진다 |
| `DISCORD_ADMIN_IDS` | (없음) | 판을 제거할 수 있는 [관리자](#관리자)의 디스코드 사용자 ID, 쉼표로 구분 |
| `SITE_URL` | `http://localhost:{PORT}` | 방문자가 쓰는 주소, 예: `https://rogem.mchdf.moe`. 디스코드 로그인에만 쓴다 |

MC 서버와 **같은 머신**에서 돌린다. 플러그인이 WAL 모드로 쓰는 동안에도 사이트는 막힘 없이 읽는다.

## 디스코드 로그인

켜면 상단에 로그인 버튼이 생긴다. 기록은 로그인하지 않아도 모두 볼 수 있고, 로그인해서 쓰는 기능은 [관리자](#관리자)의 판 제거뿐이다. 설정하지 않으면 버튼도 `/login`도 없다.

1. [디스코드 개발자 포털](https://discord.com/developers/applications)에서 **New Application**으로 앱을 만든다. 로그인만 쓰면 봇은 필요 없다.
2. **OAuth2** 메뉴의 Redirects에 `https://rogem.mchdf.moe/login/callback`을 넣고 저장한다. 로컬에서 시험하려면 `http://localhost:7070/login/callback`도 넣는다. 사이트가 시작할 때 로그에 넣을 주소를 그대로 찍는다.
3. 같은 화면의 Client ID와 Client Secret을 환경 변수로 넣는다. Secret은 저장소에 커밋하지 않는다.

```bash
DISCORD_CLIENT_ID=… DISCORD_CLIENT_SECRET=… ./gradlew run     # http://localhost:7070 으로 연다(127.0.0.1이 아니라)
```

- 권한은 `identify`만 요청한다: 디스코드 ID, 사용자 이름, 표시 이름, 프로필 사진. 이메일과 서버 목록은 받지 않는다.
- 서버에는 아무것도 저장하지 않는다. 로그인 정보는 서명된 쿠키(`rogem_session`, 30일)에만 들어 있어서 사이트를 다시 띄워도 유지된다. 디스코드에서 이름이나 사진을 바꾸면 다음 로그인 때 반영된다.
- 서명 키는 Client Secret에서 만든다. Secret을 새로 발급하면 모두 로그아웃된다.
- 로그인이 실패한 이유는 사이트 로그에 `Discord login failed: …`로 남는다.

### 관리자

`DISCORD_ADMIN_IDS`에 적힌 계정으로 로그인하면 계정 메뉴에 "관리자"가 보이고, 전적 목록의 끝난 판마다 체크 상자가 생긴다. 고른 판은 확인 창을 거쳐 제거된다.

- 사용자 ID는 디스코드 설정 → 고급 → **개발자 모드**를 켠 뒤, 프로필을 우클릭해 **사용자 ID 복사하기**로 얻는 긴 숫자다. 이름은 바뀔 수 있어서 쓰지 않는다. 여러 명이면 `123…,456…`처럼 적는다.
- ID를 바꾸면 사이트를 다시 띄워야 한다. 뺀 사람은 로그인해 있어도 그때부터 제거할 수 없다.
- 제거하면 `dungeon.db`에서 그 판의 행(`entries`, `entry_players`, `boss_fights`, `entry_powers`)이 지워져서 랭킹, 플레이어 기록, 보스와 파워업 통계에서도 빠진다. 진행 중인 판은 제거할 수 없다.
- 지우기 전에 사본을 같은 파일의 `removed_entries`에 남긴다: 판 번호, 시각, 제거한 사람, 지운 행 전부(JSON). 되살리는 화면은 없고, 필요하면 이 JSON을 각 테이블에 다시 넣는다.
- 누가 어떤 판을 제거했는지 사이트 로그에 `Entries removed by …`로 남는다.

## 배포 — `rogem.mchdf.moe`

실제 기록 사이트는 MC 서버와 **같은 머신**에서 별도 프로세스로 돌리고, 리버스 프록시가 HTTPS를 맡는다.
systemd 대신 Docker(Portainer)로 돌리려면 [아래](#docker-portainer로-배포)를 본다.
플러그인 안에 웹 서버를 넣지 않는다: 사이트가 죽거나 다시 띄워져도 MC 서버는 영향을 받지 않는다.

```
브라우저 ── https://rogem.mchdf.moe ──▶ DNS A 레코드 (MC 서버 머신 IP)
                                            │
                           [MC 서버 머신]    ▼
                           Caddy (80/443, 인증서 자동)
                                            │ 127.0.0.1:7070
                                            ▼
                           rogemdong_opgg (Javalin, systemd) ──읽기 전용──▶ plugins/util/dungeon.db
                                                                                   ▲
                           Paper 서버 + MCUtil ───────────────쓰기─────────────────┘
```

### 1. DNS

`mchdf.moe` 관리 화면에서 `rogem` A 레코드 → MC 서버 머신 IP (IPv6가 있으면 AAAA도).

- 서버 IP를 숨기고 싶으면 Cloudflare 프록시(주황 구름)를 켠다. 웹 트래픽만 Cloudflare를 거치고, MC 접속 주소는 따로 둔다.
- GitHub Pages 데모와 섞지 않는다. `rogem.mchdf.moe`를 Pages에 연결하면 샘플 데모가 뜬다. 데모에 도메인을 주려면 `demo.rogem.mchdf.moe`처럼 다른 이름을 쓴다.
- 사이트의 링크는 모두 `/`로 시작하므로 **도메인 루트**에 둔다(`mchdf.moe/rogem/` 같은 하위 경로에서는 깨진다).

### 2. 빌드와 설치

머신에 Java 21 이상이 필요하다(25도 된다). 어느 버전으로 빌드해도 결과물은 Java 21용이다.

```bash
git clone https://github.com/MCHDF/rogemdong_opgg.git /srv/rogem/src
cd /srv/rogem/src && ./gradlew installDist     # → build/install/mcutil-web/
```

### 3. systemd 서비스 — `/etc/systemd/system/rogem-web.service`

```ini
[Unit]
Description=로겜동 던전 전적 사이트
After=network.target

[Service]
# MC 서버와 같은 사용자로 돌리는 것이 가장 간단하다: WAL 보조 파일(dungeon.db-wal, -shm)의 권한 문제가 생기지 않는다.
User=minecraft
WorkingDirectory=/srv/rogem/src
Environment=MCUTIL_DB=/srv/mc/plugins/util/dungeon.db
Environment=HOST=127.0.0.1
Environment=PORT=7070
# 디스코드 로그인을 켤 때: SITE_URL, DISCORD_CLIENT_ID, DISCORD_CLIENT_SECRET, DISCORD_ADMIN_IDS를 한 줄에 하나씩 (chmod 600)
EnvironmentFile=-/etc/rogem-web.env
ExecStart=/srv/rogem/src/build/install/mcutil-web/bin/mcutil-web
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
```

```bash
sudo systemctl daemon-reload
sudo systemctl enable --now rogem-web
journalctl -u rogem-web -f      # 로그
```

- `dungeon.db`가 아직 없거나 읽을 수 없어도 사이트는 시작하고, 모든 페이지에 "지금은 기록을 불러올 수 없어요" 안내(503, `Retry-After: 60`)를 띄운다. 플러그인이 파일을 만들면 사이트를 다시 띄우지 않아도 다음 요청부터(최대 5초 뒤) 기록이 보인다. 원인은 로그에 한 번 남는다.
- 다른 사용자로 돌려야 하면 MC 서버 사용자와 같은 그룹에 넣고 `plugins/util/` 폴더와 `dungeon.db*`에 그룹 읽기·쓰기 권한을 준다.

### 4. Caddy — `/etc/caddy/Caddyfile`

```
rogem.mchdf.moe {
    encode zstd gzip
    reverse_proxy 127.0.0.1:7070
}
```

```bash
sudo systemctl reload caddy
```

인증서는 Caddy가 Let's Encrypt에서 자동으로 받고 갱신한다(80·443이 열려 있어야 한다). nginx를 쓴다면 `proxy_pass http://127.0.0.1:7070;`과 certbot으로 같은 구성을 만든다.

### 5. 방화벽

80·443만 연다. 7070은 열지 않는다(`HOST=127.0.0.1`이라 바깥에서 닿지도 않는다).

### 6. 주소 구조

```
https://rogem.mchdf.moe/
├── /                             홈
├── /rankings                     깊이 랭킹 (?size=1~4, &period=week)
├── /bosses, /bosses/{id}         보스 도감, 보스 한 명 (예: /bosses/deep_warden)
├── /powers                       파워업 (?sort=rate|depth|return)
├── /players, /players/{MC 이름}   플레이어 검색, 프로필 (닉네임이 아니라 MC 이름)
├── /entries                      전적: 모든 판 (?size=1~4, &result=return|wipe|abandon,
│                                 &zone=shallow|middle|deep|abyss, &name=닉네임, &page=2)
├── /entries/{판 번호}             한 판 상세
├── /boss-viewer.html?boss={id}   패턴 뷰어 단독 (&view=cctv, &view=fp)
├── /login, /login/callback       디스코드 로그인 (켰을 때만), 로그아웃은 POST /logout
├── POST /entries/remove          판 제거 (관리자만)
├── /heads/{uuid}.png             플레이어 얼굴 (DB의 스킨에서 잘라 냄, 5분 캐시)
└── /style.css, /vendor/…         정적 파일
```

### 7. 업데이트

```bash
cd /srv/rogem/src && git pull && ./gradlew installDist && sudo systemctl restart rogem-web
```

MC 서버는 다시 띄울 필요 없다. 스키마(`schema.sql`)를 바꾼 업데이트라면 플러그인의 `RecordStore`도 같이 바꿔 배포한다([`docs/plugin-integration.md`](docs/plugin-integration.md)).

## Docker (Portainer)로 배포

위 2·3단계(빌드, systemd) 대신 컨테이너로 돌릴 수 있다. DNS·리버스 프록시·방화벽은 그대로다.
DB는 파일이라 컨테이너도 **MC 서버와 같은 머신**에서 돌리고, 플러그인 폴더를 그대로 마운트한다(NFS·SMB 같은 네트워크 공유로는 WAL이 깨진다).

### 이미지

`main`에 푸시하면 GitHub Actions(`.github/workflows/docker.yml`)가 이미지를 만들어 `ghcr.io/mchdf/rogemdong_opgg`에 올린다(`latest`, `sha-…`, `v*` 태그면 버전 태그; amd64·arm64).

- 처음 올라간 패키지는 비공개일 수 있다. GitHub 프로필 → Packages → `rogemdong_opgg` → Package settings에서 **Public**으로 바꾸거나, Portainer의 Registries에 `ghcr.io`를 `read:packages` 권한 토큰으로 등록한다.
- 직접 빌드: `docker build -t rogem-web .` (Java를 머신에 깔 필요 없다).

### Portainer 스택

Stacks → Add stack → **Repository**

| 항목 | 값 |
|---|---|
| Repository URL | `https://github.com/MCHDF/rogemdong_opgg` |
| Repository reference | `refs/heads/main` |
| Compose path | `compose.yaml` |

Environment variables:

| 변수 | 기본값 | 설명 |
|---|---|---|
| `MCUTIL_DIR` | (필수) | 호스트의 플러그인 폴더, 예: `/srv/mc/plugins/util`. 컨테이너의 `/data`가 된다 |
| `PUID`, `PGID` | `1000` | MC 서버를 돌리는 사용자의 UID·GID (`id minecraft`로 확인) |
| `BIND` | `127.0.0.1` | 같은 머신의 리버스 프록시만 닿게 한다. LAN에 열려면 `0.0.0.0` |
| `HOST_PORT` | `7070` | 호스트 쪽 포트 |
| `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET` | (없음) | [디스코드 로그인](#디스코드-로그인)을 켤 때 |
| `DISCORD_ADMIN_IDS` | (없음) | 판을 제거할 수 있는 [관리자](#관리자)의 디스코드 사용자 ID, 쉼표로 구분 |
| `SITE_URL` | `https://rogem.mchdf.moe` | 방문자가 쓰는 주소. 디스코드에 등록한 Redirect와 같아야 한다 |

- 마운트에 `:ro`를 붙이지 않는다. 읽기만 하는 SQLite 연결도 WAL 모드에서는 `dungeon.db-shm`을 쓴다. 페이지를 그리는 연결은 `SQLITE_OPEN_READONLY`라서 데이터를 바꾸지 못하고, 관리자가 판을 제거할 때만 쓰기 연결을 잠깐 연다.
- `PUID`·`PGID`가 MC 서버 사용자와 다르면 `-wal`·`-shm` 권한 오류가 난다. MC 서버도 컨테이너(예: itzg/minecraft-server, 기본 1000:1000)라면 그 컨테이너의 UID·GID를 넣는다.
- `dungeon.db`가 아직 없어도 컨테이너는 떠 있고 안내 페이지를 보여 준다. 플러그인이 파일을 만들면 다시 띄우지 않아도 기록이 보인다.
- 리버스 프록시도 컨테이너라면 127.0.0.1에 묶인 포트에는 닿지 않는다. 두 컨테이너를 같은 Docker 네트워크에 넣고 프록시가 `rogem-web:7070`으로 보내게 한다.

### 업데이트

- 수동: 스택 화면에서 **Pull and redeploy** (Re-pull image 켜기).
- 자동: 스택의 GitOps updates에서 **Webhook**과 **Re-pull image**를 켜고 그 URL을 저장소 Settings → Secrets → Actions에 `PORTAINER_WEBHOOK`으로 넣는다. 이미지가 올라간 직후 Actions가 호출한다(Portainer가 GitHub에서 닿는 주소여야 한다).

## 데모 (정적 페이지)

[https://mchdf.github.io/rogemdong_opgg/](https://mchdf.github.io/rogemdong_opgg/)에 공개돼 있다. `docs/demo/`는 샘플 데이터로 돌린 사이트를 통째로 긁어 만든 정적 데모라서 서버 없이 열린다.

- 공개 설정: 저장소 Settings → Pages → Source **Deploy from a branch**, Branch **`main` / `/docs`** (켜져 있음). 루트 주소는 `demo/`로 넘어간다. `main`에 푸시하면 몇 분 안에 다시 배포된다.
- 로컬에서 보기: `python3 -m http.server -d docs` 후 `http://localhost:8000/demo/` (`pages.json`을 fetch하므로 파일을 바로 열면 안 된다).
- 다시 만들기: 사이트를 띄운 상태에서
  ```bash
  ./gradlew seed && ./gradlew installDist && build/install/mcutil-web/bin/mcutil-web &
  python3 tools/demo/export.py dungeon.db docs/demo src/main/resources/static/style.css
  ```
  `tools/demo/shell.html`이 데모의 틀(메뉴·검색·해시 라우팅)이고, `export.py`가 모든 페이지·정렬·쪽 번호 조합을 `pages.json`에 담는다. 전적은 모든 판을 한 페이지에 담고, 거르기와 쪽 나누기는 `shell.html`이 한다. 플레이어 얼굴은 데이터 URL로, 패턴 뷰어와 Three.js 묶음은 파일로 복사한다.

## 페이지

- `/` 전체 통계, 인원별 최고 기록, 이번 주 개인 최고 깊이
- `/entries?size=1..4&result=return|wipe|abandon&zone=shallow|middle|deep|abyss&name=…&page=…` 전적: 모든 판을 최근 순으로 20판씩. 진행 중인 판은 위에 따로 둔다. 인원·결과·깊이 구간·닉네임(일부만 적어도 되고 MC 이름도 됨)으로 거른다. 필터를 바꾸면 `entries.js`가 목록만 갈아 끼우고, 스크립트가 꺼져 있으면 링크와 폼으로 동작한다
- `/rankings?size=0..4&period=week` 파티 깊이 랭킹(깊이 → 회차 → 시간, 깊이와 회차가 같으면 포기한 판은 맨 뒤), 개인 최고 깊이(같은 판에서 깊이와 회차가 같은 사람은 공동 순위)
- `/bosses` 보스 도감: 구간별 보스의 도전 수, 처치율, 평균·최단 처치 시간과 그 파티
- `/bosses/{id}` 보스 한 명: 인원별·각성 기록, 가장 빠른 처치와 최근 도전, 패턴 뷰어(모드가 직접 그리는 공허의 여왕은 뷰어 대신 안내문)
- `/boss-viewer.html?boss={id}` 패턴 뷰어 단독 화면. 플러그인의 보스 패턴(`BossFight`·`Boss*`)을 자바스크립트로 옮긴 것이라 패턴 수치를 바꾸면 이 파일도 맞춰야 해요. `&embed`를 붙이면 머리말과 보스 목록을 숨기고 높이를 부모 창에 알려요. `&view=cctv`는 CCTV 보기, `&view=fp`는 P1의 1인칭 보기로 열어요.
- CCTV·1인칭 보기는 `static/vendor/three-viewer.min.js`(Three.js 0.187.0에서 쓰는 클래스만 esbuild로 묶은 것, MIT, `three-LICENSE.txt`)로 그려요. 둘 중 하나를 처음 누를 때만 받아요.
- `/powers?sort=category|rate|depth|return` 파워업 35종과 조합 6종: 끝난 판 중 보유율, 평균 개수, 처음 고른 깊이, 가진 판의 평균 깊이·귀환율
- `/players`, `/players/{이름}` 프로필: 깊이 추이, 무기, 자주 고른 파워업, 보스별 기록, 자주 함께한 파티원, 판 목록
- `/entries/{id}` 한 판: 파티원별 결과·무기·보상, 파워업(최종 빌드·조합·깊이별 고른 순서), 층별 보스 타임라인(진행 중인 판 포함)

## 데이터 계약 — `src/main/resources/schema.sql`

플러그인 쪽 구현 방법(훅 위치, 값 규칙, 구현 스케치, 확인 방법)은 [`docs/plugin-integration.md`](docs/plugin-integration.md)에 정리했다.

플러그인이 이 스키마로 테이블을 만들고 쓴다. 사이트는 읽기만 하고, 관리자가 판을 제거할 때만 쓴다(사본은 사이트가 만드는 `removed_entries`에 남는다).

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
