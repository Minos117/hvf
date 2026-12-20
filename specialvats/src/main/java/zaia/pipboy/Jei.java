package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.List;

/** JEI-free facade: nothing here touches a JEI class unless JEI is installed and running */
final class Jei {
    private static final boolean LOADED = ModList.get().isLoaded("jei");
    static boolean ok() { return LOADED && JeiBridge.rt != null; }
    static List<ItemStack> items() { return JeiBridge.items(); }
    /** recipe layouts making (uses = false) or using the stack, at most max */
    static List<Object> layouts(ItemStack s, boolean uses, int max) { return JeiBridge.layouts(s, uses, max); }
    static int count(ItemStack s, boolean uses) { return JeiBridge.count(s, uses); }
    static int w(Object l) { return JeiBridge.w(l); }
    static int h(Object l) { return JeiBridge.h(l); }
    static int padX(Object l) { return JeiBridge.padX(l); }
    static int padY(Object l) { return JeiBridge.padY(l); }
    static String title(Object l) { return JeiBridge.title(l); }
    static void draw(Object l, GuiGraphics g, int x, int y, int mx, int my) { JeiBridge.draw(l, g, x, y, mx, my); }
    static void overlays(Object l, GuiGraphics g, int mx, int my) { JeiBridge.overlays(l, g, mx, my); }
    static ItemStack under(Object l, int mx, int my) { return JeiBridge.under(l, mx, my); }
    private Jei() { }
}
