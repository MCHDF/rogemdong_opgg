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
    public record Step(int depth, long reached, double share, boolean labeled) {
        public Names.Zone zone() {
            return Names.Zone.of(depth);
        }
    }

    /** How deep finished entries got. halfDepth is the first depth fewer than half of them reached, 0 if none. */
    public record Descent(List<Step> steps, long total, int halfDepth) {
        /** Columns each zone spans in the chart, in zone order, for the legend under it. */
        public long span(Names.Zone zone) {
            return steps.stream().filter(s -> s.zone() == zone).count();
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

    public record Profile(PlayerRef player, long entries, long returns, int bestDepth, int bestRuns,
                          long seals, long upperSeals, long downs, long bossKills, Long lastPlayed) {
        public double returnRate() {
            return entries == 0 ? 0 : (double) returns / entries;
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
