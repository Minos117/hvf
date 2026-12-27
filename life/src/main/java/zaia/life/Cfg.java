package zaia.life;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** config/zaialife.txt, one "key=value" per line, auto-created. Bad values fall back to defaults. */
final class Cfg {
    static boolean AGING = true, BREEDING = true, DEATH_DROPS = true;
    static double LIFE_MIN = 90, LIFE_MAX = 150, BREED_CHANCE = 0.35, MATE_RANGE = 8;
    static int BREED_SECONDS = 30, AREA_CAP = 10;

    static void load() {
        File f = new File("config/zaialife.txt");
        try {
            if (!f.exists()) {
                f.getParentFile().mkdirs();
                Files.writeString(f.toPath(), String.join("\n",
                        "# ZAIA Life settings. Restart the game after editing.",
                        "aging=true",
                        "# lifespan in real minutes while the animal is loaded (random between min and max)",
                        "life_min_minutes=90",
                        "life_max_minutes=150",
                        "# true: old animal dies normally and drops loot. false: it just disappears",
                        "death_drops=true",
                        "breeding=true",
                        "# every N seconds each adult tries once",
                        "breed_seconds=30",
                        "# chance per try (0..1)",
                        "breed_chance=0.35",
                        "# a mate of the same species must be within this many blocks (vanilla breeding only walks up to 8)",
                        "mate_range=8",
                        "# no auto-breeding when this many of the same species are already within 32 blocks",
                        "area_cap=10", ""), StandardCharsets.UTF_8);
            }
            Map<String, String> m = new HashMap<>();
            for (String l : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#") || !l.contains("=")) continue;
                int i = l.indexOf('=');
                m.put(l.substring(0, i).trim().toLowerCase(), l.substring(i + 1).trim());
            }
            AGING = bool(m, "aging", true);
            BREEDING = bool(m, "breeding", true);
            DEATH_DROPS = bool(m, "death_drops", true);
            LIFE_MIN = num(m, "life_min_minutes", 90, 1, 100000);
            LIFE_MAX = Math.max(LIFE_MIN, num(m, "life_max_minutes", 150, 1, 100000));
            BREED_CHANCE = num(m, "breed_chance", 0.35, 0, 1);
            MATE_RANGE = num(m, "mate_range", 8, 2, 8);
            BREED_SECONDS = (int) num(m, "breed_seconds", 30, 5, 3600);
            AREA_CAP = (int) num(m, "area_cap", 10, 2, 200);
        } catch (Exception ex) {
            System.err.println("[zaialife] config problem, using defaults: " + ex);
        }
    }

    private static boolean bool(Map<String, String> m, String k, boolean d) {
        String v = m.get(k);
        return v == null ? d : v.equalsIgnoreCase("true");
    }

    private static double num(Map<String, String> m, String k, double d, double lo, double hi) {
        try {
            String v = m.get(k);
            return v == null ? d : Math.max(lo, Math.min(hi, Double.parseDouble(v)));
        } catch (NumberFormatException e) { return d; }
    }
}
