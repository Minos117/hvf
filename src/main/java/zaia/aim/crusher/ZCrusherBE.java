package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import zaia.aim.Reg;

import java.util.HashMap;
import java.util.Map;

/** Slots: 0 ore chunk, 1 charcoal, 2 Fortune book, 3-4 output (raw ore x2, times the Fortune bonus). */
public class ZCrusherBE extends BaseContainerBlockEntity implements WorldlyContainer {
    private static final int TIME = 40, CRUSHES_PER_COAL = 8;
    private static final Map<ResourceLocation, Item> RAW = new HashMap<>();

    private final NonNullList<ItemStack> items = NonNullList.withSize(5, ItemStack.EMPTY);
    private int progress, burn;
    private final LazyOptional<? extends IItemHandlerModifiable>[] handlers = SidedInvWrapper.create(this, Direction.DOWN, Direction.UP, Direction.NORTH);

    public ZCrusherBE(BlockPos pos, BlockState state) { super(Reg.CRUSHER_BE.get(), pos, state); }

    /** raw ore that one ore chunk turns into, or null if this is not a chunk / no raw ore exists for it */
    static Item rawFor(ItemStack s) {
        if (s.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null || !id.getNamespace().equals("exdeorum") || !id.getPath().endsWith("_ore_chunk")) return null;
        Item hit = RAW.get(id);
        if (hit != null) return hit;
        String metal = id.getPath().substring(0, id.getPath().length() - "_ore_chunk".length());
        var tag = ForgeRegistries.ITEMS.tags();
        if (tag == null) return null;
        Item best = null;
        for (Item i : tag.getTag(ItemTags.create(new ResourceLocation("forge", "raw_materials/" + metal)))) {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(i);
            if (best == null || (k != null && k.getNamespace().equals("minecraft"))) best = i;
        }
        if (best != null) RAW.put(id, best);
        return best;
    }

    private static boolean isChunk(ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && id.getNamespace().equals("exdeorum") && id.getPath().endsWith("_ore_chunk");
    }

    private int fortune() {
        ItemStack b = items.get(2);
        if (b.isEmpty()) return 0;
        int l = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, b);
        if (b.is(Items.ENCHANTED_BOOK)) l = Math.max(l, EnchantmentHelper.deserializeEnchantments(EnchantedBookItem.getEnchantments(b)).getOrDefault(Enchantments.BLOCK_FORTUNE, 0));
        return l;
    }

    private int space(Item it) {
        int n = 0;
        for (int i = 3; i <= 4; i++) {
            ItemStack o = items.get(i);
            if (o.isEmpty()) n += it.getMaxStackSize();
            else if (o.is(it)) n += o.getMaxStackSize() - o.getCount();
        }
        return n;
    }

    private void give(Item it, int n) {
        for (int i = 3; i <= 4 && n > 0; i++) {
            ItemStack o = items.get(i);
            if (o.isEmpty()) { int c = Math.min(n, it.getMaxStackSize()); items.set(i, new ItemStack(it, c)); n -= c; }
            else if (o.is(it)) { int c = Math.min(n, o.getMaxStackSize() - o.getCount()); o.grow(c); n -= c; }
        }
    }

    public static void tick(Level l, BlockPos p, BlockState s, ZCrusherBE be) {
        ItemStack in = be.items.get(0);
        Item out = rawFor(in);
        int f = be.fortune();
        if (out == null || be.space(out) < 2 * (f + 1)) { be.progress = 0; return; }
        if (be.burn <= 0) {
            ItemStack c = be.items.get(1);
            if (!c.is(Items.CHARCOAL)) { be.progress = 0; return; }
            c.shrink(1);
            be.burn = CRUSHES_PER_COAL;
            be.setChanged();
        }
        if (++be.progress < TIME) return;
        be.progress = 0;
        be.burn--;
        int mult = Math.max(0, l.random.nextInt(f + 2) - 1) + 1;   // same shape as vanilla ore Fortune
        in.shrink(1);
        be.give(out, 2 * mult);
        be.setChanged();
    }

    @Override protected Component getDefaultName() { return Component.translatable("block.zaiaaim.ore_crusher"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new HopperMenu(id, inv, this); }
    @Override public int getContainerSize() { return 5; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { ItemStack r = ContainerHelper.removeItem(items, i, n); if (!r.isEmpty()) setChanged(); return r; }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); if (s.getCount() > getMaxStackSize()) s.setCount(getMaxStackSize()); setChanged(); }
    @Override public boolean stillValid(Player p) { return Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); }

    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        return switch (slot) {
            case 0 -> isChunk(s);
            case 1 -> s.is(Items.CHARCOAL);
            case 2 -> s.is(Items.ENCHANTED_BOOK) || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, s) > 0;
            default -> false;
        };
    }
    @Override public int[] getSlotsForFace(Direction d) { return d == Direction.DOWN ? new int[]{3, 4} : new int[]{0, 1, 2, 3, 4}; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack s, @Nullable Direction d) { return canPlaceItem(slot, s); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack s, Direction d) { return slot >= 3; }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        ContainerHelper.saveAllItems(t, items);
        t.putInt("Progress", progress);
        t.putInt("Burn", burn);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        items.clear();
        ContainerHelper.loadAllItems(t, items);
        progress = t.getInt("Progress");
        burn = t.getInt("Burn");
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (!remove && cap == ForgeCapabilities.ITEM_HANDLER) {
            return (side == Direction.DOWN ? handlers[0] : side == null || side == Direction.UP ? handlers[1] : handlers[2]).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (var h : handlers) h.invalidate();
    }
}
