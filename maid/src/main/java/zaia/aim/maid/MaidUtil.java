package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;

import java.util.function.Predicate;

public final class MaidUtil {
    private MaidUtil() {}

    /** true: when the magazine is empty the maid refills it for free (no ammo item needed). */
    public static final boolean FREE_AMMO = true;

    public static boolean isGun(ItemStack s) {
        return !s.isEmpty() && IGun.getIGunOrNull(s) != null;
    }

    public static boolean isMelee(ItemStack s) {
        if (s.isEmpty()) return false;
        var i = s.getItem();
        return i instanceof SwordItem || i instanceof AxeItem || i instanceof TridentItem;
    }

    /** Maid inventory without the hand slots (getAvailableInv(false) = backpack slots first, hand slots last). */
    private static int invSlots(EntityMaid m, IItemHandler inv) {
        return Math.max(0, inv.getSlots() - m.getHandsInvWrapper().getSlots());
    }

    private static int findSlot(EntityMaid m, IItemHandler inv, Predicate<ItemStack> p) {
        int n = invSlots(m, inv);
        for (int i = 0; i < n; i++) if (p.test(inv.getStackInSlot(i))) return i;
        return -1;
    }

    public static boolean has(EntityMaid m, Predicate<ItemStack> p) {
        if (p.test(m.getMainHandItem()) || p.test(m.getOffhandItem())) return true;
        return findSlot(m, m.getAvailableInv(false), p) >= 0;
    }

    /** Make sure the main hand holds an item matching p, taking it from the maid's inventory if needed. */
    public static boolean hold(EntityMaid m, Predicate<ItemStack> p) {
        if (p.test(m.getMainHandItem())) return true;
        IItemHandler inv = m.getAvailableInv(false);
        int slot = findSlot(m, inv, p);
        if (slot >= 0) return swapIn(m, inv, slot);
        if (p.test(m.getOffhandItem())) { // gun/tool in the off hand: move it to the main hand
            ItemStack off = m.getOffhandItem().copy();
            ItemStack old = m.getMainHandItem().copy();
            m.setItemInHand(InteractionHand.MAIN_HAND, off);
            m.setItemInHand(InteractionHand.OFF_HAND, old);
            return true;
        }
        return false;
    }

    private static boolean swapIn(EntityMaid m, IItemHandler inv, int slot) {
        ItemStack in = inv.extractItem(slot, inv.getStackInSlot(slot).getCount(), false);
        if (in.isEmpty()) return false;
        ItemStack old = m.getMainHandItem().copy();
        m.setItemInHand(InteractionHand.MAIN_HAND, in);
        if (!old.isEmpty()) {
            ItemStack rest = insertNoHands(m, inv, old);
            if (!rest.isEmpty()) m.spawnAtLocation(rest);
        }
        return true;
    }

    private static ItemStack insertNoHands(EntityMaid m, IItemHandler inv, ItemStack st) {
        int n = invSlots(m, inv);
        for (int i = 0; i < n && !st.isEmpty(); i++) st = inv.insertItem(i, st, false);
        return st;
    }

    private static float score(ItemStack s, BlockState st) {
        if (s.isEmpty()) return 0f;
        if (st.requiresCorrectToolForDrops() && !s.isCorrectToolForDrops(st)) return 0f;
        if (s.getMaxDamage() > 0 && s.getDamageValue() >= s.getMaxDamage() - 1) return 0f;
        return Math.max(0.01f, s.getDestroySpeed(st));
    }

    /** Hold the best tool of the given kind (axe / pickaxe) for this block. false = she has none that works. */
    public static boolean holdBestTool(EntityMaid m, BlockState st, Predicate<ItemStack> kind) {
        ItemStack cur = m.getMainHandItem();
        float best = kind.test(cur) ? score(cur, st) : 0f;
        int bestSlot = -1;
        IItemHandler inv = m.getAvailableInv(false);
        int n = invSlots(m, inv);
        for (int i = 0; i < n; i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (!kind.test(s)) continue;
            float sc = score(s, st);
            if (sc > best + 0.01f) { best = sc; bestSlot = i; }
        }
        if (bestSlot >= 0) return swapIn(m, inv, bestSlot);
        return best > 0f;
    }
}
