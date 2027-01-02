# 플러그인 연동 가이드: 던전 전적 기록 (MCUtil → rogemdong_opgg)

이 문서는 **MCUtil 플러그인 쪽 작업자(또는 그 저장소의 Claude 세션)**가 읽고 그대로 구현할 수 있도록 쓴 것이다.
전적 사이트(rogemdong_opgg)는 이미 완성돼 있고, 플러그인이 아래 규칙대로 `dungeon.db`에 쓰기만 하면 화면이 채워진다.

- 플러그인 코드 위치·줄 번호는 MCHDF/MCUtil-26.3 `main`의 `725e7dc`(Halve the silverfish swarm's attack) 기준이다(2026-12-16에 다시 확인: 그때까지 `main`은 이 커밋 그대로). 이후 바뀌었으면 메서드 이름으로 찾고, 현재 코드에 맞춘다.
- 사이트 쪽 기준 파일: `src/main/resources/schema.sql`(스키마), `src/main/java/moe/mchdf/web/Names.java`(id → 한글 이름표), `src/main/java/moe/mchdf/web/SampleData.java`(어떤 값이 들어가야 하는지 보여 주는 가짜 데이터 생성기).

---

## 1. 연동 방식 = "공유 SQLite 파일"이 곧 API

HTTP API는 없다. **SQLite 파일 하나가 두 프로그램 사이의 계약(API)**이다.

```
[Paper 서버 + MCUtil]  ──쓰기──▶  plugins/util/dungeon.db  ◀──읽기 전용──  [rogemdong_opgg 웹 서버]
```

예외가 하나 있다. 사이트 관리자가 전적 목록에서 판을 제거하면 사이트가 그 판의 행을 지우고, 사본을 `removed_entries` 테이블에 남긴다. **끝난 판(`ended_at`이 있는 판)만** 지우므로 플러그인이 쓰고 있는 판은 건드리지 않는다. 플러그인은 `removed_entries`를 무시하면 된다.

| 항목 | 규칙 |
|---|---|
| 파일 | `plugin.getDataFolder()/dungeon.db` (보통 `plugins/util/dungeon.db`). 사이트는 `MCUTIL_DB` 환경 변수로 이 경로를 연다 |
| 주인 | **플러그인**이 테이블을 만들고(`CREATE TABLE IF NOT EXISTS`), WAL을 켜고, 모든 쓰기를 한다. 사이트는 관리자가 끝난 판을 제거할 때만 쓴다 |
| 저널 | `PRAGMA journal_mode = WAL` 필수. 그래야 사이트가 읽는 동안에도 플러그인 쓰기가 막히지 않는다 |
| 시간 | 모두 epoch **밀리초** (`System.currentTimeMillis()`) |
| id | 텍스트 id는 플러그인 enum의 id 그대로: `BossType.id`, `WeaponFamily` id, `PowerType.id`, `PowerCombo.name().toLowerCase()` |
| 같은 머신 | 웹 서버는 MC 서버와 같은 머신에서 돈다. 네트워크 파일 시스템 위에 두지 말 것(WAL이 깨진다) |

의존성은 이미 있다: `plugin.yml`의 `libraries`에 `HikariCP 7.1.0`, `sqlite-jdbc 3.55.0.0`이 있고 `ShopStore`가 같은 방식으로 `shops.db`를 쓴다. **`ShopStore`를 그대로 본떠** 만들면 된다.

---

## 2. 해야 할 일 한눈에 보기

새 파일 2개, 기존 파일 4곳 소량 수정.

| # | 파일 | 할 일 |
|---|---|---|
| 1 | `dungeon/RecordStore.java` (새 파일) | `dungeon.db` 열기, 스키마·마이그레이션, 단일 쓰기 스레드. `ShopStore` 복제 |
| 2 | `dungeon/RecordModule.java` (새 파일) | `DungeonModule` 훅으로 판·플레이어·보스전 기록, `Services.Records` 구현(파워업) |
| 3 | `dungeon/DungeonModules.java` | `modules.add(new RecordModule(api));`를 **맨 끝**에 추가(다른 모듈이 값을 다 정한 뒤에 기록) |
| 4 | `dungeon/Services.java` | `static Records records;`와 `interface Records` 추가 |
| 5 | `dungeon/PlayerState.java` + `DungeonManager.java` | 나간 이유 `exit` 필드를 두고, 나가는 6곳에서 채운다 |
| 6 | `dungeon/PowerModule.java` | 파워업이 실제로 더해지는 2곳에서 `Services.records.powerTaken(...)` 호출 |
| 7 | `dungeon/BossModule.java` | `PICK` 상수를 `private` → 패키지 공개로 (기록 모듈이 어느 보스인지 읽는다) |

---

## 3. 스키마 (사이트 `schema.sql`과 반드시 같아야 함)

`RecordStore`가 시작할 때 아래 문장을 차례로 실행한다. 바꾸고 싶으면 **사이트의 `schema.sql`도 같이** 바꿔야 한다.

```sql
-- Dungeon records shared by the MCUtil plugin (writer) and mcutil-web (reader).
-- The plugin owns this file: it creates the tables, enables WAL and appends rows as runs happen.
-- Times are epoch milliseconds. Ids in TEXT columns are the plugin's own ids (BossType.id, WeaponFamily.id).

CREATE TABLE IF NOT EXISTS players (
    uuid      TEXT PRIMARY KEY,
    name      TEXT NOT NULL,          -- Minecraft name at last sight
    nick      TEXT,                   -- /nick as plain text, NULL when unset
    last_seen INTEGER NOT NULL,
    skin      BLOB                    -- the player's skin PNG (64x64 or legacy 64x32), NULL until known
);
CREATE INDEX IF NOT EXISTS players_name ON players (name COLLATE NOCASE);

-- One entry into the dungeon by a party (DungeonRun). Several runs (회차) can follow inside one entry.
CREATE TABLE IF NOT EXISTS entries (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    started_at   INTEGER NOT NULL,
    ended_at     INTEGER,             -- NULL while the party is still inside
    party_size   INTEGER NOT NULL,    -- players who entered
    outcome      TEXT,                -- return | wipe | abandon, NULL while inside
    runs_cleared INTEGER NOT NULL DEFAULT 0,
    max_depth    INTEGER NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS entries_started ON entries (started_at);

-- Each player of an entry and how it ended for them.
CREATE TABLE IF NOT EXISTS entry_players (
    entry_id     INTEGER NOT NULL REFERENCES entries (id),
    uuid         TEXT    NOT NULL,
    result       TEXT,                -- return | dead | gave_up | quit, NULL while inside
    depth        INTEGER NOT NULL DEFAULT 0,  -- deepest depth D this player stood on
    runs_cleared INTEGER NOT NULL DEFAULT 0,
    downs        INTEGER NOT NULL DEFAULT 0,  -- times knocked down in a party
    weapon       TEXT,                -- WeaponFamily id held at the end
    weapon_tier  INTEGER,             -- 1..6
    seals        INTEGER NOT NULL DEFAULT 0,
    upper_seals  INTEGER NOT NULL DEFAULT 0,
    feathers     INTEGER NOT NULL DEFAULT 0,
    combos       TEXT,                -- PowerCombo names, lower case, comma-separated ("blood_storm,gale"), NULL for none
    PRIMARY KEY (entry_id, uuid)
);
CREATE INDEX IF NOT EXISTS entry_players_uuid ON entry_players (uuid);

-- Every floor boss fight that started, won or not.
CREATE TABLE IF NOT EXISTS boss_fights (
    entry_id    INTEGER NOT NULL REFERENCES entries (id),
    depth       INTEGER NOT NULL,
    run         INTEGER NOT NULL,
    floor       INTEGER NOT NULL,
    boss        TEXT    NOT NULL,     -- BossType id
    awakened    INTEGER NOT NULL DEFAULT 0,
    party_size  INTEGER NOT NULL,     -- players standing when the fight started
    result      TEXT    NOT NULL,     -- kill | wipe | left
    started_at  INTEGER NOT NULL,
    duration_ms INTEGER NOT NULL,
    PRIMARY KEY (entry_id, depth)
);
CREATE INDEX IF NOT EXISTS boss_fights_boss ON boss_fights (boss, result, duration_ms);

-- Every power-up a player took in an entry, in order. One row per stack: taking 날카로운 칼날 twice is two rows.
CREATE TABLE IF NOT EXISTS entry_powers (
    entry_id  INTEGER NOT NULL REFERENCES entries (id),
    uuid      TEXT    NOT NULL,
    seq       INTEGER NOT NULL,       -- 1, 2, 3, ... per player in the entry
    depth     INTEGER NOT NULL,       -- depth D the pick was taken on
    power     TEXT    NOT NULL,       -- PowerType id
    source    TEXT    NOT NULL,       -- floor | run | boss | treasure | altar | secret | blessing | shop
    picked_at INTEGER NOT NULL,
    PRIMARY KEY (entry_id, uuid, seq)
);
CREATE INDEX IF NOT EXISTS entry_powers_power ON entry_powers (power);
```

**마이그레이션**: 예전에 만든 파일에 `combos` 열이 없으면 한 번 추가한다(`ShopStore.migrate`와 같은 방식).

```java
Set<String> cols = /* PRAGMA table_info(entry_players) 의 name 들 */;
if (!cols.contains("combos")) s.execute("ALTER TABLE entry_players ADD COLUMN combos TEXT");
```

**시작할 때 정리**: 판 상태는 서버 재시작을 넘기지 않는다. 시작 시 열린 채 남은 기록을 닫는다.

```sql
UPDATE entries        SET ended_at = :now, outcome = 'abandon' WHERE ended_at IS NULL;
UPDATE entry_players  SET result = 'quit'                       WHERE result IS NULL;
```

---

## 4. 언제 무엇을 쓰나 (이벤트 → SQL)

모든 쓰기는 **메인 스레드에서 값을 모아서**, 쓰기 스레드에 넘긴다(§6).

| 언제 (플러그인 훅) | 쓰기 |
|---|---|
| `onEnter(run, player, state)` — 플레이어가 첫 층에 들어옴 | `players` UPSERT(uuid, name, nick, last_seen). 스킨 URL이 바뀌었으면 비동기로 받아 `skin` UPDATE |
| `onFloorStart(run)` — **그 판의 첫 호출** | `entries` INSERT(started_at, party_size = `run.members.size()`), 멤버마다 `entry_players` INSERT. 생성된 `entries.id`를 기억 |
| `onFloorStart(run)` — 매 층 | `entries.max_depth = run.depth`, 현재 멤버의 `entry_players.depth = run.depth` |
| `onRunStart(run)` (`run.run >= 2`) | `entries.runs_cleared = run.run - 1` (진행 중인 판도 사이트에 회차가 보이게) |
| `onFightStart(run, room, players)` + `room.type == RoomType.BOSS` | 메모리에 "열린 보스전"을 만든다: depth, run, floor, boss id, awakened, party_size = `players.size()`, started_at |
| `onBossDefeated(run, room, players)` | 열린 보스전을 `result = 'kill'`로 `boss_fights` INSERT OR REPLACE |
| `onDown(run, player, state)` | 메모리의 그 플레이어 `downs` + 1 |
| `Services.records.powerTaken(...)` (파워업 하나 받음) | `entry_powers` INSERT(seq는 판 안에서 그 플레이어의 1, 2, 3…), `entry_players.combos` UPDATE |
| `onLeave(run, player, state)` — 그 플레이어가 완전히 나감 | `entry_players` UPDATE: result, runs_cleared, downs, weapon, weapon_tier, seals, upper_seals, feathers, combos |
| `onRunEnd(run)` — 판이 끝남(아무도 안 남음) | 열린 보스전이 있으면 `wipe`/`left`로 INSERT. `entries` UPDATE: ended_at, outcome, runs_cleared, max_depth. 아직 result가 NULL인 멤버는 `'quit'` |
| `shutdown()` | 쓰기 스레드를 비우고(최대 10초 대기) 커넥션 풀을 닫는다 |

> 훅 순서(코어 `DungeonManager` 기준): 층이 준비되면 `admit` → 각자 `onEnter` → (첫 층이면) `onRunStart` → `onFloorStart`.
> 보스방은 `handler.fightStart`(여기서 `BossModule`이 보스를 고르고 `room.data`에 넣음) → `onFightStart` 순서라서, `onFightStart`에서 `room.data.get(BossModule.PICK)`을 읽을 수 있다.
> 나갈 때는 `detach` 안에서 보상(`state.seals += run.bossesBeaten`)이 먼저 더해진 뒤 `onLeave`가 불리므로, `onLeave`에서 읽는 인장 수가 최종값이다. 마지막 사람이 나가면 바로 이어서 `onRunEnd`가 온다.

### 4-1. 값 규칙

**`entry_players.result`** — 나간 이유. 코어가 이유를 따로 들고 있지 않으므로 §5-3처럼 `PlayerState.exit`을 추가한다.

| 값 | 언제 | `DungeonManager` 위치 |
|---|---|---|
| `return` | 회차 클리어 후 "귀환" 선택 | `menuClick` → `case RUN_CLEAR` → `YES_SLOT` |
| `dead` | 혼자 쓰러짐, 파티 전멸, 실제 사망 | `fall`, `detach`의 "남은 사람이 모두 쓰러짐" 분기, `onDeath` |
| `gave_up` | 포기 버튼/명령 | `giveUp` |
| `quit` | 접속 종료, 서버 종료, 그 밖의 경우(기본값) | `onQuit`, `shutdown` |

**`entries.outcome`** (판 전체): 한 명이라도 `return` → `'return'` / 아니고 한 명이라도 `dead` → `'wipe'` / 나머지 → `'abandon'`.

**`runs_cleared`** (플레이어, 판 공통): 나가는 순간 `run.runCleared ? run.run : run.run - 1`.

**`weapon`, `weapon_tier`**: `onLeave`에서 `Services.weapons.family(player)`, `Services.weapons.current(player).tier()`. 실패하면 NULL(예외는 잡아서 무시).

**`boss_fights.result`**: `kill`(보스 처치) / `wipe`(열린 보스전 중 판이 끝났고 마지막 퇴장 이유가 `dead`) / `left`(그 밖에 보스전 중 모두 나감).
같은 방의 보스전이 다시 시작되면(`BossModule`이 `fights.remove(room)` 후 새로 시작) 메모리의 열린 보스전을 새 것으로 바꾼다. 키가 `(entry_id, depth)`라 INSERT OR REPLACE로 쓴다.

**`entry_powers.source`** — `PickSpec.key()`의 앞부분으로 정한다. 아래 `sourceOf`는 `RecordModule`의 `static` 메서드로 둔다(§5-2에서 `PowerModule`이 부른다).

| `PickSpec.key()` | 만드는 곳 | source |
|---|---|---|
| `power:floor:{depth}` | `PowerModule` (층 시작) | `floor` |
| `power:run:{run}` | `PowerModule` (새 회차, 2개 고름) | `run` |
| `boss:...` | `BossModule` (보스 보상) | `boss` |
| `treasure:...` | `TreasureRooms` | `treasure` |
| `altar:...` | `SecretAltarRoom` | `altar` |
| `secret:chest:...` | `SecretChestRoom` | `secret` |
| `blessing` | `DungeonManager.admit` (던전 축복) | `blessing` |
| (픽 없이 `Services.powerUps.grant`) | `ShopMenu` (상점 구매) | `shop` |

```java
static String sourceOf(String key) {
    if (key.startsWith("power:floor:")) return "floor";
    if (key.startsWith("power:run:")) return "run";
    if (key.startsWith("boss:")) return "boss";
    if (key.startsWith("treasure:")) return "treasure";
    if (key.startsWith("altar:")) return "altar";
    if (key.startsWith("secret:")) return "secret";
    if (key.equals("blessing")) return "blessing";
    return key.split(":", 2)[0]; // 모르는 출처는 앞부분 그대로 (사이트는 그대로 표시한다)
}
```

**`entry_players.combos`**: `ps.combos`(켜진 `PowerCombo`들)를 `name().toLowerCase()`로 바꿔 쉼표로 잇는다. 없으면 NULL. 예: `"blood_storm,gale"`.

**`players.nick`**: PDC `mcutil:nickname`(MiniMessage 원문)을 평문으로 바꾼 값. 없으면 NULL.
```java
String raw = player.getPersistentDataContainer().get(new NamespacedKey("mcutil", "nickname"), PersistentDataType.STRING);
String nick = raw == null ? null : PlainTextComponentSerializer.plainText().serialize(MiniMessage.miniMessage().deserialize(raw)).strip();
```

**`players.skin`**: 스킨 PNG 바이트. 메인 스레드에서 `player.getPlayerProfile().getTextures().getSkin()`(URL)을 읽고, 바뀐 경우에만 `java.net.http.HttpClient`로 **비동기** 다운로드 → 쓰기 스레드에서 `UPDATE players SET skin = ? WHERE uuid = ?`. 사이트는 64×64(또는 구형 64×32) PNG에서 얼굴만 잘라 쓴다. 받지 못하면 NULL로 두면 된다(이름 첫 글자 아이콘이 뜬다).

---

## 5. 기존 파일 수정 (최소한으로)

### 5-1. `Services.java`

```java
/** Set by the record module. Null while records are off; callers check. */
static Records records;

/** Writes what happened in the dungeon to dungeon.db for the record site. */
interface Records {
    /** One power-up stack the player just got. source: see RecordModule#sourceOf. */
    void powerTaken(Player player, String powerId, String source, Collection<String> combos);
}
```

### 5-2. `PowerModule.java` — 파워업이 실제로 더해진 직후 2곳

1. 고르기 무대에서 하나를 집었을 때(내부 클래스 `StageGame`의 `pick(Player, PowerStageOffer.Candidate)`, `EnumSet<PowerCombo> fresh = add(player, type);` 뒤 `if (fresh == null) return null;` 다음 줄. `ps`·`pick`은 `StageGame`의 필드):
```java
if (Services.records != null) {
    Services.records.powerTaken(player, type.id, RecordModule.sourceOf(pick.spec.key()), comboIds(ps));
}
```
2. 상점 구매(`give(Player, PowerType)`, `if (fresh == null || run == null || ps == null) return false;` 다음 줄. `ShopMenu`가 `Services.powerUps.grant`로 부르는 유일한 경로):
```java
if (Services.records != null) {
    Services.records.powerTaken(player, type.id, "shop", comboIds(ps));
}
```
```java
private static List<String> comboIds(PowerState ps) {
    return ps.combos.stream().map(c -> c.name().toLowerCase(java.util.Locale.ROOT)).toList();
}
```

### 5-3. `PlayerState.java` + `DungeonManager.java` — 나간 이유

```java
// PlayerState
enum Exit { RETURN, DEAD, GAVE_UP, QUIT }
/** Why the player is leaving; set just before the core takes them out. Null counts as QUIT. */
Exit exit;
```

`DungeonManager`에 도우미를 하나 두고, 나가게 하는 곳에서 `leave`/`detach` **바로 앞**에 부른다. (`onLeave`는 `detach` 안에서 불리므로 반드시 그 전에 채워야 한다.)

```java
private void exitAs(Player player, PlayerState.Exit exit) {
    DungeonRun run = byPlayer.get(player.getUniqueId());
    PlayerState state = run == null ? null : run.states.get(player.getUniqueId());
    if (state != null && state.exit == null) state.exit = exit;   // 처음 정해진 이유를 지킨다
}
```

| 메서드 | 넣을 줄 |
|---|---|
| `menuClick` → `RUN_CLEAR` → `YES_SLOT` | `exitAs(player, RETURN); leave(player, "던전에서 귀환했어요.");` |
| `giveUp` | `exitAs(player, GAVE_UP);` (`leave` 앞) |
| `fall` (마지막 사람이 쓰러짐) | 루프 안 `exitAs(member, DEAD);` (`leave` 앞) |
| `detach`의 `alive(run).isEmpty()` 분기 | 루프 안 `exitAs(member, DEAD);` (`leave(member, WIPE_MESSAGE)` 앞) |
| `onDeath` | **메서드 맨 앞**에 `exitAs(player, DEAD);` (`detach`를 부르는 곳이 두 군데라서) |
| `onQuit` | `exitAs(player, QUIT);` (`detach` 앞) |
| `shutdown` | `exitAs(player, QUIT);` (`leave` 앞) |

### 5-4. `BossModule.java`

```java
static final String PICK = "boss:pick";   // private 제거: RecordModule이 room.data에서 고른 보스를 읽는다
```

### 5-5. `DungeonModules.java`

```java
modules.add(new BossModule(api));
// 맨 끝: 다른 모듈이 보상·상태를 다 정한 뒤에 기록한다. dungeon.db를 못 열어도 던전은 돌아가야 한다.
try {
    modules.add(new RecordModule(api));
} catch (RuntimeException e) {
    api.plugin().getLogger().log(java.util.logging.Level.SEVERE, "Dungeon records are off: dungeon.db could not be opened", e);
}
```

---

## 6. 새 파일 구현 스케치

### 6-1. `RecordStore.java` — `ShopStore` 복제

```java
package moe.mchdf.util.dungeon;

/** dungeon.db for the record site: written on one background thread, in order, never read back. */
final class RecordStore {

    @FunctionalInterface
    interface Work { void run(Connection c) throws SQLException; }

    /** An entries row. id is set by its INSERT on the writer thread and only read there. */
    static final class EntryRef { long id; }

    private static final String[] SCHEMA = { /* §3의 CREATE 문들을 문장 하나씩 */ };

    private final Logger log;
    private final HikariDataSource dataSource;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MCUtil-RecordStore");
        t.setDaemon(true);
        return t;
    });

    RecordStore(Plugin plugin) {
        log = plugin.getLogger();
        File folder = plugin.getDataFolder();
        folder.mkdirs();
        HikariConfig config = new HikariConfig();
        config.setPoolName("MCUtil-Records");
        config.setDriverClassName("org.sqlite.JDBC");
        config.setJdbcUrl("jdbc:sqlite:" + new File(folder, "dungeon.db").getAbsolutePath());
        config.setMaximumPoolSize(1);
        config.setConnectionInitSql("PRAGMA busy_timeout = 5000");
        dataSource = new HikariDataSource(config);
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute("PRAGMA journal_mode = WAL");
            for (String sql : SCHEMA) s.execute(sql);
            migrate(c);                       // combos 열
            closeDangling(c, System.currentTimeMillis());  // §3 "시작할 때 정리"
        } catch (SQLException e) {
            dataSource.close();
            throw new IllegalStateException("Could not set up dungeon.db", e);
        }
    }

    void submit(Work work) {
        writer.execute(() -> {
            try (Connection c = dataSource.getConnection()) {
                work.run(c);
            } catch (SQLException e) {
                log.log(Level.WARNING, "Dungeon record write failed", e);
            }
        });
    }

    void close() {
        writer.shutdown();
        try { writer.awaitTermination(10, TimeUnit.SECONDS); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        dataSource.close();
    }
}
```

### 6-2. `RecordModule.java`

메인 스레드에서만 만지는 메모리 상태 + 쓰기 스레드로 넘기는 SQL. 핵심만 적었다.
스케치에 없는 `sourceOf`(§4-1), `nickOf`(§4-1의 `players.nick`), `fetchSkin`(§4-1의 `players.skin`)은 같은 클래스에 둔다. 컴파일해 본 코드가 아니므로 빌드하면서 다듬는다.

```java
package moe.mchdf.util.dungeon;

final class RecordModule implements DungeonModule, Services.Records {

    /** What the module keeps of one entry while it runs. Main thread only. */
    private static final class Entry {
        final RecordStore.EntryRef ref = new RecordStore.EntryRef();
        final Map<UUID, Integer> downs = new HashMap<>();
        final Map<UUID, Integer> seq = new HashMap<>();
        int maxDepth;
        boolean anyReturn, anyDead;
        PlayerState.Exit lastExit;
        Fight fight;   // the boss fight in progress, or null
    }

    private record Fight(int depth, int run, int floor, String boss, boolean awakened, int partySize, long startedAt) {
    }

    private final DungeonApi api;
    private final RecordStore store;
    private final Map<DungeonRun, Entry> entries = new IdentityHashMap<>();   // DungeonRun.id는 슬롯이라 재사용됨: 키는 객체 자체
    private final Map<UUID, String> skinUrls = new HashMap<>();

    RecordModule(DungeonApi api) {
        this.api = api;
        this.store = new RecordStore(api.plugin());
        Services.records = this;
    }

    // ---- players ----
    @Override public void onEnter(DungeonRun run, Player player, PlayerState state) {
        String uuid = player.getUniqueId().toString(), name = player.getName(), nick = nickOf(player);
        long now = System.currentTimeMillis();
        store.submit(c -> exec(c, """
                INSERT INTO players (uuid, name, nick, last_seen) VALUES (?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, nick = excluded.nick, last_seen = excluded.last_seen""",
                uuid, name, nick, now));
        fetchSkin(player);   // URL이 바뀌었을 때만 비동기로 받아 UPDATE players SET skin
    }

    // ---- entry and depth ----
    @Override public void onFloorStart(DungeonRun run) {
        Entry e = entries.get(run);
        long now = System.currentTimeMillis();
        List<String> members = run.members.stream().map(UUID::toString).toList();
        if (e == null) {
            e = new Entry();
            entries.put(run, e);
            RecordStore.EntryRef ref = e.ref;
            int size = members.size();
            store.submit(c -> {
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO entries (started_at, party_size) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, now); ps.setInt(2, size); ps.executeUpdate();
                    try (ResultSet k = ps.getGeneratedKeys()) { k.next(); ref.id = k.getLong(1); }
                }
                for (String uuid : members) exec(c, "INSERT INTO entry_players (entry_id, uuid) VALUES (?, ?)", ref.id, uuid);
            });
        }
        e.maxDepth = Math.max(e.maxDepth, run.depth);
        RecordStore.EntryRef ref = e.ref;
        int depth = run.depth;
        store.submit(c -> {
            exec(c, "UPDATE entries SET max_depth = MAX(max_depth, ?) WHERE id = ?", depth, ref.id);
            for (String uuid : members)
                exec(c, "UPDATE entry_players SET depth = MAX(depth, ?) WHERE entry_id = ? AND uuid = ?", depth, ref.id, uuid);
        });
    }

    @Override public void onRunStart(DungeonRun run) {
        Entry e = entries.get(run);
        if (e == null || run.run < 2) return;
        RecordStore.EntryRef ref = e.ref; int cleared = run.run - 1;
        store.submit(c -> exec(c, "UPDATE entries SET runs_cleared = ? WHERE id = ?", cleared, ref.id));
    }

    // ---- boss fights ----
    @Override public void onFightStart(DungeonRun run, Room room, List<Player> players) {
        Entry e = entries.get(run);
        if (e == null || room.type != RoomType.BOSS) return;
        if (room.data.get(BossModule.PICK) instanceof BossType.Pick pick) {
            e.fight = new Fight(run.depth, run.run, run.floor, pick.type().id, pick.awakened(), players.size(),
                    System.currentTimeMillis());
        }
    }

    @Override public void onBossDefeated(DungeonRun run, Room room, List<Player> players) {
        Entry e = entries.get(run);
        if (e != null) closeFight(e, "kill");
    }

    private void closeFight(Entry e, String result) {
        Fight f = e.fight;
        if (f == null) return;
        e.fight = null;
        long duration = System.currentTimeMillis() - f.startedAt();
        RecordStore.EntryRef ref = e.ref;
        store.submit(c -> exec(c, """
                INSERT OR REPLACE INTO boss_fights (entry_id, depth, run, floor, boss, awakened, party_size, result,
                    started_at, duration_ms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                ref.id, f.depth(), f.run(), f.floor(), f.boss(), f.awakened() ? 1 : 0, f.partySize(), result,
                f.startedAt(), duration));
    }

    // ---- downs, power-ups ----
    @Override public void onDown(DungeonRun run, Player player, PlayerState state) {
        Entry e = entries.get(run);
        if (e != null) e.downs.merge(player.getUniqueId(), 1, Integer::sum);
    }

    @Override public void powerTaken(Player player, String powerId, String source, Collection<String> combos) {
        DungeonRun run = api.run(player);
        Entry e = run == null ? null : entries.get(run);
        if (e == null) return;
        int seq = e.seq.merge(player.getUniqueId(), 1, Integer::sum);
        RecordStore.EntryRef ref = e.ref;
        String uuid = player.getUniqueId().toString(), joined = combos.isEmpty() ? null : String.join(",", combos);
        int depth = run.depth; long now = System.currentTimeMillis();
        store.submit(c -> {
            exec(c, "INSERT INTO entry_powers (entry_id, uuid, seq, depth, power, source, picked_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    ref.id, uuid, seq, depth, powerId, source, now);
            exec(c, "UPDATE entry_players SET combos = ? WHERE entry_id = ? AND uuid = ?", joined, ref.id, uuid);
        });
    }

    // ---- leaving ----
    @Override public void onLeave(DungeonRun run, Player player, PlayerState state) {
        Entry e = entries.get(run);
        if (e == null) return;
        PlayerState.Exit exit = state.exit == null ? PlayerState.Exit.QUIT : state.exit;
        e.lastExit = exit;
        if (exit == PlayerState.Exit.RETURN) e.anyReturn = true;
        if (exit == PlayerState.Exit.DEAD) e.anyDead = true;
        String result = switch (exit) { case RETURN -> "return"; case DEAD -> "dead"; case GAVE_UP -> "gave_up"; case QUIT -> "quit"; };
        String weapon = null; Integer tier = null;
        try {
            if (Services.weapons != null) { weapon = Services.weapons.family(player); tier = Services.weapons.current(player).tier(); }
        } catch (RuntimeException ignored) { }
        int runs = run.runCleared ? run.run : run.run - 1, downs = e.downs.getOrDefault(player.getUniqueId(), 0);
        int seals = state.seals, upper = state.upperSeals, feathers = state.feathers;
        String uuid = player.getUniqueId().toString(), w = weapon; Integer t = tier;
        RecordStore.EntryRef ref = e.ref;
        store.submit(c -> exec(c, """
                UPDATE entry_players SET result = ?, runs_cleared = ?, downs = ?, weapon = ?, weapon_tier = ?,
                    seals = ?, upper_seals = ?, feathers = ? WHERE entry_id = ? AND uuid = ?""",
                result, runs, downs, w, t, seals, upper, feathers, ref.id, uuid));
    }

    @Override public void onRunEnd(DungeonRun run) {
        Entry e = entries.remove(run);
        if (e == null) return;
        closeFight(e, e.lastExit == PlayerState.Exit.DEAD ? "wipe" : "left");
        String outcome = e.anyReturn ? "return" : e.anyDead ? "wipe" : "abandon";
        int runs = run.runCleared ? run.run : run.run - 1, depth = e.maxDepth;
        long now = System.currentTimeMillis();
        RecordStore.EntryRef ref = e.ref;
        store.submit(c -> {
            exec(c, "UPDATE entries SET ended_at = ?, outcome = ?, runs_cleared = ?, max_depth = ? WHERE id = ?",
                    now, outcome, runs, depth, ref.id);
            exec(c, "UPDATE entry_players SET result = 'quit' WHERE entry_id = ? AND result IS NULL", ref.id);
        });
    }

    @Override public void shutdown() {
        Services.records = null;
        store.close();
    }

    /** Runs one statement with plain parameters (null → SQL NULL). */
    private static void exec(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            ps.executeUpdate();
        }
    }
}
```

주의할 점:
- **`entries.id`를 메인 스레드에서 기다리지 않는다.** `EntryRef`를 람다로 넘기고, 쓰기 스레드가 INSERT 때 채운 값을 이후 작업들이 같은 스레드에서 읽는다. 작업 순서가 지켜지므로 안전하다.
- **Bukkit API는 메인 스레드에서만.** 이름·닉네임·무기·인장 수·스킨 URL은 훅 안에서 꺼내 지역 변수에 담고, 람다 안에서는 그 값만 쓴다.
- **DB 오류로 게임이 멈추면 안 된다.** `submit`이 예외를 잡아 경고 로그만 남긴다. `RecordStore` 생성이 실패하면 `RecordModule`을 등록하지 않고(또는 `Services.records = null`) 던전은 그대로 돌게 한다.
- 코어는 층을 옮길 때(`floorReady`) 접속이 끊겼거나 죽어 있는 멤버를 `onLeave` 없이 명단에서 빼기도 한다. 그런 줄도 `onRunEnd`가 `quit`으로 닫는다.
- `onLeave`는 입장(`admitted`)한 플레이어에게만 온다. 첫 층이 만들어지는 동안 빠진 사람은 `entry_players`에 안 들어가니 괜찮고, 혹시 NULL로 남은 줄은 `onRunEnd`가 `quit`으로 닫는다.
- 서버 종료: `DungeonManager.shutdown()`이 모두를 `leave` → `onLeave`/`onRunEnd` → 마지막에 모듈 `shutdown()` 순서라서, `store.close()`가 대기열을 다 쓴 뒤 닫는다.

---

## 7. 확인 방법

1. 테스트 서버에서 솔로 한 판, 2인 한 판(한 명 포기)을 돈다. 파워업을 몇 개 고르고, 상점에서 하나 산다.
2. DB 확인:
```sql
SELECT * FROM entries ORDER BY id DESC LIMIT 3;
SELECT entry_id, uuid, result, depth, runs_cleared, downs, weapon, weapon_tier, seals, combos FROM entry_players ORDER BY entry_id DESC LIMIT 5;
SELECT * FROM boss_fights ORDER BY started_at DESC LIMIT 5;
SELECT entry_id, uuid, seq, depth, power, source FROM entry_powers ORDER BY entry_id DESC, uuid, seq LIMIT 20;
```
   - 진행 중에는 `entries.ended_at`이 NULL이고 `max_depth`가 층마다 오른다.
   - 포기한 사람은 `gave_up`, 판은 다른 사람의 결과에 따라 `return`/`wipe`/`abandon`.
   - `entry_powers.seq`는 플레이어마다 1부터 빈틈 없이, 상점 구매는 `source = 'shop'`.
3. 사이트로 확인: rogemdong_opgg에서
```bash
MCUTIL_DB=/path/to/plugins/util/dungeon.db ./gradlew run
```
   `http://localhost:7070/`의 최근 판, `/entries/{id}`의 파티·파워업·보스 타임라인, `/powers`, `/bosses`가 채워지는지 본다.

---

## 8. 플러그인 쪽 Claude 세션에 줄 지시문 (복사해서 사용)

```
MCHDF/rogemdong_opgg 저장소의 docs/plugin-integration.md 를 읽고, 이 저장소(MCUtil-26.3)에 던전 전적 기록을 구현해 줘.
- 새 파일: src/main/java/moe/mchdf/util/dungeon/RecordStore.java, RecordModule.java (문서 §6, ShopStore를 본뜰 것)
- 수정: Services(Records 인터페이스), PowerModule(파워업 2곳), PlayerState+DungeonManager(나간 이유 6~7곳), BossModule(PICK 공개), DungeonModules(맨 끝에 등록)
- 스키마는 rogemdong_opgg 의 src/main/resources/schema.sql 과 글자 그대로 같게.
- 메인 스레드에서 DB를 건드리지 말고, DB 오류가 던전 진행을 막지 않게.
- 빌드가 통과하는지 확인하고, 문서 §7의 SQL로 확인할 수 있게 테스트 방법을 남겨 줘.
```
