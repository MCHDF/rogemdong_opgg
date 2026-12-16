package moe.mchdf.web;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Korean labels for the ids the plugin stores. Mirrors BossType, WeaponFamily, WeaponSpec tiers and Depth zones
 * of the plugin; keep them in step when one of those changes.
 */
public final class Names {

    public enum Zone {
        SHALLOW("얕은 곳", "shallow", "D1~2"), MIDDLE("중간", "middle", "D3~4"),
        DEEP("깊은 곳", "deep", "D5~8"), ABYSS("심연", "abyss", "D9~");

        public final String label;
        public final String css;
        public final String range;

        Zone(String label, String css, String range) {
            this.label = label;
            this.css = css;
            this.range = range;
        }

        /** Depth.Zone of the plugin: D1~2, D3~4, D5~8, D9~. */
        public static Zone of(int depth) {
            if (depth <= 2) return SHALLOW;
            if (depth <= 4) return MIDDLE;
            if (depth <= 8) return DEEP;
            return ABYSS;
        }
    }

    public record Boss(String id, String name, Zone zone) {
    }

    public static final Map<String, Boss> BOSSES = new LinkedHashMap<>();

    static {
        boss("bog_archer", "늪의 사수", Zone.SHALLOW);
        boss("sand_king", "모래 무덤 왕", Zone.SHALLOW);
        boss("slime_lord", "끈적 군주", Zone.SHALLOW);
        boss("gale_caster", "회오리 술사", Zone.MIDDLE);
        boss("swamp_witch", "늪지 마녀", Zone.MIDDLE);
        boss("frost_hunter", "서리 사냥꾼", Zone.MIDDLE);
        boss("raid_chief", "약탈단 두목", Zone.DEEP);
        boss("fang_priest", "송곳니 대사제", Zone.DEEP);
        boss("bastion_champion", "성채 투사", Zone.DEEP);
        boss("flame_watcher", "화염 감시자", Zone.DEEP);
        boss("black_knight", "검은 성의 기사", Zone.ABYSS);
        boss("pale_tree", "창백한 고목", Zone.ABYSS);
        boss("deep_warden", "심연의 파수꾼", Zone.ABYSS);
    }

    private static void boss(String id, String name, Zone zone) {
        BOSSES.put(id, new Boss(id, name, zone));
    }

    public static Boss boss(String id) {
        Boss boss = BOSSES.get(id);
        return boss != null ? boss : new Boss(id, id, Zone.SHALLOW);
    }

    public static final Map<String, String> WEAPONS = new LinkedHashMap<>();

    static {
        WEAPONS.put("sword", "검");
        WEAPONS.put("axe", "도끼");
        WEAPONS.put("trident", "삼지창");
        WEAPONS.put("bow", "활");
        WEAPONS.put("resonance", "공명포");
    }

    public static String weapon(String id) {
        return id == null ? "-" : WEAPONS.getOrDefault(id, id);
    }

    private static final String[] TIERS = {"낡은", "벼린", "명장의", "전승의", "신화의", "태초의"};

    public static String tier(int tier) {
        return tier >= 1 && tier <= TIERS.length ? TIERS[tier - 1] : "";
    }

    /** "전승의 활". */
    public static String weaponName(String id, Integer tier) {
        if (id == null) return "-";
        return tier == null ? weapon(id) : tier(tier) + " " + weapon(id);
    }

    public static String entryOutcome(String outcome) {
        if (outcome == null) return "진행 중";
        return switch (outcome) {
            case "return" -> "귀환";
            case "wipe" -> "전멸";
            case "abandon" -> "포기";
            default -> outcome;
        };
    }

    public static String playerResult(String result) {
        if (result == null) return "진행 중";
        return switch (result) {
            case "return" -> "귀환";
            case "dead" -> "사망";
            case "gave_up" -> "포기";
            case "quit" -> "이탈";
            default -> result;
        };
    }

    public static String fightResult(String result) {
        return switch (result) {
            case "kill" -> "처치";
            case "wipe" -> "전멸";
            case "left" -> "이탈";
            default -> result;
        };
    }

    public static String partySize(int size) {
        return size == 1 ? "솔로" : size + "인";
    }

    private Names() {
    }
}
