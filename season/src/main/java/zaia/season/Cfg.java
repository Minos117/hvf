package zaia.season;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** config/zaiaseason.txt, "key=value" per line, auto-created. Bad values fall back to defaults. */
final class Cfg {
    static Season FORCE = Season.NONE;           // NONE = follow the real date
    static final Season[] MONTH = new Season[13]; // 1..12
    static boolean AVALANCHE = true, FOOTPRINTS = true;
    static boolean PUDDLES = true, FLOOD = true, DRAIN = true;
    static double PUDDLE_CHANCE = 0.25, FLOOD_CHANCE = 0.05, SEEP = 0.08, EVAP = 0.01;
    static int PUDDLE_SAMPLES = 24, PUDDLE_RADIUS = 32, FLOOD_DEPTH = 3, SETTLE_PICKS = 30;
    static int SNOW_HEIGHT = 4;
    static double AVALANCHE_CHANCE = 0.08, RAIN_CANCEL = 0.05;
    static boolean COLORS = true, WINTER_SNOW = true, SUMMER_DRY = true, RAINY_GROW = true, AUTUMN_LEAVES = true;
    static double RAIN_CHANCE = 0.003, SNOW_CHANCE = 0.006, DRY_CHANCE = 0.15, GROW_CHANCE = 0.25;
    static int SAMPLES = 4, LEAF_SAMPLES = 10, RADIUS = 48;

    static Season of(int month) { return MONTH[month]; }

    static void load() {
        for (int m = 1; m <= 12; m++) MONTH[m] = m == 12 || m <= 2 ? Season.WINTER : m <= 5 ? Season.SUMMER : m <= 9 ? Season.RAINY : Season.AUTUMN;
        File f = new File("config/zaiaseason.txt");
        try {
            if (!f.exists()) {
                f.getParentFile().mkdirs();
                Files.writeString(f.toPath(), String.join("\n",
                        "# ZAIA Season settings. Restart the game after editing.",
                        "# auto = follow the real date of this computer. Or force: winter / summer / rainy / autumn (for testing)",
                        "force_season=auto",
                        "# which months belong to which season (1=Jan .. 12=Dec). A month listed nowhere gets no season effects",
                        "winter_months=12,1,2",
                        "summer_months=3,4,5",
                        "rainy_months=6,7,8,9",
                        "autumn_months=10,11",
                        "# grass and leaf colours follow the season (needs a world reload to change)",
                        "colors=true",
                        "# winter: rain turns into snow and water edges freeze (overworld biomes that have rain, except oceans and rivers)",
                        "winter_snow=true",
                        "# summer: grass dries into coarse dirt away from water (not in areas where players spent over an hour), rain is mostly cancelled",
                        "summer_dry=true",
                        "# rainy season: more rain, dry dirt turns back to grass, grass and flowers spread, crops grow faster",
                        "rainy_grow=true",
                        "# autumn: leaves fall as coloured particles",
                        "autumn_leaves=true",
                        "# winter: snow can pile this many layers (vanilla 1). 1 = leave the game rule alone",
                        "snow_height=4",
                        "# winter: deep snow on steep slopes slips down",
                        "avalanche=true",
                        "avalanche_chance=0.08",
                        "# walking on snow makes the layer thinner (footprints)",
                        "footprints=true",
                        "# chance per second that rain starts in the rainy season / snow starts in winter",
                        "rain_chance=0.003",
                        "snow_chance=0.006",
                        "# summer: chance per second that a running rain is cancelled",
                        "rain_cancel=0.05",
                        "# per sample chance of drying (summer) and of growing back (rainy season)",
                        "dry_chance=0.15",
                        "grow_chance=0.25",
                        "# rain leaves puddles in low spots; a full hollow in lasting rain spills over and floods; drains: iron bars, hopper, iron trapdoor next to the water",
                        "puddles=true",
                        "flood=true",
                        "drain=true",
                        "puddle_chance=0.25",
                        "flood_chance=0.05",
                        "# per check: how fast puddles soak into soil/sand/gravel, and dry on hard ground",
                        "seep_chance=0.08",
                        "evaporate_chance=0.01",
                        "# how many random columns near each player get a puddle check every half second, and how far",
                        "puddle_samples=24",
                        "puddle_radius=32",
                        "# how many extra water blocks a flood may stack above the rim",
                        "flood_depth=3",
                        "# how many puddle blocks are checked for drying every half second",
                        "settle_picks=30",
                        "# how many random columns near each player are checked every half second, and how far (blocks)",
                        "samples=4",
                        "leaf_samples=10",
                        "radius=48", ""), StandardCharsets.UTF_8);
            }
            Map<String, String> m = new HashMap<>();
            for (String l : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#") || !l.contains("=")) continue;
                int i = l.indexOf('=');
                m.put(l.substring(0, i).trim().toLowerCase(), l.substring(i + 1).trim());
            }
            String fs = m.getOrDefault("force_season", "auto").toLowerCase();
            FORCE = switch (fs) { case "winter" -> Season.WINTER; case "summer" -> Season.SUMMER; case "rainy" -> Season.RAINY; case "autumn" -> Season.AUTUMN; default -> Season.NONE; };
            if (m.containsKey("winter_months") || m.containsKey("summer_months") || m.containsKey("rainy_months") || m.containsKey("autumn_months")) {
                for (int i = 1; i <= 12; i++) MONTH[i] = Season.NONE;
                months(m.get("winter_months"), Season.WINTER);
                months(m.get("summer_months"), Season.SUMMER);
                months(m.get("rainy_months"), Season.RAINY);
                months(m.get("autumn_months"), Season.AUTUMN);
            }
            PUDDLES = bool(m, "puddles"); FLOOD = bool(m, "flood"); DRAIN = bool(m, "drain");
            PUDDLE_CHANCE = num(m, "puddle_chance", 0.25, 0, 1); FLOOD_CHANCE = num(m, "flood_chance", 0.05, 0, 1);
            SEEP = num(m, "seep_chance", 0.08, 0, 1); EVAP = num(m, "evaporate_chance", 0.01, 0, 1);
            PUDDLE_SAMPLES = (int) num(m, "puddle_samples", 24, 0, 400); PUDDLE_RADIUS = (int) num(m, "puddle_radius", 32, 4, 64);
            FLOOD_DEPTH = (int) num(m, "flood_depth", 3, 1, 8); SETTLE_PICKS = (int) num(m, "settle_picks", 30, 1, 400);
            SNOW_HEIGHT = (int) num(m, "snow_height", 4, 1, 8);
            AVALANCHE = bool(m, "avalanche"); FOOTPRINTS = bool(m, "footprints");
            AVALANCHE_CHANCE = num(m, "avalanche_chance", 0.08, 0, 1);
            RAIN_CANCEL = num(m, "rain_cancel", 0.05, 0, 1);
            COLORS = bool(m, "colors"); WINTER_SNOW = bool(m, "winter_snow"); SUMMER_DRY = bool(m, "summer_dry");
            RAINY_GROW = bool(m, "rainy_grow"); AUTUMN_LEAVES = bool(m, "autumn_leaves");
            RAIN_CHANCE = num(m, "rain_chance", 0.003, 0, 1); SNOW_CHANCE = num(m, "snow_chance", 0.006, 0, 1);
            DRY_CHANCE = num(m, "dry_chance", 0.15, 0, 1); GROW_CHANCE = num(m, "grow_chance", 0.25, 0, 1);
            SAMPLES = (int) num(m, "samples", 4, 0, 64); LEAF_SAMPLES = (int) num(m, "leaf_samples", 10, 0, 128);
            RADIUS = (int) num(m, "radius", 48, 8, 96);
        } catch (Exception ex) {
            System.err.println("[zaiaseason] config problem, using defaults: " + ex);
        }
    }

    private static void months(String v, Season s) {
        if (v == null) return;
        for (String p : v.split(",")) {
            try { int n = Integer.parseInt(p.trim()); if (n >= 1 && n <= 12) MONTH[n] = s; } catch (NumberFormatException ignored) { }
        }
    }

    private static boolean bool(Map<String, String> m, String k) { return !"false".equalsIgnoreCase(m.get(k)); } // default true

    private static double num(Map<String, String> m, String k, double d, double lo, double hi) {
        try { String v = m.get(k); return v == null ? d : Math.max(lo, Math.min(hi, Double.parseDouble(v))); }
        catch (NumberFormatException e) { return d; }
    }
}
