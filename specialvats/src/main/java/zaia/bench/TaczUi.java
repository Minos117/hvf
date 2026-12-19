package zaia.bench;

import it.unimi.dsi.fastutil.ints.Int2IntArrayMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** Client side of the TACZ chest pull: the gun smith table screen also counts the materials that sit in nearby chests. */
@Mod.EventBusSubscriber(modid = Bench.ID, value = Dist.CLIENT)
public final class TaczUi {
    private static final String SCREEN = "com.tacz.guns.client.gui.GunSmithTableScreen";
    private static final Map<Item, Integer> CHEST = new HashMap<>();
    private static Field fRecipe, fCount;
    private static boolean failed;

    private TaczUi() { }

    static void counts(Net.TzCnt m) {
        CHEST.clear();
        for (Net.Cnt c : m.items()) { Item it = ForgeRegistries.ITEMS.getValue(c.id()); if (it != null) CHEST.put(it, c.n()); }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null || mc.player == null || !mc.screen.getClass().getName().equals(SCREEN)) { if (!CHEST.isEmpty() && mc.screen == null) CHEST.clear(); return; }
        if (mc.player.tickCount % 10 == 0) Net.CH.sendToServer(new Net.TzReq());
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre e) {
        if (failed || CHEST.isEmpty() || !e.getScreen().getClass().getName().equals(SCREEN)) return;
        try { patch(e.getScreen()); } catch (Throwable t) { failed = true; com.mojang.logging.LogUtils.getLogger().warn("[zaiabench] TACZ screen chest counts off: {}", t.toString()); }
    }

    private static void patch(Object screen) throws Exception {
        if (fRecipe == null) {
            fRecipe = screen.getClass().getDeclaredField("selectedRecipe"); fRecipe.setAccessible(true);
            fCount = screen.getClass().getDeclaredField("playerIngredientCount"); fCount.setAccessible(true);
        }
        var r = (com.tacz.guns.crafting.GunSmithTableRecipe) fRecipe.get(screen);
        var map = (Int2IntArrayMap) fCount.get(screen);
        var pl = Minecraft.getInstance().player;
        if (r == null || map == null || pl == null) return;
        var in = r.getInputs();
        for (int i = 0; i < in.size(); i++) {
            Ingredient ing = in.get(i).getIngredient();
            int n = 0;
            for (ItemStack s : pl.getInventory().items) if (!s.isEmpty() && ing.test(s)) n += s.getCount();
            for (var c : CHEST.entrySet()) if (ing.test(new ItemStack(c.getKey()))) n += c.getValue();
            map.put(i, n);
        }
    }
}
