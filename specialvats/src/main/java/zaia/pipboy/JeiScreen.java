package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** An empty container screen (no slots, no inventory): JEI treats it as a container screen and shows its full item list, recipes and bookmarks on it. */
public class JeiScreen extends AbstractContainerScreen<JeiScreen.Empty> {
    public static final class Empty extends AbstractContainerMenu {
        Empty() { super(null, 0); }
        @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player p) { return true; }
    }

    public JeiScreen(Inventory inv) {
        super(new Empty(), inv, Component.literal("JEI"));
        imageWidth = 176; imageHeight = 166;
    }

    @Override
    protected void init() {
        super.init();
        leftPos = (width - imageWidth) / 2; topPos = (height - imageHeight) / 2;
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) { }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        g.drawString(font, "RECIPES (JEI)   Tab / Esc close", 8, 6, Ui.G, true);
    }
}
