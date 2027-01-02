package moe.mchdf.web;

import moe.mchdf.web.Model.*;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Every query the site runs. Read-only, plain SQL over the plugin's tables. */
public final class Stats {

    private static final String ENTRY_COLUMNS =
            "e.id, e.started_at, e.ended_at, e.party_size, e.outcome, e.runs_cleared, e.max_depth";
    /**
     * A {@link PlayerRef} from the row p of players. A name is on two accounts when one gave it up and has not been back
     * since: it opens the page of the one seen last ({@link #findPlayer}), so the other's page goes by the UUID.
     */
    private static final String PLAYER_COLUMNS = """
            p.uuid, p.name, p.nick, CASE WHEN EXISTS (SELECT 1 FROM players o
                WHERE o.name = p.name COLLATE NOCASE AND o.last_seen > p.last_seen) THEN p.uuid ELSE p.name END AS page""";

    private final Db db;
    /** Whether the plugin's file records power-ups yet: older files have neither the table nor the column. */
    private final boolean powers;
    private final boolean combos;

    public Stats(Db db) {
        this.db = db;
        this.powers = db.count("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'entry_powers'") > 0;
        this.combos = db.count("SELECT COUNT(*) FROM pragma_table_info('entry_players') WHERE name = 'combos'") > 0;
    }

    public boolean hasPowers() {
        return powers;
    }

    // ---- home ----

    public Totals totals() {
        return new Totals(
                db.count("SELECT COUNT(*) FROM entries"),
                db.count("SELECT COUNT(*) FROM entries WHERE started_at >= ?", Fmt.weekStart()),
                db.count("SELECT COUNT(*) FROM boss_fights WHERE result = 'kill'"),
                db.count("SELECT COUNT(DISTINCT uuid) FROM entry_players"),
                db.count("SELECT COALESCE(SUM(runs_cleared), 0) FROM entries"),
                (int) db.count("SELECT COALESCE(MAX(max_depth), 0) FROM entries WHERE ended_at IS NOT NULL"));
    }

    /** Rows of the descent chart before the tail is folded into one "D{n}+" row. */
    private static final int DESCENT_ROWS = 20;

    /** The share of finished entries that reached each depth, from D1 down to the record. */
    public Descent descent() {
        Map<Integer, Long> ended = new HashMap<>();
        db.list("""
                SELECT max_depth, COUNT(*) AS n FROM entries
                WHERE ended_at IS NOT NULL AND max_depth > 0 GROUP BY max_depth""",
                rs -> ended.put(rs.getInt("max_depth"), rs.getLong("n")));
        int deepest = ended.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        long total = ended.values().stream().mapToLong(Long::longValue).sum();
        List<Step> steps = new ArrayList<>();
        int half = 0;
        long reached = total;
        // A very deep record would make the chart too tall: the last row then stands for every depth below it.
        int rows = Math.min(deepest, DESCENT_ROWS);
        for (int depth = 1; depth <= rows; depth++) {
            double share = (double) reached / total;
            if (half == 0 && share < 0.5) half = depth;
            steps.add(new Step(depth, reached, share, depth == rows && deepest > rows));
            reached -= ended.getOrDefault(depth, 0L);
        }
        return new Descent(steps, total, half, deepest);
    }

    /** The stored skin PNG of a player, or null. */
    public byte[] skin(String uuid) {
        return db.one("SELECT skin FROM players WHERE uuid = ?", rs -> rs.getBytes(1), uuid);
    }

    /** The deepest finished entry of each party size, in the order of {@link #topEntries}. */
    public List<SizeRecord> records() {
        List<Entry> best = db.list("""
                SELECT %s FROM (
                    SELECT e.*, ROW_NUMBER() OVER (PARTITION BY party_size
                        ORDER BY max_depth DESC, runs_cleared DESC, outcome = 'abandon',
                                 ended_at - started_at, started_at) AS rk
                    FROM entries e WHERE ended_at IS NOT NULL
                ) e WHERE rk = 1 ORDER BY party_size""".formatted(ENTRY_COLUMNS), Stats::entry);
        return withMembers(best).stream().map(e -> new SizeRecord(e.partySize(), e)).toList();
    }

    // ---- every entry ----

    /** One page of the entries that pass the filter, newest first. A page past the end shows the last one. */
    public EntryLog entryLog(EntryFilter filter, int page, int pageSize) {
        List<Object> args = new ArrayList<>();
        StringBuilder where = new StringBuilder();
        if (filter.size() > 0) {
            where.append(" AND e.party_size = ?");
            args.add(filter.size());
        }
        if (filter.outcome() != null) {
            where.append(" AND e.outcome = ?");
            args.add(filter.outcome());
        }
        if (filter.zone() != null) {
            where.append(" AND e.max_depth BETWEEN ? AND ?");
            args.add(filter.zone().from);
            args.add(filter.zone().to);
        }
        if (!filter.name().isEmpty()) {
            // instr, not LIKE: "_" is common in Minecraft names and would match any letter.
            where.append(" AND ").append("""
                    EXISTS (SELECT 1 FROM entry_players ep JOIN players p ON p.uuid = ep.uuid
                        WHERE ep.entry_id = e.id
                            AND (instr(lower(p.name), lower(?)) > 0 OR instr(lower(p.nick), lower(?)) > 0))""");
            args.add(filter.name());
            args.add(filter.name());
        }
        String select = "SELECT " + ENTRY_COLUMNS + " FROM entries e WHERE e.ended_at IS ";
        String order = " ORDER BY e.started_at DESC, e.id DESC";
        List<Entry> live = db.list(select + "NULL" + where + order, Stats::entry, args.toArray());
        long finished = db.count("SELECT COUNT(*) FROM entries e WHERE e.ended_at IS NOT NULL" + where, args.toArray());
        int pages = (int) Math.max(1, (finished + pageSize - 1) / pageSize);
        int shown = Math.clamp(page, 1, pages);
        args.add(pageSize);
        args.add((shown - 1) * pageSize);
        List<Entry> rows = db.list(select + "NOT NULL" + where + order + " LIMIT ? OFFSET ?", Stats::entry, args.toArray());
        return new EntryLog(filter, withMembers(live), withMembers(rows), live.size() + finished, shown, pages);
    }

    // ---- rankings ----

    /**
     * Finished entries, deepest first. Of entries equal in depth and runs the quicker one is ahead, but an abandoned
     * one is behind them all: giving up at once is no record. partySize 0 means any.
     */
    public List<Entry> topEntries(int partySize, long since, int limit) {
        return withMembers(db.list("""
                SELECT %s FROM entries e
                WHERE e.ended_at IS NOT NULL AND e.started_at >= ? AND (? = 0 OR e.party_size = ?)
                ORDER BY e.max_depth DESC, e.runs_cleared DESC, e.outcome = 'abandon', e.ended_at - e.started_at, e.started_at
                LIMIT ?""".formatted(ENTRY_COLUMNS), Stats::entry, since, partySize, partySize, limit));
    }

    /** Each player's deepest depth, one row per player. */
    public List<DepthRank> personalBests(int partySize, long since, int limit) {
        return db.list("""
                SELECT uuid, name, nick, page, depth, runs_cleared, entry_id, started_at,
                       RANK() OVER (ORDER BY depth DESC, runs_cleared DESC, started_at) AS place FROM (
                    SELECT %s, ep.depth, ep.runs_cleared, ep.entry_id, e.started_at,
                           ROW_NUMBER() OVER (PARTITION BY ep.uuid
                               ORDER BY ep.depth DESC, ep.runs_cleared DESC, e.started_at) AS rk
                    FROM entry_players ep
                    JOIN entries e ON e.id = ep.entry_id
                    JOIN players p ON p.uuid = ep.uuid
                    WHERE e.ended_at IS NOT NULL AND e.started_at >= ? AND (? = 0 OR e.party_size = ?)
                ) WHERE rk = 1
                ORDER BY place, name COLLATE NOCASE LIMIT ?""".formatted(PLAYER_COLUMNS),
                rs -> new DepthRank(rs.getInt("place"), player(rs), rs.getInt("depth"), rs.getInt("runs_cleared"),
                        rs.getLong("entry_id"), rs.getLong("started_at")),
                since, partySize, partySize, limit);
    }

    // ---- bosses ----

    public List<BossStat> bosses() {
        Map<String, long[]> counts = new HashMap<>();
        Map<String, Long> avg = new HashMap<>();
        db.list("""
                SELECT boss, COUNT(*) AS fights, SUM(result = 'kill') AS kills,
                       AVG(CASE WHEN result = 'kill' THEN duration_ms END) AS avg_ms
                FROM boss_fights GROUP BY boss""", rs -> {
            counts.put(rs.getString("boss"), new long[]{rs.getLong("fights"), rs.getLong("kills")});
            double a = rs.getDouble("avg_ms");
            if (!rs.wasNull()) avg.put(rs.getString("boss"), Math.round(a));
            return null;
        });
        record Best(String boss, long entryId, long ms, int partySize) {
        }
        Map<String, Best> best = new HashMap<>();
        db.list("""
                SELECT boss, entry_id, duration_ms, party_size FROM (
                    SELECT bf.*, ROW_NUMBER() OVER (PARTITION BY boss ORDER BY duration_ms, started_at) AS rk
                    FROM boss_fights bf WHERE result = 'kill'
                ) WHERE rk = 1""", rs -> best.put(rs.getString("boss"),
                new Best(rs.getString("boss"), rs.getLong("entry_id"), rs.getLong("duration_ms"), rs.getInt("party_size"))));
        Map<Long, List<PlayerRef>> parties = partiesOf(best.values().stream().map(Best::entryId).toList());

        List<BossStat> out = new ArrayList<>();
        for (Names.Boss boss : Names.BOSSES.values()) {
            long[] c = counts.getOrDefault(boss.id(), new long[2]);
            Best b = best.get(boss.id());
            out.add(new BossStat(boss, c[0], c[1], avg.get(boss.id()),
                    b == null ? null : b.ms(), b == null ? null : b.entryId(), b == null ? null : b.partySize(),
                    b == null ? List.of() : parties.getOrDefault(b.entryId(), List.of())));
        }
        return out;
    }

    /** Everything the boss page shows about one boss, or null for an unknown id. */
    public BossDetail boss(String id) {
        Names.Boss boss = Names.BOSSES.get(id);
        if (boss == null) return null;
        BossStat stat = bosses().stream().filter(b -> b.boss() == boss).findFirst().orElseThrow();
        List<SizeStat> sizes = new ArrayList<>();
        for (int size = 1; size <= 4; size++) {
            int s = size;
            SizeStat row = db.one("""
                    SELECT COUNT(*) AS fights, COALESCE(SUM(result = 'kill'), 0) AS kills,
                           MIN(CASE WHEN result = 'kill' THEN duration_ms END) AS best
                    FROM boss_fights WHERE boss = ? AND party_size = ?""",
                    rs -> new SizeStat(s, rs.getLong("fights"), rs.getLong("kills"),
                            rs.getObject("best") == null ? null : rs.getLong("best")), id, size);
            sizes.add(row);
        }
        long[] awakened = db.one("""
                SELECT COUNT(*) AS fights, COALESCE(SUM(result = 'kill'), 0) AS kills
                FROM boss_fights WHERE boss = ? AND awakened = 1""",
                rs -> new long[]{rs.getLong("fights"), rs.getLong("kills")}, id);
        return new BossDetail(stat, sizes, awakened[0], awakened[1],
                bossFights("boss = ? AND result = 'kill' ORDER BY duration_ms, started_at", id),
                bossFights("boss = ? ORDER BY started_at DESC", id));
    }

    private List<BossFight> bossFights(String where, String id) {
        List<BossFight> rows = db.list("""
                SELECT entry_id, depth, run, floor, awakened, party_size, result, started_at, duration_ms
                FROM boss_fights WHERE %s LIMIT 6""".formatted(where),
                rs -> new BossFight(rs.getLong("entry_id"), rs.getInt("depth"), rs.getInt("run"), rs.getInt("floor"),
                        rs.getInt("awakened") != 0, rs.getInt("party_size"), rs.getString("result"),
                        rs.getLong("started_at"), rs.getLong("duration_ms"), List.of()), id);
        Map<Long, List<PlayerRef>> parties = partiesOf(rows.stream().map(BossFight::entryId).toList());
        return rows.stream().map(f -> f.withParty(parties.getOrDefault(f.entryId(), List.of()))).toList();
    }

    // ---- players ----

    public List<PlayerRow> players(String query) {
        return db.list("""
                SELECT %s, COUNT(ep.entry_id) AS entries, COALESCE(MAX(ep.depth), 0) AS best,
                       COALESCE(SUM(ep.result = 'return'), 0) AS returns, MAX(e.started_at) AS last_played
                FROM players p
                JOIN entry_players ep ON ep.uuid = p.uuid
                JOIN entries e ON e.id = ep.entry_id
                WHERE ? = '' OR instr(lower(p.name), lower(?)) > 0 OR instr(lower(p.nick), lower(?)) > 0
                GROUP BY p.uuid ORDER BY last_played DESC""".formatted(PLAYER_COLUMNS),
                rs -> new PlayerRow(player(rs), rs.getLong("entries"), rs.getInt("best"), rs.getLong("returns"),
                        rs.getLong("last_played")), query, query, query);
    }

    /** The player with this Minecraft name or UUID, or null. Of two accounts with the name, the one that has it now. */
    public PlayerRef findPlayer(String name) {
        return db.one("""
                SELECT %s FROM players p WHERE p.name = ? COLLATE NOCASE OR p.uuid = ?
                ORDER BY p.last_seen DESC""".formatted(PLAYER_COLUMNS), Stats::player, name, name);
    }

    public Profile profile(PlayerRef p) {
        return db.one("""
                SELECT COUNT(*) AS entries, COALESCE(SUM(ep.result = 'return'), 0) AS returns,
                       COALESCE(MAX(ep.depth), 0) AS best_depth, COALESCE(MAX(ep.runs_cleared), 0) AS best_runs,
                       COALESCE(SUM(ep.seals), 0) AS seals, COALESCE(SUM(ep.upper_seals), 0) AS upper,
                       COALESCE(SUM(ep.downs), 0) AS downs, MAX(e.started_at) AS last_played,
                       (SELECT COUNT(*) FROM boss_fights bf JOIN entry_players x
                            ON x.entry_id = bf.entry_id AND x.uuid = ?
                        WHERE bf.result = 'kill' AND bf.depth <= x.depth) AS boss_kills
                FROM entry_players ep JOIN entries e ON e.id = ep.entry_id WHERE ep.uuid = ?""",
                rs -> new Profile(p, rs.getLong("entries"), rs.getLong("returns"), rs.getInt("best_depth"),
                        rs.getInt("best_runs"), rs.getLong("seals"), rs.getLong("upper"), rs.getLong("downs"),
                        rs.getLong("boss_kills"), rs.getObject("last_played") == null ? null : rs.getLong("last_played")),
                p.uuid(), p.uuid());
    }

    public List<Count> weapons(PlayerRef p) {
        return db.list("""
                SELECT weapon, COUNT(*) AS n FROM entry_players
                WHERE uuid = ? AND weapon IS NOT NULL GROUP BY weapon ORDER BY n DESC""",
                rs -> new Count(rs.getString("weapon"), rs.getLong("n")), p.uuid());
    }

    /** Boss fights the player was present for: the fight's depth is one they reached in that entry. */
    public List<PlayerBoss> playerBosses(PlayerRef p) {
        Map<String, PlayerBoss> rows = new LinkedHashMap<>();
        db.list("""
                SELECT bf.boss, COUNT(*) AS fights, SUM(bf.result = 'kill') AS kills,
                       MIN(CASE WHEN bf.result = 'kill' THEN bf.duration_ms END) AS best
                FROM boss_fights bf JOIN entry_players ep ON ep.entry_id = bf.entry_id AND ep.uuid = ?
                WHERE bf.depth <= ep.depth GROUP BY bf.boss""", rs -> {
            long best = rs.getLong("best");
            Long bestMs = rs.wasNull() ? null : best;
            rows.put(rs.getString("boss"), new PlayerBoss(Names.boss(rs.getString("boss")),
                    rs.getLong("fights"), rs.getLong("kills"), bestMs));
            return null;
        }, p.uuid());
        List<PlayerBoss> out = new ArrayList<>();
        for (Names.Boss boss : Names.BOSSES.values()) {
            out.add(rows.getOrDefault(boss.id(), new PlayerBoss(boss, 0, 0, null)));
        }
        return out;
    }

    public List<Entry> playerEntries(PlayerRef p, int limit) {
        return playerEntries(p, EntryOrder.DATE, false, limit, 0);
    }

    /** One page of the player's entries. Depth and runs are the player's own, which can be less than the party's. */
    public List<Entry> playerEntries(PlayerRef p, EntryOrder order, boolean ascending, int limit, int offset) {
        String dir = ascending ? "ASC" : "DESC";
        // Entries still running have no time yet: they go last in either direction.
        String by = switch (order) {
            case DATE -> "e.started_at " + dir;
            case TIME -> "e.ended_at IS NULL, e.ended_at - e.started_at " + dir + ", e.started_at DESC";
            case DEPTH -> "ep.depth " + dir + ", ep.runs_cleared " + dir + ", e.started_at DESC";
            case RUNS -> "ep.runs_cleared " + dir + ", ep.depth " + dir + ", e.started_at DESC";
        };
        return withMembers(db.list("""
                SELECT %s FROM entries e JOIN entry_players ep ON ep.entry_id = e.id AND ep.uuid = ?
                ORDER BY %s LIMIT ? OFFSET ?""".formatted(ENTRY_COLUMNS, by),
                Stats::entry, p.uuid(), limit, offset));
    }

    /** What a player's entry list can be sorted by, with the words for each direction. */
    public enum EntryOrder {
        DATE("date", "날짜", "최근 판부터", "오래된 판부터", false),
        TIME("time", "걸린 시간", "오래 걸린 판부터", "빨리 끝난 판부터", true),
        DEPTH("depth", "깊이", "깊이 간 판부터", "얕은 판부터", false),
        RUNS("runs", "회차", "회차를 많이 깬 판부터", "회차를 적게 깬 판부터", false);

        public final String key;
        public final String label;
        public final String descending;
        public final String ascending;
        /** The direction a first click picks: newest, fastest, deepest, most runs. */
        public final boolean startsAscending;

        EntryOrder(String key, String label, String descending, String ascending, boolean startsAscending) {
            this.key = key;
            this.label = label;
            this.descending = descending;
            this.ascending = ascending;
            this.startsAscending = startsAscending;
        }

        public static EntryOrder of(String key) {
            for (EntryOrder o : values()) if (o.key.equals(key)) return o;
            return DATE;
        }
    }

    public List<Partner> partners(PlayerRef p, int limit) {
        return db.list("""
                SELECT %s, COUNT(*) AS together
                FROM entry_players a
                JOIN entry_players b ON b.entry_id = a.entry_id AND b.uuid <> a.uuid
                JOIN players p ON p.uuid = b.uuid
                WHERE a.uuid = ? GROUP BY b.uuid ORDER BY together DESC LIMIT ?""".formatted(PLAYER_COLUMNS),
                rs -> new Partner(player(rs), rs.getLong("together")), p.uuid(), limit);
    }

    // ---- one entry ----

    public Entry entry(long id) {
        Entry entry = db.one("SELECT " + ENTRY_COLUMNS + " FROM entries e WHERE e.id = ?", Stats::entry, id);
        return entry == null ? null : withMembers(List.of(entry)).getFirst();
    }

    public List<Fight> fights(long entryId) {
        return db.list("""
                SELECT depth, run, floor, boss, awakened, party_size, result, started_at, duration_ms
                FROM boss_fights WHERE entry_id = ? ORDER BY depth""",
                rs -> new Fight(rs.getInt("depth"), rs.getInt("run"), rs.getInt("floor"),
                        Names.boss(rs.getString("boss")), rs.getInt("awakened") != 0, rs.getInt("party_size"),
                        rs.getString("result"), rs.getLong("started_at"), rs.getLong("duration_ms")), entryId);
    }

    // ---- power-ups ----

    /** What each player of an entry took, by UUID. Empty when the file has no power-ups. */
    public Map<String, Build> builds(long entryId) {
        Map<String, List<Pick>> picks = new LinkedHashMap<>();
        if (powers) {
            db.list("SELECT uuid, seq, depth, power, source FROM entry_powers WHERE entry_id = ? ORDER BY uuid, seq",
                    rs -> picks.computeIfAbsent(rs.getString("uuid"), k -> new ArrayList<>()).add(new Pick(
                            rs.getInt("seq"), rs.getInt("depth"), Names.power(rs.getString("power")),
                            rs.getString("source"))), entryId);
        }
        Map<String, Build> out = new HashMap<>();
        picks.forEach((uuid, list) -> {
            Map<Names.Power, Integer> counts = new LinkedHashMap<>();
            for (Pick pick : list) counts.merge(pick.power(), 1, Integer::sum);
            List<PowerStack> stacks = counts.entrySet().stream().map(e -> new PowerStack(e.getKey(), e.getValue()))
                    .sorted(java.util.Comparator.comparingInt((PowerStack st) -> st.power().rarity().rank())
                            .thenComparing(PowerStack::count, java.util.Comparator.reverseOrder()))
                    .toList();
            out.put(uuid, new Build(stacks, list));
        });
        return out;
    }

    /** The power-ups a player ended entries with most often. */
    public List<PlayerPower> playerPowers(PlayerRef p, int limit) {
        if (!powers) return List.of();
        return db.list("""
                SELECT power, COUNT(DISTINCT entry_id) AS entries, COUNT(*) AS stacks
                FROM entry_powers WHERE uuid = ? GROUP BY power ORDER BY entries DESC, stacks DESC LIMIT ?""",
                rs -> new PlayerPower(Names.power(rs.getString("power")), rs.getLong("entries"), rs.getLong("stacks")),
                p.uuid(), limit);
    }

    /** Every power-up and combo over the finished entries of every player. */
    public PowerTable powers(PowerOrder order) {
        record Base(long n, double depth, double ret) {
        }
        Base base = db.one("""
                SELECT COUNT(*) AS n, COALESCE(AVG(depth), 0) AS depth, COALESCE(AVG(result = 'return'), 0) AS ret
                FROM entry_players WHERE result IS NOT NULL""",
                rs -> new Base(rs.getLong("n"), rs.getDouble("depth"), rs.getDouble("ret")));
        Map<String, PowerStat> found = new HashMap<>();
        long picks = 0;
        if (powers) {
            picks = db.count("SELECT COUNT(*) FROM entry_powers");
            db.list("""
                    WITH held AS (
                        SELECT ep.entry_id, ep.uuid, pw.power, COUNT(*) AS stacks, MIN(pw.depth) AS first,
                               ep.depth, ep.result
                        FROM entry_powers pw JOIN entry_players ep ON ep.entry_id = pw.entry_id AND ep.uuid = pw.uuid
                        WHERE ep.result IS NOT NULL GROUP BY ep.entry_id, ep.uuid, pw.power)
                    SELECT power, COUNT(*) AS holders, AVG(stacks) AS stacks, AVG(first) AS first, AVG(depth) AS depth,
                           AVG(result = 'return') AS ret
                    FROM held GROUP BY power""", rs -> {
                Names.Power power = Names.power(rs.getString("power"));
                long holders = rs.getLong("holders");
                found.put(power.id(), new PowerStat(power, holders, base.n() == 0 ? 0 : (double) holders / base.n(),
                        rs.getDouble("stacks"), rs.getDouble("first"), rs.getDouble("depth"), rs.getDouble("ret")));
                return null;
            });
        }
        List<PowerStat> rows = new ArrayList<>();
        for (Names.Power power : Names.POWERS.values()) {
            rows.add(found.getOrDefault(power.id(), new PowerStat(power, 0, 0, 0, null, null, 0)));
        }
        for (PowerStat stat : found.values()) {
            if (!Names.POWERS.containsKey(stat.power().id())) rows.add(stat);
        }
        java.util.Comparator<PowerStat> by = switch (order) {
            case CATEGORY -> null;
            case RATE -> java.util.Comparator.comparingDouble(PowerStat::rate).reversed();
            case DEPTH -> java.util.Comparator.comparing((PowerStat st) -> st.depth() == null ? -1 : st.depth()).reversed();
            case RETURN -> java.util.Comparator.comparing((PowerStat st) -> st.holders() == 0 ? -1 : st.returnRate()).reversed();
        };
        if (by != null) rows.sort(by);

        List<ComboStat> comboRows = new ArrayList<>();
        for (Names.Combo combo : Names.COMBOS.values()) {
            if (!combos) {
                comboRows.add(new ComboStat(combo, 0, 0, null, 0));
                continue;
            }
            comboRows.add(db.one("""
                    SELECT COUNT(*) AS n, AVG(depth) AS depth, COALESCE(AVG(result = 'return'), 0) AS ret
                    FROM entry_players WHERE result IS NOT NULL AND ',' || combos || ',' LIKE ?""", rs -> {
                long n = rs.getLong("n");
                return new ComboStat(combo, n, base.n() == 0 ? 0 : (double) n / base.n(),
                        n == 0 ? null : rs.getDouble("depth"), rs.getDouble("ret"));
            }, "%," + combo.id() + ",%"));
        }
        return new PowerTable(base.n(), base.depth(), base.ret(), picks, rows, comboRows, order);
    }

    /** What the power-up table can be sorted by. */
    public enum PowerOrder {
        CATEGORY("category", "분류"), RATE("rate", "보유율"), DEPTH("depth", "평균 깊이"), RETURN("return", "귀환율");

        public final String key;
        public final String label;

        PowerOrder(String key, String label) {
            this.key = key;
            this.label = label;
        }

        public String link() {
            return this == CATEGORY ? "/powers" : "/powers?sort=" + key;
        }

        public static PowerOrder of(String key) {
            for (PowerOrder o : values()) if (o.key.equals(key)) return o;
            return CATEGORY;
        }
    }

    // ---- mapping ----

    private static Entry entry(ResultSet rs) throws SQLException {
        long ended = rs.getLong("ended_at");
        Long endedAt = rs.wasNull() ? null : ended;
        return new Entry(rs.getLong("id"), rs.getLong("started_at"), endedAt, rs.getInt("party_size"),
                rs.getString("outcome"), rs.getInt("runs_cleared"), rs.getInt("max_depth"), List.of());
    }

    private static PlayerRef player(ResultSet rs) throws SQLException {
        return new PlayerRef(rs.getString("uuid"), rs.getString("name"), rs.getString("nick"), rs.getString("page"));
    }

    /** Fills in each entry's members with one query. */
    private List<Entry> withMembers(List<Entry> entries) {
        if (entries.isEmpty()) return entries;
        String ids = entries.stream().map(e -> Long.toString(e.id())).collect(Collectors.joining(","));
        Map<Long, List<Member>> members = new HashMap<>();
        db.list("""
                SELECT ep.*, %s FROM entry_players ep JOIN players p ON p.uuid = ep.uuid
                WHERE ep.entry_id IN (%s) ORDER BY ep.depth DESC, p.name""".formatted(PLAYER_COLUMNS, ids), rs -> {
            int tier = rs.getInt("weapon_tier");
            Integer weaponTier = rs.wasNull() ? null : tier;
            members.computeIfAbsent(rs.getLong("entry_id"), k -> new ArrayList<>()).add(new Member(
                    player(rs), rs.getString("result"), rs.getInt("depth"), rs.getInt("runs_cleared"),
                    rs.getInt("downs"), rs.getString("weapon"), weaponTier, rs.getInt("seals"),
                    rs.getInt("upper_seals"), rs.getInt("feathers"), combos ? combos(rs.getString("combos")) : List.of()));
            return null;
        });
        return entries.stream().map(e -> new Entry(e.id(), e.startedAt(), e.endedAt(), e.partySize(), e.outcome(),
                e.runsCleared(), e.maxDepth(), members.getOrDefault(e.id(), List.of()))).toList();
    }

    private static List<Names.Combo> combos(String stored) {
        if (stored == null || stored.isBlank()) return List.of();
        return java.util.Arrays.stream(stored.split(",")).map(String::trim).filter(id -> !id.isEmpty())
                .map(Names::combo).toList();
    }

    private Map<Long, List<PlayerRef>> partiesOf(List<Long> entryIds) {
        Map<Long, List<PlayerRef>> out = new HashMap<>();
        if (entryIds.isEmpty()) return out;
        String ids = entryIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        db.list("""
                SELECT ep.entry_id, %s FROM entry_players ep JOIN players p ON p.uuid = ep.uuid
                WHERE ep.entry_id IN (%s) ORDER BY p.name""".formatted(PLAYER_COLUMNS, ids), rs -> {
            out.computeIfAbsent(rs.getLong("entry_id"), k -> new ArrayList<>()).add(player(rs));
            return null;
        });
        return out;
    }
}
