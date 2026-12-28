package zaia.survival;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** client only: thirst bar above the hunger bar, a COLD/HOT warning, and sneak + right-click on water to drink */
public final class Hud {
    private Hud() { }

    /** with the Pip-Boy HUD (hearts and food are hidden) the readouts go to the bottom left, next to HP and carry weight */
    private static final boolean PIP = pip();

    private static boolean pip() {
        try { Class.forName("zaia.vats.Hud"); return true; } catch (Throwable t) { return false; }
    }

    private static void left(GuiGraphics g, Minecraft mc, int h) {
        var f = mc.font;
        boolean cold = ClientBody.temp < 35f, hot = ClientBody.temp > 38.5f;
        int tc = cold ? 0xFF7FC8FF : hot ? 0xFFFF9040 : 0xFF4CFF7A;
        String t = String.format(java.util.Locale.ROOT, "TEMP %.1f C", ClientBody.temp) + (cold ? "  COLD" : hot ? "  HOT" : "");
        g.drawString(f, t, 12, h - 80, tc, true);
        float fr = Math.max(0f, Math.min(1f, ClientBody.thirst / 100f));
        int wc = fr < 0.2f ? 0xFFE06030 : 0xFF3A8DFF;
        g.drawString(f, "WATER", 12, h - 68, wc, true);
        int bx = 12 + f.width("WATER ") + 2, bw = 60;
        g.fill(bx, h - 66, bx + bw, h - 60, 0xFF1B2A3A);
        g.fill(bx, h - 66, bx + Math.round(bw * fr), h - 60, wc);
        String ill = ClientBody.ill;
        if (ill != null && !ill.isEmpty()) {
            int ix = 12;
            for (String id : Illness.idsOf(ill)) { icon(g, id, ix, h - 96); ix += 14; }
            g.drawString(f, ill, ix + 2, h - 93, 0xFFFF7070, true);
        }
        if (gauge(mc) && ClientBody.depth > 0) g.drawString(f, "DEPTH " + ClientBody.depth + " m", 12, h - 110, depthColor(), true);
    }

    private static void icon(GuiGraphics g, String id, int x, int y) {
        g.blit(new net.minecraft.resources.ResourceLocation("zaiasurvival", "textures/gui/ill/" + id + ".png"), x, y, 12, 12, 0f, 0f, 16, 16, 16, 16);
    }

    private static boolean gauge(Minecraft mc) {
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) if (inv.getItem(i).is(ZaiaSurvival.GAUGE.get())) return true;
        return mc.player.getOffhandItem().is(ZaiaSurvival.GAUGE.get());
    }

    private static int depthColor() {
        int d = ClientBody.depth;
        return d > Cfg.PRESSURE_START + 20 ? 0xFFFF5A4A : d > Cfg.PRESSURE_START ? 0xFFFFA040 : 0xFF7FC8FF;
    }

    static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (!Cfg.HUD || !ClientBody.seen || mc.options.hideGui || mc.player == null || mc.player.isCreative() || mc.player.isSpectator()) return;
        if (PIP) { left(g, mc, h); return; }
        int x = w / 2 + 91, y = Math.min(h - gui.rightHeight, h - 49); // another mod may have cancelled the food bar
        gui.rightHeight += 10;
        float f = Math.max(0f, Math.min(1f, ClientBody.thirst / 100f));
        int fill = f < 0.2f ? 0xFFE06030 : 0xFF3A8DFF;
        for (int i = 0; i < 10; i++) {
            int ix = x - i * 8 - 8;
            float a = Math.max(0f, Math.min(1f, f * 10f - i));
            g.fill(ix, y, ix + 8, y + 9, 0xFF1B2A3A);
            int hgt = Math.round(7 * a);
            if (hgt > 0) g.fill(ix + 1, y + 8 - hgt, ix + 7, y + 8, fill);
        }
        String ill = ClientBody.ill;
        if (ill != null && !ill.isEmpty()) {
            int ix = x - 82 - mc.font.width(ill) - 3;
            g.drawString(mc.font, ill, x - 82 - mc.font.width(ill), y - 10, 0xFF7070, true);
            for (String id : Illness.idsOf(ill)) { ix -= 14; icon(g, id, ix, y - 12); }
        }
        if (gauge(mc) && ClientBody.depth > 0) g.drawString(mc.font, "DEPTH " + ClientBody.depth + " m", x - 82 - mc.font.width("DEPTH 00 m"), y - 22, depthColor(), true);
        String warn = ClientBody.temp < 35f ? "COLD" : ClientBody.temp > 38.5f ? "HOT" : null;
        if (warn != null) g.drawString(mc.font, warn, x - 82 - mc.font.width(warn), y, ClientBody.temp < 35f ? 0x7FC8FF : 0xFF9040, true);
    }

    @Mod.EventBusSubscriber(modid = "zaiasurvival", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg {
        @SubscribeEvent
        public static void overlays(RegisterGuiOverlaysEvent e) {
            e.registerAbove(VanillaGuiOverlay.FOOD_LEVEL.id(), "thirst", Hud::render);
        }
    }

    @Mod.EventBusSubscriber(modid = "zaiasurvival", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
    public static final class Drinker {
        @SubscribeEvent
        public static void use(InputEvent.InteractionKeyMappingTriggered e) {
            if (!e.isUseItem()) return;
            Minecraft mc = Minecraft.getInstance();
            var p = mc.player;
            if (p == null || mc.level == null || mc.screen != null || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty()) return;
            HitResult hit = p.pick(5.0, 0f, true);
            if (hit instanceof BlockHitResult b && mc.level.getFluidState(b.getBlockPos()).is(FluidTags.WATER)) {
                Net.CH.sendToServer(new Net.Drink(b.getBlockPos()));
                e.setCanceled(true);
                e.setSwingHand(true);
            }
        }
    }
}
