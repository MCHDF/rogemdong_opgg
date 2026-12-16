package moe.mchdf.web;

import java.util.List;

/** What the pages show. Built by {@link Stats}, read by the jte templates. */
public final class Model {

    public record PlayerRef(String uuid, String name, String nick) {
        /** The /nick when set, otherwise the Minecraft name. */
        public String display() {
            return nick != null && !nick.isBlank() ? nick : name;
        }

        public boolean hasNick() {
            return nick != null && !nick.isBlank() && !nick.equals(name);
        }

        public String url() {
            return "/players/" + name;
        }

        /** The face cut from the skin the plugin stored; 404 (and the initial shows) when there is none. */
        public String head() {
            return "/heads/" + uuid + ".png";
        }
    }

    public record Member(PlayerRef player, String result, int depth, int runsCleared, int downs,
                         String weapon, Integer weaponTier, int seals, int upperSeals, int feathers) {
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

    public record DepthRank(PlayerRef player, int depth, int runsCleared, long entryId, long at) {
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

        /** Page numbers to show: the first, the last and two around the current one; 0 marks a gap. */
        public List<Integer> numbers() {
            List<Integer> out = new java.util.ArrayList<>();
            for (int i = 1; i <= pages; i++) {
                if (i == 1 || i == pages || Math.abs(i - page) <= 2) out.add(i);
                else if (!out.isEmpty() && out.getLast() != 0) out.add(0);
            }
            return out;
        }
    }

    public record Count(String key, long count) {
    }

    public record PlayerBoss(Names.Boss boss, long fights, long kills, Long bestMs) {
    }

    public record Partner(PlayerRef player, long together) {
    }

    private Model() {
    }
}
