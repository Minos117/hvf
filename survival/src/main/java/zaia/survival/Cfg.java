package zaia.survival;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;

/** config/zaiasurvival.txt, one "key=value" per line, auto-created. Bad values fall back to defaults. */
final class Cfg {
    static boolean TEMPERATURE = true, THIRST = true, HUD = true, ILLNESS = true, PRESSURE = true;
    static double THIRST_MINUTES = 25, TEMP_SPEED = 0.04, PRESSURE_START = 20;

    static void load() {
        File f = new File("config/zaiasurvival.txt");
        try {
            if (!f.exists()) {
                f.getParentFile().mkdirs();
                Files.writeString(f.toPath(), String.join("\n",
                        "# ZAIA Survival settings. Restart the game after editing.",
                        "temperature=true",
                        "thirst=true",
                        "# illnesses: cold, food poisoning, wound/infection, heatstroke, pain (medicines are crafted)",
                        "illness=true",
                        "# deep water: pressure damage, thin air, decompression sickness",
                        "pressure=true",
                        "# depth in water blocks where pressure starts to hurt",
                        "pressure_start=20",
                        "# thirst bar above the hunger bar",
                        "hud=true",
                        "# real minutes from full to empty while standing still (running and heat drain faster)",
                        "thirst_minutes=25",
                        "# how fast body temperature follows the surroundings (0.01 slow .. 0.2 fast)",
                        "temp_speed=0.04", ""), StandardCharsets.UTF_8);
            }
            Map<String, String> m = new HashMap<>();
            for (String l : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                l = l.trim();
                if (l.isEmpty() || l.startsWith("#") || !l.contains("=")) continue;
                int i = l.indexOf('=');
                m.put(l.substring(0, i).trim().toLowerCase(), l.substring(i + 1).trim());
            }
            TEMPERATURE = !"false".equalsIgnoreCase(m.get("temperature"));
            THIRST = !"false".equalsIgnoreCase(m.get("thirst"));
            PRESSURE = !"false".equalsIgnoreCase(m.get("pressure"));
            PRESSURE_START = num(m, "pressure_start", 20, 5, 60);
            HUD = !"false".equalsIgnoreCase(m.get("hud"));
            ILLNESS = !"false".equalsIgnoreCase(m.get("illness"));
            THIRST_MINUTES = num(m, "thirst_minutes", 25, 1, 1000);
            TEMP_SPEED = num(m, "temp_speed", 0.04, 0.01, 0.2);
        } catch (Exception ex) {
            System.err.println("[zaiasurvival] config problem, using defaults: " + ex);
        }
    }

    private static double num(Map<String, String> m, String k, double d, double lo, double hi) {
        try { String v = m.get(k); return v == null ? d : Math.max(lo, Math.min(hi, Double.parseDouble(v))); }
        catch (NumberFormatException e) { return d; }
    }
}
