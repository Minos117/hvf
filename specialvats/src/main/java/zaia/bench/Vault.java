package zaia.bench;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

/** 54 slots, each one item type with a huge count (no extra stacks). Counts live in an int array, not in the ItemStack. */
public final class Vault implements IItemHandler {
    public static final int SLOTS = 54;
    public static final int CAP = 500_000_000;

    final ItemStack[] keys = new ItemStack[SLOTS];
    final int[] cnt = new int[SLOTS];
    Runnable changed = () -> { };
    /** bumped on every change: menus compare it to know when to resync */
    public int rev;

    Vault() { java.util.Arrays.fill(keys, ItemStack.EMPTY); }

    private ItemStack make(int i, int n) { ItemStack s = keys[i].copy(); s.setCount(n); return s; }

    private int find(ItemStack st) {
        for (int i = 0; i < SLOTS; i++) if (cnt[i] > 0 && ItemStack.isSameItemSameTags(keys[i], st)) return i;
        return -1;
    }

    @Override public int getSlots() { return SLOTS; }
    @Override public ItemStack getStackInSlot(int i) { return cnt[i] <= 0 ? ItemStack.EMPTY : make(i, cnt[i]); }
    @Override public int getSlotLimit(int i) { return CAP; }
    @Override public boolean isItemValid(int i, ItemStack s) { return true; }

    @Override
    public ItemStack insertItem(int i, ItemStack st, boolean sim) {
        if (st.isEmpty()) return st;
        if (cnt[i] > 0) { if (!ItemStack.isSameItemSameTags(keys[i], st)) return st; }
        else if (find(st) >= 0) return st; // same item already has its slot: never start a second stack
        int n = Math.min(CAP - cnt[i], st.getCount());
        if (n <= 0) return st;
        if (!sim) {
            if (cnt[i] <= 0) { keys[i] = st.copy(); keys[i].setCount(1); }
            cnt[i] += n;
            rev++;
            changed.run();
        }
        ItemStack r = st.copy(); r.setCount(st.getCount() - n);
        return r.isEmpty() ? ItemStack.EMPTY : r;
    }

    @Override
    public ItemStack extractItem(int i, int amount, boolean sim) {
        if (amount <= 0 || cnt[i] <= 0) return ItemStack.EMPTY;
        int n = Math.min(amount, cnt[i]);
        ItemStack r = make(i, n);
        if (!sim) { cnt[i] -= n; if (cnt[i] <= 0) { cnt[i] = 0; keys[i] = ItemStack.EMPTY; } rev++; changed.run(); }
        return r;
    }

    /** put into the slot already holding this item, else the first empty slot; returns what did not fit */
    ItemStack insertAny(ItemStack st) {
        if (st.isEmpty()) return st;
        int i = find(st);
        if (i < 0) for (int k = 0; k < SLOTS; k++) if (cnt[k] <= 0) { i = k; break; }
        return i < 0 ? st : insertItem(i, st, false);
    }

    CompoundTag save() {
        ListTag l = new ListTag();
        for (int i = 0; i < SLOTS; i++) {
            if (cnt[i] <= 0) continue;
            CompoundTag t = new CompoundTag();
            t.putByte("Slot", (byte) i);
            t.put("Item", keys[i].save(new CompoundTag()));
            t.putInt("Cnt", cnt[i]);
            l.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("Items", l);
        return out;
    }

    void load(CompoundTag tag) {
        java.util.Arrays.fill(keys, ItemStack.EMPTY);
        java.util.Arrays.fill(cnt, 0);
        ListTag l = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int k = 0; k < l.size(); k++) {
            CompoundTag t = l.getCompound(k);
            int i = t.getByte("Slot");
            if (i < 0 || i >= SLOTS) continue;
            ItemStack s = ItemStack.of(t.getCompound("Item"));
            if (s.isEmpty()) continue;
            s.setCount(1);
            keys[i] = s;
            cnt[i] = Math.min(CAP, Math.max(0, t.getInt("Cnt")));
        }
    }
}
