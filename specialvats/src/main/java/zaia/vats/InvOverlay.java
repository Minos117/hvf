package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** SPECIAL strip above the player inventory. Hover for details, click to open the perk screen. */
@Mod.EventBusSubscriber(modid = "specialvats", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class InvOverlay {
    private static final int H = 26;

    static boolean inStrip(InventoryScreen s, double mx, double my) {
        int x = s.getGuiLeft(), y = s.getGuiTop() - H - 4;
        return mx >= x && mx < x + s.getXSize() && my >= y && my < y + H;
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s)) return;
        GuiGraphics g = e.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        SpecialData d = ClientHooks.data;
        int x = s.getGuiLeft(), y = s.getGuiTop() - H - 4, w = s.getXSize();
        Ui.panel(g, x, y, w, H);
        int cw = (w - 8) / SpecialData.COUNT;
        int mx = e.getMouseX(), my = e.getMouseY(), hover = -1;
        for (int i = 0; i < SpecialData.COUNT; i++) {
            int cx = x + 4 + i * cw;
            Special sp = Special.values()[i];
            String letter = String.valueOf(sp.letter());
            String val = d.locked ? String.valueOf(d.eff(sp)) : "-";
            g.drawString(font, letter, cx + (cw - font.width(letter)) / 2, y + 5, 0x8A5A00, false);
            g.drawString(font, val, cx + (cw - font.width(val)) / 2, y + 15, d.eff(sp) > d.v[i] ? 0x1B6B1B : 0x202020, false);
            if (mx >= cx && mx < cx + cw && my >= y && my < y + H) hover = i;
        }
        if (hover >= 0) {
            Special sp = Special.values()[hover];
            g.renderComponentTooltip(font, List.of(
                    Component.translatable(sp.key()).append(": " + (d.locked ? d.eff(sp) : "-")),
                    Component.translatable(sp.descKey()),
                    Component.translatable("specialvats.lv", d.level, d.points),
                    Component.translatable("specialvats.click")), mx, my);
        } else if (inStrip(s, mx, my)) {
            g.renderComponentTooltip(font, List.of(Component.translatable("specialvats.lv", d.level, d.points), Component.translatable("specialvats.click")), mx, my);
        }
    }
}
