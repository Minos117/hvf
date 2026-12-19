package zaia.bench;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * TACZ's gun smith table crafts through the player's item-handler capability. While that table is open, this makes the capability
 * show the player's inventory followed by every chest / barrel / shulker / vault within the bench radius, so gun crafting takes its
 * materials from nearby chests too. Anything else that asks for the player's handler gets the normal inventory.
 */
@Mod.EventBusSubscriber(modid = Bench.ID)
public final class TaczPull {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final String MENU = "com.tacz.guns.inventory.GunSmithTableMenu";
    private static Field field;
    private static boolean failed;

    private TaczPull() { }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide || !(e.getEntity() instanceof ServerPlayer p) || failed) return;
        try {
            if (field == null) {
                try { field = Player.class.getDeclaredField("playerJoinedHandler"); }
                catch (NoSuchFieldException ex) {
                    for (Field f : Player.class.getDeclaredFields()) if (f.getType() == LazyOptional.class) { field = f; break; }
                }
                if (field == null) throw new NoSuchFieldException("playerJoinedHandler");
                field.setAccessible(true);
            }
            Pull h = new Pull(p);
            field.set(p, LazyOptional.of(() -> h));
        } catch (Throwable t) {
            failed = true;
            LOG.warn("[zaiabench] TACZ chest pull not available: {}", t.toString());
        }
    }

    /** server: totals of every item in the chests / barrels / vaults around the player (not the player's own inventory) */
    static void sendCounts(ServerPlayer p) {
        if (!p.containerMenu.getClass().getName().equals(MENU) || !(p.level() instanceof ServerLevel sl)) return;
        java.util.Map<net.minecraft.world.item.Item, Integer> m = new java.util.HashMap<>();
        for (IItemHandler h : Storage.scan(sl, p.blockPosition(), null).handlers())
            for (int i = 0; i < h.getSlots(); i++) { ItemStack s = h.getStackInSlot(i); if (!s.isEmpty()) m.merge(s.getItem(), s.getCount(), Integer::sum); }
        List<Net.Cnt> l = new ArrayList<>();
        for (var e : m.entrySet()) {
            var k = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(e.getKey());
            if (k != null && l.size() < 500) l.add(new Net.Cnt(k, e.getValue()));
        }
        Net.toClient(p, new Net.TzCnt(l));
    }

    static final class Pull implements IItemHandler {
        private final ServerPlayer p;
        private final PlayerMainInvWrapper base;
        private long stamp = Long.MIN_VALUE;
        private List<IItemHandler> parts = List.of();

        Pull(ServerPlayer p) { this.p = p; this.base = new PlayerMainInvWrapper(p.getInventory()); }

        private List<IItemHandler> parts() {
            if (!p.containerMenu.getClass().getName().equals(MENU)) return List.of(base);
            long t = p.level().getGameTime();
            if (t != stamp) {
                stamp = t;
                List<IItemHandler> l = new ArrayList<>();
                l.add(base);
                if (p.level() instanceof ServerLevel sl) l.addAll(Storage.scan(sl, p.blockPosition(), null).handlers());
                parts = l;
            }
            return parts;
        }

        /** returns {part index, slot inside the part} */
        private int[] at(int slot) {
            int i = 0;
            for (IItemHandler h : parts()) {
                int n = h.getSlots();
                if (slot < n) return new int[]{i, slot};
                slot -= n; i++;
            }
            return null;
        }

        @Override public int getSlots() { int n = 0; for (IItemHandler h : parts()) n += h.getSlots(); return n; }
        @Override public ItemStack getStackInSlot(int slot) { int[] a = at(slot); return a == null ? ItemStack.EMPTY : parts().get(a[0]).getStackInSlot(a[1]); }
        @Override public ItemStack insertItem(int slot, ItemStack s, boolean sim) { int[] a = at(slot); return a == null ? s : parts().get(a[0]).insertItem(a[1], s, sim); }
        @Override public ItemStack extractItem(int slot, int amount, boolean sim) { int[] a = at(slot); return a == null ? ItemStack.EMPTY : parts().get(a[0]).extractItem(a[1], amount, sim); }
        @Override public int getSlotLimit(int slot) { int[] a = at(slot); return a == null ? 64 : parts().get(a[0]).getSlotLimit(a[1]); }
        @Override public boolean isItemValid(int slot, ItemStack s) { int[] a = at(slot); return a != null && parts().get(a[0]).isItemValid(a[1], s); }
    }
}
