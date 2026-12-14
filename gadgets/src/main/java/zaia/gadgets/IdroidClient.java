package zaia.gadgets;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** Client state of the iDroid (marks, last scan result), name helpers and the compass bar HUD. */
@Mod.EventBusSubscriber(modid = "zaiagadgets", value = Dist.CLIENT)
public final class IdroidClient {
    public static List<Mark> marks = new ArrayList<>();
    public static boolean scanning;
    public static long scanStart;
    public static String statusId = "";
    public static int statusCode = -1;
    public static long statusTime;

    public record Entry(String id, String name) {}

    public static void open() { Minecraft.getInstance().setScreen(new IdroidScreen()); }

    public static void setMarks(List<Mark> m) { marks = new ArrayList<>(m); }

    public static void setStatus(String id, int code) {
        scanning = false; statusId = id; statusCode = code; statusTime = System.currentTimeMillis();
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.playSound(code == Locator.FOUND
                ? net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP : net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS.get(), 0.8f, code == Locator.FOUND ? 1.4f : 0.7f);
    }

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

    /** every structure (kind 0) or biome (kind 1) the connected world knows, vanilla and modded */
    public static volatile List<String> structs = new ArrayList<>();

    public static List<Entry> catalog(int kind) {
        List<Entry> out = new ArrayList<>();
        var mc = Minecraft.getInstance();
        if (mc.level == null) return out;
        var access = mc.level.registryAccess();
        if (kind == 0) { for (String id : structs) out.add(new Entry(id, nameOf(0, id))); }
        else for (ResourceLocation rl : access.registryOrThrow(Registries.BIOME).keySet()) out.add(new Entry(rl.toString(), nameOf(1, rl.toString())));
        out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return out;
    }

    public static String dimNow() {
        var mc = Minecraft.getInstance();
        return mc.level == null ? "" : mc.level.dimension().location().toString();
    }

    public static double dist(Mark m) {
        var p = Minecraft.getInstance().player;
        return p == null ? 0 : Math.hypot(m.x() + 0.5 - p.getX(), m.z() + 0.5 - p.getZ());
    }

    /** world bearing to the mark in Minecraft yaw degrees (0 = south, 90 = west) */
    public static float yawTo(Mark m) {
        var p = Minecraft.getInstance().player;
        return p == null ? 0 : (float) (Mth.atan2(-(m.x() + 0.5 - p.getX()), m.z() + 0.5 - p.getZ()) * 57.29578);
    }

    // ------------------------------------------------------------ compass bar HUD

    @SubscribeEvent
    public static void onHud(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.HOTBAR.type()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen != null) return;
        String dim = dimNow();
        List<Mark> here = new ArrayList<>();
        for (Mark m : marks) if (m.dim().equals(dim)) here.add(m);
        if (here.isEmpty()) return;
        GuiGraphics g = e.getGuiGraphics();
        var font = mc.font;
        int w = e.getWindow().getGuiScaledWidth(), cx = w / 2, half = 120, y = 6;
        float yaw = mc.player.getViewYRot(e.getPartialTick());
        g.fill(cx - half, y, cx + half, y + 12, 0x88020A08);
        g.renderOutline(cx - half - 1, y - 1, half * 2 + 2, 14, 0xFF1B7F5E);
        for (int d = -90; d <= 90; d += 15) {                       // ticks every 15 degrees, letters on the cardinal points
            float wy = Mth.wrapDegrees(yaw + d);
            int x = cx + Math.round(d * half / 90f);
            int snap = Math.round(wy / 15f) * 15;
            int tx = cx + Math.round((Mth.wrapDegrees(snap - yaw)) * half / 90f);
            if (Math.abs(Mth.wrapDegrees(snap - yaw)) > 90) continue;
            String letter = switch (Mth.wrapDegrees(snap)) { case 180, -180 -> "N"; case -90 -> "E"; case 0 -> "S"; case 90 -> "W"; default -> ""; };
            if (letter.isEmpty()) g.fill(tx, y + 8, tx + 1, y + 12, 0xFF2A9B78);
            else g.drawCenteredString(font, letter, tx, y + 2, 0xFF7CFFD4);
        }
        g.fill(cx, y, cx + 1, y + 3, 0xFFFFC040);                    // view centre
        for (Mark m : here) {
            float rel = Mth.wrapDegrees(yawTo(m) - yaw);
            double dist = dist(m);
            String name = nameOf(m.kind(), m.id());
            String label = name + "  " + (dist >= 1000 ? String.format("%.1fkm", dist / 1000) : (int) dist + "m");
            if (Math.abs(rel) <= 90) {
                int x = cx + Math.round(rel * half / 90f);
                g.fill(x - 2, y + 4, x + 3, y + 9, 0xFFFFC040);
                g.fill(x - 1, y + 3, x + 2, y + 10, 0xFFFFC040);
                if (Math.abs(rel) < 14) g.drawCenteredString(font, label, x, y + 16, 0xFFFFC040);
            } else {
                boolean right = rel > 0;
                g.drawString(font, right ? ">" : "<", right ? cx + half + 4 : cx - half - 9, y + 2, 0xFFFFC040, false);
            }
        }
    }
}
