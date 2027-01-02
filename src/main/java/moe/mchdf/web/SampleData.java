package moe.mchdf.web;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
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
    private final PreparedStatement insertPower;

    private SampleData(Connection c) throws Exception {
        this.c = c;
        insertEntry = c.prepareStatement("""
                INSERT INTO entries (started_at, ended_at, party_size, outcome, runs_cleared, max_depth)
                VALUES (?, ?, ?, ?, ?, ?)""", Statement.RETURN_GENERATED_KEYS);
        insertMember = c.prepareStatement("""
                INSERT INTO entry_players (entry_id, uuid, result, depth, runs_cleared, downs, weapon, weapon_tier,
                    seals, upper_seals, feathers, combos) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""");
        insertPower = c.prepareStatement("""
                INSERT INTO entry_powers (entry_id, uuid, seq, depth, power, source, picked_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)""");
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
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO players (uuid, name, nick, last_seen, skin) VALUES (?, ?, ?, ?, ?)")) {
            for (Sample s : PLAYERS) {
                ps.setString(1, uuid(s));
                ps.setString(2, s.name);
                ps.setString(3, s.nick);
                ps.setLong(4, now - random.nextInt(3) * day);
                // One player has no skin stored yet, so the initial fallback shows up too.
                ps.setBytes(5, s.name.equals("chopa") ? null : skin(s.name));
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
        final Map<String, Integer> powers = new LinkedHashMap<>();
        final List<Object[]> picks = new ArrayList<>();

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
                // Power-ups on the way: the floor's pick (two of four, 귀함 or better, on a new run's first
                // floor; none on the entry's very first floor), then now and then a treasure room, an altar, a shop.
                for (State st : standing) {
                    if (run > 1 && floor == 1) {
                        offer(st, depth, "run", size, t, true, false);
                        offer(st, depth, "run", size, t, true, false);
                    } else if (depth > 1) {
                        offer(st, depth, "floor", size, t, false, false);
                    }
                    long at = t + 60_000L + random.nextInt(120_000);
                    if (random.nextDouble() < 0.45) offer(st, depth, "treasure", size, at, false, true);
                    if (random.nextDouble() < 0.08) offer(st, depth, "altar", size, at + 30_000, false, true);
                    if (random.nextDouble() < 0.18) offer(st, depth, "shop", size, at + 60_000, false, true);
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
                List<Names.Boss> bosses = Names.BOSSES.values().stream().filter(b -> b.zone() == zone && !b.drawn()).toList();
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
                for (State st : standing(party)) {
                    offer(st, depth, "boss", size, t + 5_000, false, false);
                }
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
            insertMember.setString(12, combos(st));
            insertMember.executeUpdate();
            int seq = 0;
            for (Object[] pick : st.picks) {
                insertPower.setLong(1, id);
                insertPower.setString(2, uuid(st.sample));
                insertPower.setInt(3, ++seq);
                insertPower.setInt(4, (int) pick[0]);
                insertPower.setString(5, (String) pick[1]);
                insertPower.setString(6, (String) pick[2]);
                insertPower.setLong(7, (long) pick[3]);
                insertPower.executeUpdate();
            }
        }
        for (Object[] f : fights) {
            insertFight.setLong(1, id);
            for (int i = 0; i < f.length; i++) {
                insertFight.setObject(i + 2, f[i]);
            }
            insertFight.executeUpdate();
        }
    }

    /**
     * Draws a made-up 64x64 skin: only the head front and the hat layer over it, which is all the site reads.
     * Each name always gets the same face.
     */
    private static byte[] skin(String name) throws java.io.IOException {
        Random r = new Random(name.hashCode());
        int[] tones = {0xF2C9A0, 0xE0AC80, 0xC68E62, 0x9E6B47, 0xF5D7BE};
        int[] hairs = {0x2B1B12, 0x4A2F1F, 0x7A4B26, 0xC9A15A, 0x1C1C24, 0xB5462E, 0xE8E2D0, 0x3B5A8F};
        int[] eyes = {0x3A6FD8, 0x3E8E4E, 0x5B3A1E, 0x7A42C2, 0x2F2F38};
        int tone = tones[r.nextInt(tones.length)];
        int hair = hairs[r.nextInt(hairs.length)];
        int eye = eyes[r.nextInt(eyes.length)];
        int fringe = r.nextInt(3);
        int extra = r.nextInt(5); // 0 none, 1 iron helmet, 2 hood, 3 headband, 4 glasses
        int cloth = new int[]{0x3C6E91, 0x8E3B46, 0x4F7A3A, 0x6B4E9B, 0xC27A2C}[r.nextInt(5)];

        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                int c = tone;
                boolean hairPx = y < 2 || (y == 2 && (x < 1 + fringe || x > 6 - (fringe == 2 ? 2 : 0)))
                        || ((x == 0 || x == 7) && y < 4 + fringe % 2);
                if (hairPx) c = hair;
                if (y == 4 && (x == 1 || x == 6)) c = 0xFFFFFF;
                if (y == 4 && (x == 2 || x == 5)) c = eye;
                if (y == 5 && (x == 3 || x == 4)) c = shade(tone, 0.86);
                if (y == 6 && (x == 3 || x == 4)) c = shade(tone, 0.62);
                img.setRGB(8 + x, 8 + y, 0xFF000000 | shade(c, 0.93 + r.nextDouble() * 0.12));

                int hat = 0;
                switch (extra) {
                    case 1 -> { // iron helmet: dome and cheek guards
                        if (y < 2 || ((x == 0 || x == 7) && y < 6)) hat = shade(0xB9BEC6, y == 0 ? 1.08 : 0.92);
                        if (y == 1 && x > 0 && x < 7) hat = 0x8D939C;
                    }
                    case 2 -> { // hood shading the forehead
                        if (y < 2 || x == 0 || x == 7) hat = shade(cloth, x == 0 || x == 7 ? 0.8 : 1.0);
                    }
                    case 3 -> { // headband
                        if (y == 2) hat = cloth;
                    }
                    case 4 -> { // glasses
                        if (y == 4 && x != 3 && x != 4) hat = (x == 1 || x == 6) ? 0x2A2A2A : 0x9FD3E8;
                        if (y == 4 && (x == 3 || x == 4)) hat = 0x2A2A2A;
                    }
                    default -> {
                    }
                }
                if (hat != 0) img.setRGB(40 + x, 8 + y, 0xFF000000 | shade(hat, 0.95 + r.nextDouble() * 0.1));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    private static int shade(int rgb, double f) {
        int red = (int) Math.min(255, (rgb >> 16 & 0xFF) * f);
        int green = (int) Math.min(255, (rgb >> 8 & 0xFF) * f);
        int blue = (int) Math.min(255, (rgb & 0xFF) * f);
        return red << 16 | green << 8 | blue;
    }

    /**
     * One taken power-up, rolled loosely like PowerRoller: a rarity by the depth's zone (귀함 or better for a new
     * run, 거래 only where trades are allowed), then one the player can still take. Each sample player leans to one
     * category, so their pages differ.
     */
    private void offer(State st, int depth, String source, int partySize, long at, boolean rareUp, boolean trades) {
        double[] w = switch (Names.Zone.of(depth)) {
            case SHALLOW -> new double[]{0.78, 0.20, 0.02, 0.06};
            case MIDDLE -> new double[]{0.65, 0.30, 0.05, 0.07};
            case DEEP -> new double[]{0.50, 0.40, 0.10, 0.08};
            case ABYSS -> new double[]{0.40, 0.45, 0.15, 0.08};
        };
        if (rareUp) w[0] = 0;
        if (!trades) w[3] = 0;
        double sum = w[0] + w[1] + w[2] + w[3];
        for (int i = 0; i < w.length; i++) w[i] /= sum;
        Names.Category leaning = Names.Category.values()[Math.floorMod(st.sample.name.hashCode(), 5)];
        for (int tries = 0; tries < 4; tries++) {
            Names.Rarity rarity = Names.Rarity.values()[pick(w)];
            List<Names.Power> can = Names.POWERS.values().stream()
                    .filter(p -> p.rarity() == rarity && st.powers.getOrDefault(p.id(), 0) < p.max())
                    .filter(p -> p.family() == null || p.family().equals(st.weapon))
                    .filter(p -> p.category() != Names.Category.PARTY || partySize > 1)
                    .toList();
            if (can.isEmpty()) continue;
            double total = 0;
            for (Names.Power p : can) total += p.category() == leaning ? 3 : 1;
            double r = random.nextDouble() * total;
            for (Names.Power p : can) {
                r -= p.category() == leaning ? 3 : 1;
                if (r < 0) {
                    st.powers.merge(p.id(), 1, Integer::sum);
                    st.picks.add(new Object[]{depth, p.id(), source, at});
                    return;
                }
            }
        }
    }

    /** The combos the player's power-ups complete, as the plugin would store them. */
    private static String combos(State st) {
        List<String> on = new ArrayList<>();
        for (Names.Combo combo : Names.COMBOS.values()) {
            boolean met = combo.parts().stream().allMatch(part -> {
                String[] kv = part.split(":");
                return st.powers.getOrDefault(kv[0], 0) >= Integer.parseInt(kv[1]);
            });
            if (met) on.add(combo.id());
        }
        return on.isEmpty() ? null : String.join(",", on);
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
