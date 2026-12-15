package moe.mchdf.web;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Writes a dungeon.db full of made-up entries, so the site can be built and tried before the plugin records
 * anything. The simulation follows the plugin's rules loosely: 3~5 floors per run, depth zones that pick the boss
 * pool, run rewards of 6 seals, 1 (later 3) upper seals and 2 feathers, normal seals per boss on a failed run.
 *
 * Usage: SampleData [file] [entries]  (defaults: dungeon.db, 420)
 */
public final class SampleData {

    private record Sample(String name, String nick, double skill, String weapon) {
    }

    private static final List<Sample> PLAYERS = List.of(
            new Sample("Haneul_", "하늘", 1.22, "sword"),
            new Sample("mochi_dev", "모찌", 1.10, "bow"),
            new Sample("Bamtol", null, 1.05, "axe"),
            new Sample("SoraKim", "소라", 1.15, "resonance"),
            new Sample("dduk_bokki", "떡볶이", 0.92, "trident"),
            new Sample("Nyang2", null, 0.98, "bow"),
            new Sample("Gamja_Lord", "감자대장", 1.00, "axe"),
            new Sample("kkomi", null, 0.88, "sword"),
            new Sample("PinkSalmon", "연어", 1.08, "trident"),
            new Sample("IronJun", null, 1.18, "sword"),
            new Sample("seol_a", "설아", 1.03, "resonance"),
            new Sample("Dalbit", "달빛", 0.95, "bow"),
            new Sample("chopa", null, 0.85, "axe"),
            new Sample("yuzu_tea", "유자차", 1.00, "resonance"),
            new Sample("Hodu", "호두", 0.94, "sword"));

    private static final String[] WEAPONS = {"sword", "axe", "trident", "bow", "resonance"};

    private final Random random = new Random(20261215L);
    private final Connection c;
    private final PreparedStatement insertEntry;
    private final PreparedStatement insertMember;
    private final PreparedStatement insertFight;

    private SampleData(Connection c) throws Exception {
        this.c = c;
        insertEntry = c.prepareStatement("""
                INSERT INTO entries (started_at, ended_at, party_size, outcome, runs_cleared, max_depth)
                VALUES (?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS);
        insertMember = c.prepareStatement("""
                INSERT INTO entry_players (entry_id, uuid, result, depth, runs_cleared, downs, weapon, weapon_tier,
                    seals, upper_seals, feathers) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""");
        insertFight = c.prepareStatement("""
                INSERT INTO boss_fights (entry_id, depth, run, floor, boss, awakened, party_size, result, started_at,
                    duration_ms) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""");
    }

    public static void main(String[] args) throws Exception {
        Path file = Path.of(args.length > 0 ? args[0] : "dungeon.db");
        int count = args.length > 1 ? Integer.parseInt(args[1]) : 420;
        for (String suffix : new String[]{"", "-wal", "-shm"}) {
            Files.deleteIfExists(Path.of(file + suffix));
        }
        try (Db db = Db.openWritable(file)) {
            db.createSchema();
            try (Connection c = db.connection()) {
                c.setAutoCommit(false);
                count = new SampleData(c).fill(count);
                c.commit();
            }
        }
        System.out.println("Wrote " + count + " sample entries to " + file.toAbsolutePath());
    }

    private static String uuid(Sample s) {
        return UUID.nameUUIDFromBytes(("sample:" + s.name).getBytes()).toString();
    }

    /** Returns how many entries were written. */
    private int fill(int count) throws Exception {
        long now = System.currentTimeMillis();
        long day = 86_400_000L;
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO players (uuid, name, nick, last_seen) VALUES (?, ?, ?, ?)")) {
            for (Sample s : PLAYERS) {
                ps.setString(1, uuid(s));
                ps.setString(2, s.name);
                ps.setString(3, s.nick);
                ps.setLong(4, now - random.nextInt(3) * day);
                ps.executeUpdate();
            }
        }
        // Spread over the last 60 days, mostly in the evening (KST), oldest first.
        List<Long> starts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            long dayStart = now - (long) (Math.pow(random.nextDouble(), 0.8) * 60) * day;
            dayStart -= Math.floorMod(dayStart + 9 * 3_600_000L, day); // KST midnight
            int hour = random.nextDouble() < 0.8 ? 19 + random.nextInt(5) : 12 + random.nextInt(7);
            starts.add(dayStart + hour * 3_600_000L + random.nextInt(3_600_000));
        }
        starts.removeIf(t -> t > now - 3_600_000L);
        starts.sort(Long::compare);
        for (long start : starts) {
            simulate(start, false);
        }
        simulate(now - 14 * 60_000L, true); // one party still inside
        return starts.size() + 1;
    }

    private static final class State {
        final Sample sample;
        String result;
        int depth;
        int runsCleared;
        int downs;
        String weapon;
        int tier = 1;
        int seals;
        int upper;
        int feathers;

        State(Sample sample) {
            this.sample = sample;
        }
    }

    private void simulate(long start, boolean live) throws Exception {
        int size = pick(new double[]{0.32, 0.30, 0.24, 0.14}) + 1;
        List<Sample> pool = new ArrayList<>(PLAYERS);
        java.util.Collections.shuffle(pool, random);
        Map<Sample, State> party = new LinkedHashMap<>();
        double skill = 0;
        for (Sample s : pool.subList(0, size)) {
            State st = new State(s);
            st.weapon = random.nextDouble() < 0.65 ? s.weapon : WEAPONS[random.nextInt(WEAPONS.length)];
            party.put(s, st);
            skill += s.skill;
        }
        skill = skill / size + 0.03 * (size - 1);

        long t = start + 40_000;
        int depth = 0;
        int run = 1;
        int runsCleared = 0;
        String outcome = null;
        List<Object[]> fights = new ArrayList<>();
        int floorsLeftLive = live ? 2 + random.nextInt(3) : Integer.MAX_VALUE;

        entry:
        while (true) {
            int floors = 3 + random.nextInt(3);
            int bossesBeaten = 0;
            for (int floor = 1; floor <= floors; floor++) {
                depth++;
                if (live && --floorsLeftLive < 0) {
                    break entry;
                }
                List<State> standing = standing(party);
                for (State st : standing) {
                    st.depth = depth;
                    st.tier = Math.max(st.tier, tierFor(run, depth));
                }
                t += (3 + random.nextInt(4)) * 60_000L; // rooms before the boss

                // Now and then someone gives up or drops out on the way.
                if (standing.size() > 1 && random.nextDouble() < 0.025) {
                    State st = standing.get(random.nextInt(standing.size()));
                    st.result = random.nextBoolean() ? "gave_up" : "quit";
                    st.seals += bossesBeaten;
                    standing = standing(party);
                }

                Names.Zone zone = Names.Zone.of(depth);
                List<Names.Boss> bosses = Names.BOSSES.values().stream().filter(b -> b.zone() == zone).toList();
                Names.Boss boss = bosses.get(random.nextInt(bosses.size()));
                boolean awakened = run >= 2 && random.nextDouble() < 0.3;
                double win = Math.min(0.985, 1.02 * skill - 0.028 * depth - 0.04 * (run - 1) - (awakened ? 0.05 : 0));
                boolean killed = random.nextDouble() < win;
                double base = switch (zone) {
                    case SHALLOW -> 70;
                    case MIDDLE -> 100;
                    case DEEP -> 140;
                    case ABYSS -> 190;
                };
                long duration = (long) (base * 1000 * (0.65 + random.nextDouble() * 0.9) / skill * (awakened ? 1.25 : 1));
                fights.add(new Object[]{depth, run, floor, boss.id(), awakened ? 1 : 0, standing.size(),
                        killed ? "kill" : "wipe", t, killed ? duration : (long) (duration * (0.4 + random.nextDouble() * 0.6))});
                t += duration;
                if (!killed) {
                    for (State st : standing) {
                        st.result = "dead";
                        st.seals += bossesBeaten;
                    }
                    outcome = party.values().stream().anyMatch(s -> "return".equals(s.result)) ? "return" : "wipe";
                    break entry;
                }
                bossesBeaten++;
                for (State st : standing) {
                    if (standing.size() > 1 && random.nextDouble() < 0.12 + 0.01 * depth) {
                        st.downs++;
                    }
                }
                t += 20_000;
            }
            runsCleared++;
            for (State st : standing(party)) {
                st.runsCleared = runsCleared;
                st.seals += 6;
                st.upper += run == 1 ? 1 : 3;
                st.feathers += 2;
            }
            double goOn = Math.max(0.1, 0.62 * skill - 0.12 * (run - 1));
            if (random.nextDouble() >= goOn) {
                for (State st : standing(party)) {
                    st.result = "return";
                }
                outcome = "return";
                break;
            }
            run++;
        }
        if (!live && outcome == null) {
            outcome = "abandon";
        }
        if (!live && "wipe".equals(outcome) && party.values().stream().allMatch(s -> !"dead".equals(s.result))) {
            outcome = "abandon";
        }

        insertEntry.setLong(1, start);
        if (live) insertEntry.setNull(2, java.sql.Types.INTEGER);
        else insertEntry.setLong(2, t + 15_000);
        insertEntry.setInt(3, size);
        insertEntry.setString(4, live ? null : outcome);
        insertEntry.setInt(5, runsCleared);
        insertEntry.setInt(6, live ? depth - 1 : depth);
        insertEntry.executeUpdate();
        long id;
        try (ResultSet keys = insertEntry.getGeneratedKeys()) {
            keys.next();
            id = keys.getLong(1);
        }
        for (State st : party.values()) {
            insertMember.setLong(1, id);
            insertMember.setString(2, uuid(st.sample));
            insertMember.setString(3, live ? st.result : st.result == null ? "gave_up" : st.result);
            insertMember.setInt(4, st.depth);
            insertMember.setInt(5, st.runsCleared);
            insertMember.setInt(6, st.downs);
            insertMember.setString(7, st.weapon);
            insertMember.setInt(8, st.tier);
            insertMember.setInt(9, live ? 0 : st.seals);
            insertMember.setInt(10, live ? 0 : st.upper);
            insertMember.setInt(11, live ? 0 : st.feathers);
            insertMember.executeUpdate();
        }
        for (Object[] f : fights) {
            insertFight.setLong(1, id);
            for (int i = 0; i < f.length; i++) {
                insertFight.setObject(i + 2, f[i]);
            }
            insertFight.executeUpdate();
        }
    }

    private static List<State> standing(Map<Sample, State> party) {
        return party.values().stream().filter(s -> s.result == null).toList();
    }

    /** WeaponSpec: run 1 tops out at tier 3 by depth zone, then tier 4/5/6 open on runs 2/3/4. */
    private int tierFor(int run, int depth) {
        int cap = run >= 4 ? 6 : run == 3 ? 5 : run == 2 ? 4 : depth <= 2 ? 2 : 3;
        return Math.max(1, cap - (random.nextDouble() < 0.45 ? 1 : 0));
    }

    private int pick(double[] weights) {
        double r = random.nextDouble();
        for (int i = 0; i < weights.length; i++) {
            r -= weights[i];
            if (r < 0) return i;
        }
        return weights.length - 1;
    }
}
