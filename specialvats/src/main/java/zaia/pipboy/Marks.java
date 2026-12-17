package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Map marks (waypoints) of this player, per dimension, saved in config/pipboy-marks.txt. One mark can be the navigation target. */
public final class Marks {
    public static final class Mk {
        public final String dim; public final int x, z; public String name;
        Mk(String dim, int x, int z, String name) { this.dim = dim; this.x = x; this.z = z; this.name = name; }
    }

    public static final List<Mk> ALL = new ArrayList<>();
    private static Mk active;

    private Marks() { }

    private static String loadedKey;

    private static Path file() { return WorldKey.file("marks", "txt"); }

    public static void load() {
        String k = WorldKey.key();
        if (k.equals(loadedKey)) return;
        loadedKey = k;
        ALL.clear();
        active = null;
        try {
            if (!Files.exists(file())) return;
            for (String l : Files.readAllLines(file())) {
                String[] p = l.split("\t", 4);
                if (p.length == 4) ALL.add(new Mk(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3]));
            }
        } catch (Exception ignored) { }
    }

    public static void save() {
        try {
            List<String> l = new ArrayList<>();
            for (Mk m : ALL) l.add(m.dim + "\t" + m.x + "\t" + m.z + "\t" + m.name);
            Files.write(file(), l);
        } catch (Exception ignored) { }
    }

    public static String dim() {
        var lv = Minecraft.getInstance().level;
        return lv == null ? "" : lv.dimension().location().toString();
    }

    /** marks of the dimension the player is in */
    public static List<Mk> here() {
        load();
        String d = dim();
        List<Mk> l = new ArrayList<>();
        for (Mk m : ALL) if (m.dim.equals(d)) l.add(m);
        return l;
    }

    public static Mk add(int x, int z) {
        load();
        int n = here().size() + 1;
        Mk m = new Mk(dim(), x, z, "Mark " + n);
        ALL.add(m);
        save();
        return m;
    }

    public static Mk addNamed(String dim, int x, int z, String name) {
        load();
        ALL.removeIf(m -> m.dim.equals(dim) && m.name.equals(name));
        Mk m = new Mk(dim, x, z, name);
        ALL.add(m);
        save();
        return m;
    }

    public static void navigateTo(Mk m) { active = m; }

    public static void remove(Mk m) {
        ALL.remove(m);
        if (active == m) active = null;
        save();
    }

    public static void navigate(Mk m) { active = active == m ? null : m; }

    /** the navigation target in this dimension, or null */
    public static Mk active() { return active != null && active.dim.equals(dim()) ? active : null; }

    public static boolean isActive(Mk m) { return m == active; }
}
