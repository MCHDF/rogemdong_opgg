package moe.mchdf.web;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What the pages show. Built by {@link Stats}, read by the jte templates. */
public final class Model {

    /** The Discord account a visitor signed in with. */
    public record Account(String id, String username, String name, String avatar) {
        /** The picture on Discord's CDN, or null when the account has none (the initial shows). */
        public String avatarUrl() {
            return avatar == null ? null : "https://cdn.discordapp.com/avatars/" + id + "/" + avatar + ".png?size=80";
        }

        public String initial() {
            return name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase();
        }
    }

    /**
     * Who is looking at the page, for the header.
     *
     * @param canLogin whether signing in is set up; without it the header shows no account at all
     * @param account  the signed-in account, or null
     * @param admin    whether that account may remove entries
     * @param here     this page's path and query, to come back to
     */
    public record Viewer(boolean canLogin, Account account, boolean admin, String here) {
        public String loginUrl() {
            return "/login?to=" + URLEncoder.encode(here, StandardCharsets.UTF_8);
        }
    }

    /** @param page what follows /players/ in the address of their page: the name, or the UUID when another account has it now */
    public record PlayerRef(String uuid, String name, String nick, String page) {
        /** The /nick when set, otherwise the Minecraft name. */
        public String display() {
            return nick != null && !nick.isBlank() ? nick : name;
        }

        public boolean hasNick() {
            return nick != null && !nick.isBlank() && !nick.equals(name);
        }

        public String url() {
            return "/players/" + page;
        }

        /** The face cut from the skin the plugin stored; 404 (and the initial shows) when there is none. */
        public String head() {
            return "/heads/" + uuid + ".png";
        }
    }

    public record Member(PlayerRef player, String result, int depth, int runsCleared, int downs,
                         String weapon, Integer weaponTier, int seals, int upperSeals, int feathers,
                         List<Names.Combo> combos) {
    }

    public record Entry(long id, long startedAt, Long endedAt, int partySize, String outcome,
                        int runsCleared, int maxDepth, List<Member> members) {

        public boolean inProgress() {
            return endedAt == null;
        }

        public long durationMs() {
            return (endedAt != null ? endedAt : System.currentTimeMillis()) - startedAt;
        }

        public String outcomeCss() {
            return outcome == null ? "live" : outcome;
        }

        /** What the player did in this entry, or null when they were not in it. */
        public Member member(PlayerRef p) {
            return members.stream().filter(m -> m.player().uuid().equals(p.uuid())).findFirst().orElse(null);
        }

        public String url() {
            return "/entries/" + id;
        }
    }

    public record Fight(int depth, int run, int floor, Names.Boss boss, boolean awakened, int partySize,
                        String result, long startedAt, long durationMs) {
    }

    public record Totals(long entries, long entriesThisWeek, long bossKills, long players, long runsCleared,
                         int bestDepth) {
    }

    /** One depth of the descent chart: how many finished entries got at least this deep. */
    public record Step(int depth, long reached, double share, boolean andDeeper) {
        public Names.Zone zone() {
            return Names.Zone.of(depth);
        }

        public String label() {
            return "D" + depth + (andDeeper ? "+" : "");
        }

        /** Bar width in percent, never so thin that a reached depth disappears. */
        public double width() {
            return Math.max(0.8, Math.round(share * 1000) / 10.0);
        }
    }

    /**
     * How deep finished entries got. halfDepth is the first depth fewer than half of them reached, 0 if none;
     * deepest is the record, which can be below the last row.
     */
    public record Descent(List<Step> steps, long total, int halfDepth, int deepest) {
        /** The rows of one zone, top to bottom. */
        public List<Step> steps(Names.Zone zone) {
            return steps.stream().filter(s -> s.zone() == zone).toList();
        }
    }

    /** The best finished entry for one party size. */
    public record SizeRecord(int partySize, Entry entry) {
    }

    /** A player's deepest entry. Two who got equally deep in the same entry share a rank, and the next one is skipped. */
    public record DepthRank(int rank, PlayerRef player, int depth, int runsCleared, long entryId, long at) {
    }

    public record PlayerRow(PlayerRef player, long entries, int bestDepth, long returns, long lastPlayed) {
    }

    public record BossStat(Names.Boss boss, long fights, long kills, Long avgKillMs, Long bestMs,
                           Long bestEntryId, Integer bestPartySize, List<PlayerRef> bestParty) {
        public double killRate() {
            return fights == 0 ? 0 : (double) kills / fights;
        }
    }

    /** A boss's record for one party size. */
    public record SizeStat(int partySize, long fights, long kills, Long bestMs) {
        public double killRate() {
            return fights == 0 ? 0 : (double) kills / fights;
        }
    }

    /** One fight against a boss, with the party of its entry. */
    public record BossFight(long entryId, int depth, int run, int floor, boolean awakened, int partySize,
                            String result, long startedAt, long durationMs, List<PlayerRef> party) {
        public BossFight withParty(List<PlayerRef> party) {
            return new BossFight(entryId, depth, run, floor, awakened, partySize, result, startedAt, durationMs, party);
        }
    }

    public record BossDetail(BossStat stat, List<SizeStat> sizes, long awakenedFights, long awakenedKills,
                             List<BossFight> fastest, List<BossFight> recent) {
    }

    public record Profile(PlayerRef player, long entries, long returns, int bestDepth, int bestRuns,
                          long seals, long upperSeals, long downs, long bossKills, Long lastPlayed) {
        public double returnRate() {
            return entries == 0 ? 0 : (double) returns / entries;
        }
    }

    /** One page of a player's entries in the chosen order. Pages count from 1. */
    public record EntryPage(String path, List<Entry> entries, Stats.EntryOrder order, boolean ascending, int page,
                            int pages, long total) {
        /** Link to this list with another order, page or direction; the anchor keeps the list in view. */
        public String link(Stats.EntryOrder order, boolean ascending, int page) {
            StringBuilder q = new StringBuilder();
            if (order != Stats.EntryOrder.DATE) q.append("&sort=").append(order.key);
            if (ascending != order.startsAscending) q.append("&dir=").append(ascending ? "asc" : "desc");
            if (page > 1) q.append("&page=").append(page);
            return path + (q.isEmpty() ? "" : "?" + q.substring(1)) + "#records";
        }

        public String page(int page) {
            return link(order, ascending, page);
        }

        /** Clicking the order in use flips it; another order starts from its natural direction, first page. */
        public String sortBy(Stats.EntryOrder other) {
            return other == order ? link(order, !ascending, 1) : link(other, other.startsAscending, 1);
        }

        public String describe() {
            return ascending ? order.ascending : order.descending;
        }

    }

    /** What the list of every entry is narrowed to. 0, null and "" mean any. */
    public record EntryFilter(int size, String outcome, Names.Zone zone, String name) {

        public static final List<String> OUTCOMES = List.of("return", "wipe", "abandon");
        private static final int MAX_NAME = 40;

        /** Reads a filter from query parameters; anything unknown counts as any. */
        public static EntryFilter of(int size, String outcome, String zone, String name) {
            String n = name == null ? "" : name.strip();
            return new EntryFilter(size, outcome != null && OUTCOMES.contains(outcome) ? outcome : null, Names.Zone.byCss(zone),
                    n.length() > MAX_NAME ? n.substring(0, MAX_NAME) : n);
        }

        public EntryFilter withSize(int size) {
            return new EntryFilter(size, outcome, zone, name);
        }

        public EntryFilter withOutcome(String outcome) {
            return new EntryFilter(size, outcome, zone, name);
        }

        public EntryFilter withZone(Names.Zone zone) {
            return new EntryFilter(size, outcome, zone, name);
        }

        public EntryFilter withoutName() {
            return new EntryFilter(size, outcome, zone, "");
        }

        public boolean any() {
            return size == 0 && outcome == null && zone == null && name.isEmpty();
        }

        /** Whether the player is one the name filter asks for, so the list can point them out. */
        public boolean names(PlayerRef p) {
            String n = name.toLowerCase(Locale.ROOT);
            return !n.isEmpty() && (p.name().toLowerCase(Locale.ROOT).contains(n)
                    || p.nick() != null && p.nick().toLowerCase(Locale.ROOT).contains(n));
        }

        public String url(int page) {
            StringBuilder q = new StringBuilder();
            if (size > 0) q.append("&size=").append(size);
            if (outcome != null) q.append("&result=").append(outcome);
            if (zone != null) q.append("&zone=").append(zone.css);
            if (!name.isEmpty()) q.append("&name=").append(URLEncoder.encode(name, StandardCharsets.UTF_8));
            if (page > 1) q.append("&page=").append(page);
            return "/entries" + (q.isEmpty() ? "" : "?" + q.substring(1));
        }

        public String url() {
            return url(1);
        }
    }

    /** One page of every entry, newest first; the ones still going on are kept apart. */
    public record EntryLog(EntryFilter filter, List<Entry> live, List<Entry> finished, long total, int page, int pages) {
    }

    /** Page numbers to show: the first, the last and two around the current one; 0 marks a gap. */
    public static List<Integer> pageNumbers(int page, int pages) {
        List<Integer> out = new ArrayList<>();
        for (int i = 1; i <= pages; i++) {
            if (i == 1 || i == pages || Math.abs(i - page) <= 2) out.add(i);
            else if (!out.isEmpty() && out.getLast() != 0) out.add(0);
        }
        return out;
    }

    public record Count(String key, long count) {
    }

    public record PlayerBoss(Names.Boss boss, long fights, long kills, Long bestMs) {
    }

    public record Partner(PlayerRef player, long together) {
    }

    // ---- power-ups ----

    /** One power-up a player ended with, and how many of it. */
    public record PowerStack(Names.Power power, int count) {
        public boolean maxed() {
            return count >= power.max();
        }
    }

    /** One power-up taken, in the order of the entry. */
    public record Pick(int seq, int depth, Names.Power power, String source) {
    }

    /** The picks of one depth, for the "taken in order" list. */
    public record PickGroup(int depth, List<Pick> picks) {
    }

    /** What one player took in one entry: the final stacks (rarest first) and the picks in order. */
    public record Build(List<PowerStack> stacks, List<Pick> picks) {
        public List<PickGroup> byDepth() {
            List<PickGroup> out = new java.util.ArrayList<>();
            for (Pick pick : picks) {
                if (out.isEmpty() || out.getLast().depth() != pick.depth()) {
                    out.add(new PickGroup(pick.depth(), new java.util.ArrayList<>()));
                }
                out.getLast().picks().add(pick);
            }
            return out;
        }

        public int total() {
            return picks.size();
        }
    }

    /** How often a player ended an entry holding a power-up. */
    public record PlayerPower(Names.Power power, long entries, long stacks) {
    }

    /**
     * One power-up over every finished entry of every player: how many held it at the end (rate of all), its
     * average stacks, the average depth it was first taken on, and how deep and how often to the exit its
     * holders went.
     */
    public record PowerStat(Names.Power power, long holders, double rate, double stacks, Double firstDepth,
                            Double depth, double returnRate) {
    }

    public record ComboStat(Names.Combo combo, long holders, double rate, Double depth, double returnRate) {
    }

    /** The power-up page: the base all rates are of, the rows in the chosen order and the combos. */
    public record PowerTable(long base, double baseDepth, double baseReturn, long picks, List<PowerStat> rows,
                             List<ComboStat> combos, Stats.PowerOrder order) {
    }

    private Model() {
    }
}
