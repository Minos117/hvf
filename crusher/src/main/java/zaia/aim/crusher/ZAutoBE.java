package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Coal-fired Ex Deorum machines. Slots: 0 input, 1 tool (hammer / mesh), 2 coal, 3.. output.
 * Hoppers/pipes: down = output only, any other side = input, tool and coal (each item goes to the slot that accepts it).
 */
public abstract class ZAutoBE extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int COAL = 2, OUT = 3;
    protected final NonNullList<ItemStack> items;
    protected int progress, burn, burnMax = 1600;
    protected final List<ItemStack> pending = new ArrayList<>();
    /** liquid fuel (lava, oil ...): 100 mB = one tenth of a bucket's burn time */
    protected final FluidTank tank = new FluidTank(ZConfig.tankMb(), fs -> ZConfig.fluidFuel(fs.getFluid()) > 0) { @Override protected void onContentsChanged() { setChanged(); } };
    private final LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int t) { return tank.getFluid(); }
        @Override public int getTankCapacity(int t) { return tank.getCapacity(); }
        @Override public boolean isFluidValid(int t, FluidStack st) { return tank.isFluidValid(st); }
        @Override public int fill(FluidStack st, FluidAction a) { return tank.fill(st, a); }
        @Override public FluidStack drain(FluidStack st, FluidAction a) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int n, FluidAction a) { return FluidStack.EMPTY; }
    });
    final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return switch (i) { case 0 -> progress * 1000 / Math.max(1, total() * 100); case 1 -> 1000; case 2 -> burn; case 3 -> burnMax; case 4 -> tank.getFluidAmount(); case 5 -> tank.getCapacity(); default -> tank.isEmpty() ? 0 : net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(tank.getFluid().getFluid()).getPath().contains("lava") ? 1 : 2; }; }
        @Override public void set(int i, int v) { }
        @Override public int getCount() { return 7; }
    };
    private final LazyOptional<? extends net.minecraftforge.items.IItemHandlerModifiable>[] handlers = SidedInvWrapper.create(this, Direction.DOWN, Direction.UP, Direction.NORTH);

    protected ZAutoBE(BlockEntityType<?> t, BlockPos p, BlockState s, int size) {
        super(t, p, s);
        items = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    protected abstract int total();
    /** progress points per tick (100 = normal speed), from the Efficiency enchantment */
    protected abstract int speed();
    /** cheap check that there is something to do this tick */
    protected abstract boolean canWork(ServerLevel l);
    /** progress finished: produce results into pending */
    protected abstract void finish(ServerLevel l);
    protected abstract boolean sieve();

    public boolean isBurning() { return burn > 0; }

    public static boolean isCoal(ItemStack s) { return s.is(net.minecraft.tags.ItemTags.COALS); }

    private boolean flush() {
        for (var it = pending.iterator(); it.hasNext(); ) {
            ItemStack st = it.next();
            for (int i = OUT; i < items.size() && !st.isEmpty(); i++) {
                ItemStack o = items.get(i);
                if (!o.isEmpty() && ItemStack.isSameItemSameTags(o, st) && o.getCount() < o.getMaxStackSize()) {
                    int n = Math.min(st.getCount(), o.getMaxStackSize() - o.getCount());
                    o.grow(n); st.shrink(n);
                }
            }
            for (int i = OUT; i < items.size() && !st.isEmpty(); i++) {
                if (items.get(i).isEmpty()) { items.set(i, st.copy()); st.setCount(0); }
            }
            if (st.isEmpty()) it.remove();
        }
        setChanged();
        return pending.isEmpty();
    }

    public static void tick(Level l, BlockPos p, BlockState s, ZAutoBE be) {
        if (!(l instanceof ServerLevel sl)) return;
        if (!be.pending.isEmpty()) { be.flush(); return; }
        boolean can = be.canWork(sl);
        boolean sync = false;
        if (be.burn > 0) { be.burn--; sync = true; }
        if (can && be.burn <= 0 && be.tank.getFluidAmount() >= 100) {
            int tpb = ZConfig.fluidFuel(be.tank.getFluid().getFluid());
            if (tpb > 0) { be.tank.drain(100, IFluidHandler.FluidAction.EXECUTE); be.burn = be.burnMax = Math.max(1, tpb / 10); sync = true; }
        }
        if (can && be.burn <= 0 && isCoal(be.items.get(COAL))) {
            be.items.get(COAL).shrink(1);
            be.burn = be.burnMax = ZConfig.coalTicks();
            sync = true;
        }
        if (can && be.burn > 0) {
            be.progress += be.speed();
            if (be.progress >= be.total() * 100) {
                be.progress = 0;
                be.finish(sl);
                be.flush();
            }
            sync = true;
        } else if (be.progress > 0) { be.progress = Math.max(0, be.progress - 200); sync = true; }
        if (sync) be.setChanged();
    }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { ItemStack r = ContainerHelper.removeItem(items, i, n); if (!r.isEmpty()) setChanged(); return r; }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); if (s.getCount() > getMaxStackSize()) s.setCount(getMaxStackSize()); setChanged(); }
    @Override public boolean stillValid(Player p) { return Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new ZAutoMenu(sieve() ? ZaiaCrusher.SIEVE_MENU.get() : ZaiaCrusher.HAMMER_MENU.get(), id, inv, this, data, sieve()); }

    @Override
    public int[] getSlotsForFace(Direction d) {
        if (d == Direction.DOWN) { int[] a = new int[items.size() - OUT]; for (int i = 0; i < a.length; i++) a[i] = OUT + i; return a; }
        return new int[]{0, 1, COAL};
    }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack s, @Nullable Direction d) { return canPlaceItem(slot, s); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack s, Direction d) { return slot >= OUT; }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        ContainerHelper.saveAllItems(t, items);
        t.putInt("Progress", progress);
        t.putInt("Burn", burn);
        t.putInt("BurnMax", burnMax);
        t.put("Tank", tank.writeToNBT(new CompoundTag()));
        ListTag lt = new ListTag();
        for (ItemStack st : pending) lt.add(st.save(new CompoundTag()));
        t.put("Pending", lt);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        items.clear();
        ContainerHelper.loadAllItems(t, items);
        progress = t.getInt("Progress");
        burn = t.getInt("Burn");
        burnMax = Math.max(1, t.getInt("BurnMax"));
        tank.readFromNBT(t.getCompound("Tank"));
        pending.clear();
        for (var e : t.getList("Pending", 10)) pending.add(ItemStack.of((CompoundTag) e));
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (!remove && cap == ForgeCapabilities.ITEM_HANDLER) {
            return (side == Direction.DOWN ? handlers[0] : side == null || side == Direction.UP ? handlers[1] : handlers[2]).cast();
        }
        if (!remove && cap == ForgeCapabilities.FLUID_HANDLER) return fluidCap.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (var h : handlers) h.invalidate();
        fluidCap.invalidate();
    }

    // ---------------------------------------------------------------- hammer

    public static class Hammer extends ZAutoBE {
        public Hammer(BlockPos p, BlockState s) { super(ZaiaCrusher.HAMMER_BE.get(), p, s, 4); }
        @Override protected boolean sieve() { return false; }
        @Override protected int total() { return ZConfig.hammerTicks(); }
        @Override protected int speed() { return Math.round(100 * (1f + 0.165f * items.get(1).getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.BLOCK_EFFICIENCY))); }
        @Override protected Component getDefaultName() { return Component.translatable("block.zaiacrusher.auto_hammer"); }

        private Direction facing() { return getBlockState().getValue(ZAutoBlock.AutoHammer.FACING); }

        /** the block in front of the hammer face, if it can be hammered (and is not something special) */
        private BlockPos target(ServerLevel l) {
            BlockPos t = worldPosition.relative(facing());
            BlockState bs = l.getBlockState(t);
            FluidState fs = bs.getFluidState();
            if (bs.isAir() || !fs.isEmpty() || bs.is(Blocks.BEDROCK) || l.getBlockEntity(t) != null || bs.getDestroySpeed(l, t) < 0) return null;
            return ZAutoRecipes.hammerable(l, new ItemStack(bs.getBlock()), ZAutoRecipes.isCompressedHammer(items.get(1))) ? t : null;
        }

        @Override
        protected boolean canWork(ServerLevel l) {
            ItemStack tool = items.get(1);
            if (!ZAutoRecipes.isHammer(tool)) return false;
            boolean comp = ZAutoRecipes.isCompressedHammer(tool);
            ItemStack in = items.get(0);
            if (!in.isEmpty() && ZAutoRecipes.hammerable(l, in, comp)) return outputFree();
            return outputFree() && target(l) != null;
        }

        private boolean outputFree() { ItemStack o = items.get(OUT); return o.isEmpty() || o.getCount() < o.getMaxStackSize(); }

        @Override
        protected void finish(ServerLevel l) {
            ItemStack tool = items.get(1);
            boolean comp = ZAutoRecipes.isCompressedHammer(tool);
            ItemStack in = items.get(0);
            List<ItemStack> res;
            int fort = tool.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE);
            if (!in.isEmpty() && ZAutoRecipes.hammerable(l, in, comp)) {
                res = ZAutoRecipes.hammer(l, in, comp, fort);
                in.shrink(1);
            } else {
                BlockPos t = target(l);
                if (t == null) return;
                res = ZAutoRecipes.hammer(l, new ItemStack(l.getBlockState(t).getBlock()), comp, fort);
                l.destroyBlock(t, false);
            }
            pending.addAll(res);
            if (tool.hurt(1, l.random, null)) { tool.shrink(1); items.set(1, ItemStack.EMPTY); }
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack s) {
            return switch (slot) {
                case 0 -> ZAutoRecipes.anyHammerable(level, s);
                case 1 -> ZAutoRecipes.isHammer(s);
                case COAL -> isCoal(s);
                default -> false;
            };
        }
    }

    // ---------------------------------------------------------------- sieve

    public static class Sieve extends ZAutoBE {
        public Sieve(BlockPos p, BlockState s) { super(ZaiaCrusher.SIEVE_BE.get(), p, s, 23); }
        @Override protected boolean sieve() { return true; }
        @Override protected int total() { return ZConfig.sieveTicks(); }
        @Override protected int speed() { return Math.round(100 * (1f + 0.17f * items.get(1).getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.BLOCK_EFFICIENCY))); }
        @Override protected Component getDefaultName() { return Component.translatable("block.zaiacrusher.auto_sieve"); }

        @Override
        protected boolean canWork(ServerLevel l) {
            ItemStack in = items.get(0), mesh = items.get(1);
            if (in.isEmpty() || !ZAutoRecipes.isMesh(mesh)) return false;
            for (int i = OUT; i < items.size(); i++) { ItemStack o = items.get(i); if (o.isEmpty() || o.getCount() < o.getMaxStackSize()) return ZAutoRecipes.anySievable(l, in); }
            return false;
        }

        @Override
        protected void finish(ServerLevel l) {
            ItemStack in = items.get(0), mesh = items.get(1);
            if (in.isEmpty() || !ZAutoRecipes.isMesh(mesh)) return;
            pending.addAll(ZAutoRecipes.sift(l, in, mesh));
            in.shrink(1);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack s) {
            return switch (slot) {
                case 0 -> ZAutoRecipes.anySievable(level, s);
                case 1 -> ZAutoRecipes.isMesh(s);
                case COAL -> isCoal(s);
                default -> false;
            };
        }
    }
    // ---------------------------------------------------------------- lava furnace

    /** Smelts like a furnace but burns liquid fuel (or coal); slot 1 takes an Efficiency book / tool as the speed upgrade. */
    public static class LavaFurnace extends ZAutoBE {
        public LavaFurnace(BlockPos p, BlockState s) { super(ZaiaCrusher.FURNACE_BE.get(), p, s, 4); }
        @Override protected boolean sieve() { return false; }
        @Override protected int total() { return ZConfig.furnaceTicks(); }
        @Override protected int speed() { return Math.round(100 * (1f + 0.5f * effLevel(items.get(1)))); }
        @Override protected Component getDefaultName() { return Component.translatable("block.zaiacrusher.lava_furnace"); }

        static int effLevel(ItemStack s) {
            return s.isEmpty() ? 0 : net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(s).getOrDefault(net.minecraft.world.item.enchantment.Enchantments.BLOCK_EFFICIENCY, 0);
        }

        private ItemStack result(ServerLevel l, ItemStack in) {
            if (in.isEmpty()) return ItemStack.EMPTY;
            return l.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, new net.minecraft.world.SimpleContainer(in.copy()), l)
                    .map(r -> r.assemble(new net.minecraft.world.SimpleContainer(in.copy()), l.registryAccess())).orElse(ItemStack.EMPTY);
        }

        @Override
        protected boolean canWork(ServerLevel l) {
            ItemStack out = result(l, items.get(0));
            if (out.isEmpty()) return false;
            ItemStack o = items.get(OUT);
            return o.isEmpty() || (ItemStack.isSameItemSameTags(o, out) && o.getCount() + out.getCount() <= o.getMaxStackSize());
        }

        @Override
        protected void finish(ServerLevel l) {
            ItemStack out = result(l, items.get(0));
            if (out.isEmpty()) return;
            items.get(0).shrink(1);
            pending.add(out);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack s) {
            return switch (slot) {
                case 0 -> !(level instanceof ServerLevel sl) || !result(sl, s).isEmpty();
                case 1 -> effLevel(s) > 0;
                case COAL -> isCoal(s);
                default -> false;
            };
        }
    }
}
