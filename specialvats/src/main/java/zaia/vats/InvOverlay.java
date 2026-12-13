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

/** Small read-only SPECIAL strip above the player inventory. Hover a cell for its name and effect. */
@Mod.EventBusSubscriber(modid = "specialvats", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class InvOverlay {
    private static final int H = 26;

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Post e) {
        if (!(e.getScreen() instanceof InventoryScreen s)) return;
        GuiGraphics g = e.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        int x = s.getGuiLeft(), y = s.getGuiTop() - H - 4, w = s.getXSize();
        g.fill(x, y, x + w, y + H, 0xFF000000);                         // vanilla-style panel
        g.fill(x + 1, y + 1, x + w - 1, y + H - 1, 0xFFC6C6C6);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 2, y + H - 1, 0xFFFFFFFF);
        g.fill(x + 1, y + H - 2, x + w - 1, y + H - 1, 0xFF555555);
        g.fill(x + w - 2, y + 1, x + w - 1, y + H - 1, 0xFF555555);
        int cw = (w - 8) / SpecialData.COUNT;
        int mx = e.getMouseX(), my = e.getMouseY(), hover = -1;
        for (int i = 0; i < SpecialData.COUNT; i++) {
            int cx = x + 4 + i * cw;
            String letter = String.valueOf(Special.values()[i].letter());
            String val = ClientHooks.locked ? String.valueOf(ClientHooks.values[i]) : "-";
            g.drawString(font, letter, cx + (cw - font.width(letter)) / 2, y + 5, 0x8A5A00, false);
            g.drawString(font, val, cx + (cw - font.width(val)) / 2, y + 15, 0x202020, false);
            if (mx >= cx && mx < cx + cw && my >= y && my < y + H) hover = i;
        }
        if (hover >= 0) {
            Special sp = Special.values()[hover];
            g.renderComponentTooltip(font, List.of(
                    Component.translatable(sp.key()).append(": " + (ClientHooks.locked ? ClientHooks.values[hover] : "-")),
                    Component.translatable(sp.descKey())), mx, my);
        }
    }
}
