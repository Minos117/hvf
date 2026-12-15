package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/** Client state of the place finder. */
public final class FindClient {
    public record Entry(String id, String name) {}
    public static volatile List<String> structs = new ArrayList<>();
    public static String statusId = "", statusText = "";
    public static boolean busy;

    private FindClient() { }

    public static String nameOf(int kind, String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return id;
        String key = (kind == 0 ? "structure." : "biome.") + rl.getNamespace() + "." + rl.getPath().replace('/', '.');
        if (I18n.exists(key)) return I18n.get(key);
        StringBuilder sb = new StringBuilder();
        for (String w : rl.getPath().replace('/', ' ').split("[_ ]+")) {
            if (w.isEmpty()) continue;
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
        }
        String n = sb.toString().trim();
        return rl.getNamespace().equals("minecraft") ? n : n + " [" + rl.getNamespace() + "]";
    }

    public static List<Entry> catalog(int kind) {
        List<Entry> out = new ArrayList<>();
        var mc = Minecraft.getInstance();
        if (mc.level == null) return out;
        if (kind == 0) { for (String id : structs) out.add(new Entry(id, nameOf(0, id))); }
        else for (ResourceLocation rl : mc.level.registryAccess().registryOrThrow(Registries.BIOME).keySet()) out.add(new Entry(rl.toString(), nameOf(1, rl.toString())));
        out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return out;
    }

    public static void onResult(int kind, String id, int code, int x, int z, String dim) {
        busy = false;
        statusId = id;
        var mc = Minecraft.getInstance();
        if (code == Finder.FOUND) {
            Marks.load();
            Marks.Mk m = Marks.addNamed(dim, x, z, nameOf(kind, id));
            Marks.navigateTo(m);
            statusText = "FOUND  " + x + ", " + z;
        } else statusText = switch (code) {
            case Finder.NOT_FOUND -> "NOT FOUND NEARBY";
            case Finder.COOLDOWN -> "WAIT...";
            default -> "UNKNOWN";
        };
        if (mc.player != null) mc.player.playSound(code == Finder.FOUND ? SoundEvents.EXPERIENCE_ORB_PICKUP : SoundEvents.NOTE_BLOCK_BASS.get(), 0.8f, code == Finder.FOUND ? 1.4f : 0.7f);
    }
}
