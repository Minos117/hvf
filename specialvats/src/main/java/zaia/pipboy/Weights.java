package zaia.pipboy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Item weights: per-item overrides from config/pipboy-weights.json, otherwise a value by item type. Same on client and server. */
public final class Weights {
    private static final Map<String, Double> OVERRIDE = new HashMap<>();

    public static void load() {
        Path f = FMLPaths.CONFIGDIR.get().resolve("pipboy-weights.json");
        try {
            if (!Files.exists(f)) {
                Files.writeString(f, "{\n  \"minecraft:diamond\": 0.2,\n  \"minecraft:netherite_ingot\": 1.0\n}\n", StandardCharsets.UTF_8);
                return;
            }
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                JsonObject o = JsonParser.parseReader(r).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : o.entrySet()) OVERRIDE.put(e.getKey(), e.getValue().getAsDouble());
            }
        } catch (Exception ex) {
            // a broken file must never stop the game: keep the built-in values
        }
    }

    /** weight of ONE item of this kind */
    public static double unit(ItemStack s) {
        if (s.isEmpty()) return 0;
        Item i = s.getItem();
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(i);
        if (k == null) return 0.2;
        Double o = OVERRIDE.get(k.toString());
        if (o != null) return o;
        String ns = k.getNamespace(), p = k.getPath();
        if (ns.equals("tacz")) {
            if (p.equals("modern_kinetic_gun")) return 7.0;
            if (p.equals("ammo_box")) return 1.0;
            if (p.equals("ammo")) return 0.03;
            if (p.contains("attachment")) return 0.5;
            return 0.3;
        }
        if (i instanceof SwordItem) return 3.0;
        if (i instanceof DiggerItem) return 2.5;
        if (i instanceof TridentItem) return 4.0;
        if (i instanceof BowItem || i instanceof CrossbowItem) return 2.0;
        if (i instanceof ShieldItem) return 4.0;
        if (i instanceof ArmorItem a) {
            return switch (a.getEquipmentSlot()) { case HEAD -> 3.0; case CHEST -> 6.0; case LEGS -> 4.0; default -> 2.0; };
        }
        if (i instanceof ArrowItem) return 0.05;
        if (i instanceof PotionItem) return 0.5;
        if (s.isEdible()) return 0.3;
        if (p.endsWith("ingot")) return 0.4;
        if (p.endsWith("nugget")) return 0.05;
        if (i instanceof BlockItem) return 0.5;
        return 0.2;
    }

    public static double of(ItemStack s) { return unit(s) * s.getCount(); }

    public static double total(Inventory inv) {
        double t = 0;
        for (ItemStack s : inv.items) t += of(s);
        for (ItemStack s : inv.armor) t += of(s);
        for (ItemStack s : inv.offhand) t += of(s);
        return t;
    }

    /** client: inventory plus what the server says is in the Pip-Boy stash */
    public static double carried(Inventory inv) { return total(inv) + Net.stashWeight; }

    public static int strength(Player p) {
        try {
            Class<?> c = Class.forName("zaia.vats.SpecialData");
            Object d = c.getMethod("of", Player.class).invoke(null, p);
            if (d == null) return 5;
            return ((int[]) c.getField("v").get(d))[0];
        } catch (Throwable t) { return 5; }
    }

    /** ranks of the Strong Back perk (+30 carry weight each); 0 without the SPECIAL mod or before the stats are locked */
    public static int strongBack(Player p) {
        try {
            Class<?> c = Class.forName("zaia.vats.SpecialData");
            Object d = c.getMethod("of", Player.class).invoke(null, p);
            if (d == null || !(Boolean) c.getField("locked").get(d)) return 0;
            Class<?> pc = Class.forName("zaia.vats.Perk");
            return (Integer) c.getMethod("rank", pc).invoke(d, Enum.valueOf((Class) pc, "STRONG_BACK"));
        } catch (Throwable t) { return 0; }
    }

    /** carry capacity: 200 + 10 per point of Strength (Strength 5 without the SPECIAL mod) + 30 per rank of Strong Back */
    public static double capacity(Player p) { return 200 + 10 * strength(p) + 30 * strongBack(p); }
}
