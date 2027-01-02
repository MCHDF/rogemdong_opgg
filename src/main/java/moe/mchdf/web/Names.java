package moe.mchdf.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Korean labels for the ids the plugin stores. Mirrors BossType, WeaponFamily, WeaponSpec tiers, Depth zones,
 * PowerType and PowerCombo of the plugin; keep them in step when one of those changes.
 */
public final class Names {

    public enum Zone {
        SHALLOW("얕은 곳", "shallow", "D1~2", 0, 2), MIDDLE("중간", "middle", "D3~4", 3, 4),
        DEEP("깊은 곳", "deep", "D5~8", 5, 8), ABYSS("심연", "abyss", "D9~", 9, Integer.MAX_VALUE);

        public final String label;
        public final String css;
        public final String range;
        /** The first and last depth of the zone. Depth 0 (not on a floor yet) counts as the first zone. */
        public final int from;
        public final int to;

        Zone(String label, String css, String range, int from, int to) {
            this.label = label;
            this.css = css;
            this.range = range;
            this.from = from;
            this.to = to;
        }

        /**
         * When the bosses of this zone come, which is not the zone's depths: BossModule.pick of the plugin sends one in
         * ten a zone early, keeps to the deep ones past D8, and opens the abyss pool by the run instead of the depth.
         */
        public String bossRange() {
            return switch (this) {
                case SHALLOW, MIDDLE -> "주로 " + range;
                case DEEP -> "주로 D5~";
                case ABYSS -> "3회차부터";
            };
        }

        /** Depth.Zone of the plugin: D1~2, D3~4, D5~8, D9~. */
        public static Zone of(int depth) {
            for (Zone z : values()) if (depth <= z.to) return z;
            return ABYSS;
        }

        /** The zone with this css name, or null. */
        public static Zone byCss(String css) {
            for (Zone z : values()) if (z.css.equals(css)) return z;
            return null;
        }
    }

    public record Boss(String id, String name, Zone zone) {
        /**
         * Whether the MCUtil mod draws the whole fight (BossType.drawn of the plugin). Such a boss is in no zone's pool,
         * and the pattern viewer does not have it.
         */
        public boolean drawn() {
            return id.equals("void_queen");
        }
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
        boss("void_queen", "공허의 여왕", Zone.ABYSS);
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

    // ---- power-ups: PowerType, PowerType.Category, PowerType.Rarity and PowerCombo of the plugin ----

    public enum Category {
        ATTACK("공격"), DEFENSE("방어·회복"), MOVE("이동"), KILL("처치 효과"), WEAPON("무기 전용"), PARTY("파티 지원"),
        TRADE("거래");

        public final String label;

        Category(String label) {
            this.label = label;
        }
    }

    public enum Rarity {
        COMMON("보통", "common"), RARE("귀함", "rare"), MYSTIC("신비", "mystic"), TRADE("거래", "trade");

        public final String label;
        public final String css;

        Rarity(String label, String css) {
            this.label = label;
            this.css = css;
        }

        /** Order in a build: 신비, 귀함, 거래, 보통. */
        public int rank() {
            return switch (this) {
                case MYSTIC -> 0;
                case RARE -> 1;
                case TRADE -> 2;
                case COMMON -> 3;
            };
        }
    }

    /** family is the weapon the power-up belongs to (WeaponFamily id), or null for any weapon. */
    public record Power(String id, String name, Category category, Rarity rarity, int max, String family, String text) {
    }

    public static final Map<String, Power> POWERS = new LinkedHashMap<>();

    static {
        power("sharp_blade", "날카로운 칼날", Category.ATTACK, Rarity.COMMON, 5, null, "모든 무기 피해 +8%");
        power("critical", "급소 노리기", Category.ATTACK, Rarity.COMMON, 5, null, "치명타 확률 +6%. 치명타는 피해 ×1.5");
        power("giant_hunter", "거인 사냥꾼", Category.ATTACK, Rarity.COMMON, 3, null, "엘리트 몹과 보스에게 피해 +12%");
        power("executioner", "처형자", Category.ATTACK, Rarity.RARE, 2, null, "체력 25% 이하인 적에게 피해 +30%. 보스에게는 절반");
        power("berserk", "광전사", Category.ATTACK, Rarity.RARE, 1, null, "내 체력이 절반 이하면 피해 +25%, 공격 속도 +15%");
        power("echo", "메아리", Category.ATTACK, Rarity.MYSTIC, 2, null, "적중 시 20% 확률로 0.4초 뒤 같은 피해의 60%가 한 번 더 들어가요");
        power("quick_hands", "날랜 손", Category.ATTACK, Rarity.COMMON, 4, null, "근접 무기 공격 속도 +10%. 활·공명포에는 효과가 없어요");
        power("long_reach", "긴 팔", Category.ATTACK, Rarity.COMMON, 3, null, "근접 공격 사거리 +0.5블록. 활·공명포에는 효과가 없어요");
        power("arcane_shot", "마력 사격", Category.ATTACK, Rarity.RARE, 2, null, "활·던진 삼지창·공명포가 맞히면 25% 확률로 원소 효과가 터져요");
        power("thick_skin", "단단한 피부", Category.DEFENSE, Rarity.COMMON, 5, null, "최대 체력 +2(하트 1칸)");
        power("iron_clad", "철갑", Category.DEFENSE, Rarity.COMMON, 4, null, "받는 피해 -7%");
        power("thorns", "가시", Category.DEFENSE, Rarity.COMMON, 3, null, "근접 공격을 받으면 받은 피해의 40%를 되돌려요. 보스에게는 절반");
        power("lifesteal", "흡혈", Category.DEFENSE, Rarity.COMMON, 5, null, "준 피해의 3%만큼 체력 회복");
        power("shield", "보호막 발생기", Category.DEFENSE, Rarity.RARE, 2, null, "전투 방에 들어가면 흡수 체력 4를 받아요");
        power("second_wind", "두 번째 숨", Category.DEFENSE, Rarity.MYSTIC, 1, null, "죽을 피해를 받으면 체력 6으로 버티고 1.5초 무적. 층마다 1번");
        power("light_foot", "가벼운 발", Category.MOVE, Rarity.COMMON, 4, null, "이동 속도 +7%");
        power("dash", "질주", Category.MOVE, Rarity.RARE, 2, null, "웅크리기를 빠르게 두 번 누르면 보는 방향으로 돌진해요");
        power("soul_harvest", "영혼 수확", Category.KILL, Rarity.COMMON, 3, null, "적을 처치하면 체력 1 회복");
        power("kill_explosion", "처치 폭발", Category.KILL, Rarity.RARE, 3, null, "처치한 적 자리에서 폭발해요");
        power("poison_cloud", "독 구름", Category.KILL, Rarity.RARE, 2, null, "처치한 자리에 독 구름이 남아요");
        power("chain_lightning", "연쇄 번개", Category.KILL, Rarity.MYSTIC, 2, null, "처치 시 25% 확률로 가까운 적 최대 3마리에 번개");
        power("sword_wave", "검기", Category.WEAPON, Rarity.RARE, 1, "sword", "다 찬 공격으로 검기를 7블록 날려요");
        power("axe_slam", "내려찍기", Category.WEAPON, Rarity.RARE, 1, "axe", "떨어지며 공격하면 반경 3 충격파");
        power("split_arrow", "분열 화살", Category.WEAPON, Rarity.RARE, 2, "bow", "다 당긴 화살이 3갈래로 나가요");
        power("resonant_burst", "공명 폭발", Category.WEAPON, Rarity.RARE, 2, "resonance", "잔향이 닿은 자리에서 공명이 터져요");
        power("overcharge", "과충전", Category.WEAPON, Rarity.COMMON, 4, "resonance", "다 찬 뒤에도 0.5초 더 모으면 피해 최대 +25%");
        power("sonic_reach", "멀리 울림", Category.WEAPON, Rarity.COMMON, 4, "resonance", "공명포 사거리 +3블록");
        power("tidal", "해일", Category.WEAPON, Rarity.RARE, 1, "trident", "던진 삼지창이 닿은 자리에 물보라와 구속");
        power("war_cry", "전투 함성", Category.PARTY, Rarity.RARE, 2, null, "나와 12블록 안 파티원의 피해 +10%");
        power("guardian_bond", "수호 결속", Category.PARTY, Rarity.RARE, 1, null, "8블록 안 파티원이 받는 피해의 15%를 대신 받아요. 내가 받는 피해 -10%");
        power("revive_oath", "부활의 맹세", Category.PARTY, Rarity.MYSTIC, 1, null, "파티원이 죽을 피해를 받으면 체력 4로 버티게 해요. 층마다 1번, 나에게는 안 돼요");
        power("blood_pact", "피의 계약", Category.TRADE, Rarity.TRADE, 1, null, "피해 +35%. 대신 최대 체력 -6");
        power("glass_cannon", "유리 대포", Category.TRADE, Rarity.TRADE, 1, null, "피해 +50%. 대신 받는 피해 +35%");
        power("greed", "탐욕의 대가", Category.TRADE, Rarity.TRADE, 1, null, "은화 획득 +40%. 대신 물약 회복량 -50%");
        power("slow_heart", "느린 심장", Category.TRADE, Rarity.TRADE, 1, null, "최대 체력 +8. 대신 이동 속도 -15%");
    }

    private static void power(String id, String name, Category category, Rarity rarity, int max, String family,
                              String text) {
        POWERS.put(id, new Power(id, name, category, rarity, max, family, text));
    }

    public static Power power(String id) {
        Power power = POWERS.get(id);
        return power != null ? power : new Power(id, id, Category.ATTACK, Rarity.COMMON, 1, null, "");
    }

    /** A power-up combo; parts are "power id:stacks needed". */
    public record Combo(String id, String name, String text, List<String> parts) {
    }

    public static final Map<String, Combo> COMBOS = new LinkedHashMap<>();

    static {
        combo("blood_storm", "피바람", "광전사일 때 흡혈 2배", "lifesteal:1", "berserk:1");
        combo("chain_reaction", "연쇄 반응", "번개로 죽은 적도 폭발", "kill_explosion:1", "chain_lightning:1");
        combo("poison_bomb", "독 폭탄", "폭발 자리의 독 구름이 1.5배 넓어져요", "kill_explosion:1", "poison_cloud:1");
        combo("cliff_edge", "벼랑 끝", "두 번째 숨 뒤 10초 동안 광전사 2배", "berserk:1", "second_wind:1");
        combo("gale", "질풍", "질주 쿨다운 -2초, 돌진 경로의 적에게 피해", "light_foot:3", "dash:1");
        combo("thorn_armor", "가시 갑옷", "반사 피해 +40%p, 반사할 때 밀쳐내요", "thorns:1", "iron_clad:2");
    }

    private static void combo(String id, String name, String text, String... parts) {
        COMBOS.put(id, new Combo(id, name, text, List.of(parts)));
    }

    public static Combo combo(String id) {
        Combo combo = COMBOS.get(id);
        return combo != null ? combo : new Combo(id, id, "", List.of());
    }

    public static String pickSource(String source) {
        return switch (source) {
            case "floor" -> "층 시작";
            case "run" -> "새 회차";
            case "boss" -> "보스 보상";
            case "treasure" -> "보물방";
            case "altar" -> "비밀 제단";
            case "shop" -> "상점";
            case "secret" -> "비밀 상자";
            case "blessing" -> "던전 축복";
            default -> source;
        };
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
