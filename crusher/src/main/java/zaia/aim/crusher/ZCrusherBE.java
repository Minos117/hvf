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
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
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
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Slots: 0 ore chunk, 1 charcoal, 2 Fortune book, 3 output (raw ore x2, times the Fortune bonus). Runs on RF (20/tick) or charcoal. */
public class ZCrusherBE extends BaseContainerBlockEntity implements WorldlyContainer {
    public static final int TIME = 80, CRUSHES_PER_COAL = 8, RF_PER_TICK = 20, CAP = 20000;
    private static final Map<ResourceLocation, Item> RAW = new HashMap<>();

    private final NonNullList<ItemStack> items = NonNullList.withSize(4, ItemStack.EMPTY);
    private int progress, burn, working;
    private boolean viaCoal, whitelist;
    final SimpleContainer filter = new SimpleContainer(9);
    { filter.addListener(c -> setChanged()); }
    private final Energy energy = new Energy();
    final net.minecraftforge.fluids.capability.templates.FluidTank tank = new net.minecraftforge.fluids.capability.templates.FluidTank(ZConfig.tankMb(), fs -> ZConfig.fluidFuel(fs.getFluid()) > 0) { @Override protected void onContentsChanged() { setChanged(); } };
    private final LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> fluidCap = LazyOptional.of(() -> new net.minecraftforge.fluids.capability.IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public net.minecraftforge.fluids.FluidStack getFluidInTank(int t) { return tank.getFluid(); }
        @Override public int getTankCapacity(int t) { return tank.getCapacity(); }
        @Override public boolean isFluidValid(int t, net.minecraftforge.fluids.FluidStack st) { return tank.isFluidValid(st); }
        @Override public int fill(net.minecraftforge.fluids.FluidStack st, FluidAction a) { return tank.fill(st, a); }
        @Override public net.minecraftforge.fluids.FluidStack drain(net.minecraftforge.fluids.FluidStack st, FluidAction a) { return net.minecraftforge.fluids.FluidStack.EMPTY; }
        @Override public net.minecraftforge.fluids.FluidStack drain(int n, FluidAction a) { return net.minecraftforge.fluids.FluidStack.EMPTY; }
    });
    private final LazyOptional<EnergyStorage> energyCap = LazyOptional.of(() -> energy);
    final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return switch (i) { case 0 -> progress; case 1 -> burn; case 2 -> energy.getEnergyStored(); case 3 -> working; case 4 -> whitelist ? 1 : 0; case 5 -> tank.getFluidAmount(); case 6 -> tank.getCapacity(); default -> tank.isEmpty() ? 0 : net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(tank.getFluid().getFluid()).getPath().contains("lava") ? 1 : 2; }; }
        @Override public void set(int i, int v) { if (i == 4) { whitelist = v != 0; setChanged(); } }
        @Override public int getCount() { return 8; }
    };

    static final class Energy extends EnergyStorage {
        Energy() { super(CAP, 5000, 0); }
        void use(int n) { energy = Math.max(0, energy - n); }
        void put(int n) { energy = Math.min(capacity, Math.max(0, n)); }
    }
    private final LazyOptional<? extends IItemHandlerModifiable>[] handlers = SidedInvWrapper.create(this, Direction.DOWN, Direction.UP, Direction.NORTH);

    public ZCrusherBE(BlockPos pos, BlockState state) { super(ZaiaCrusher.CRUSHER_BE.get(), pos, state); }

    /** raw ore that one ore chunk turns into, or null if this is not a chunk / no raw ore exists for it */
    static Item rawFor(ItemStack s) {
        if (s.isEmpty()) return null;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (id == null || !id.getNamespace().equals("exdeorum") || !id.getPath().endsWith("_ore_chunk") || ZConfig.blocked(id)) return null;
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

    public static boolean isChunk(ItemStack s) {
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && id.getNamespace().equals("exdeorum") && id.getPath().endsWith("_ore_chunk") && !ZConfig.blocked(id);
    }

    /** filter row: listed items match; blacklist rejects matches, whitelist accepts only matches */
    public static boolean passes(net.minecraft.world.Container f, boolean white, ItemStack s) {
        boolean m = false;
        for (int i = 0; i < f.getContainerSize(); i++) if (!f.getItem(i).isEmpty() && f.getItem(i).is(s.getItem())) { m = true; break; }
        return white == m;
    }

    public static boolean isFuel(ItemStack s) {
        if (s.is(net.minecraft.tags.ItemTags.COALS)) return true;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(s.getItem());
        return id != null && ZConfig.extraFuel(id);
    }

    private int bookLevel(net.minecraft.world.item.enchantment.Enchantment e) {
        ItemStack b = items.get(2);
        if (b.isEmpty()) return 0;
        int l = EnchantmentHelper.getItemEnchantmentLevel(e, b);
        if (b.is(Items.ENCHANTED_BOOK)) l = Math.max(l, EnchantmentHelper.deserializeEnchantments(EnchantedBookItem.getEnchantments(b)).getOrDefault(e, 0));
        return l;
    }

    private int fortune() { return bookLevel(Enchantments.BLOCK_FORTUNE); }

    /** progress units per tick: 2 (= 40 ticks per crush) plus 1 per Efficiency level */
    private int speed() { return 2 + bookLevel(Enchantments.BLOCK_EFFICIENCY); }

    private int space(Item it) {
        ItemStack o = items.get(3);
        return o.isEmpty() ? it.getMaxStackSize() : o.is(it) ? o.getMaxStackSize() - o.getCount() : 0;
    }

    private void give(Item it, int n) {
        ItemStack o = items.get(3);
        if (o.isEmpty()) items.set(3, new ItemStack(it, n)); else o.grow(n);
    }

    public static void tick(Level l, BlockPos p, BlockState s, ZCrusherBE be) {
        ItemStack in = be.items.get(0);
        Item out = rawFor(in);
        int f = be.fortune();
        boolean ok = out != null && passes(be.filter, be.whitelist, in) && be.space(out) >= 2 * (f + 1);
        boolean powered = false;
        if (ok) {
            if (be.energy.getEnergyStored() >= RF_PER_TICK) { be.energy.use(RF_PER_TICK); powered = true; be.viaCoal = false; }
            else {
                if (be.burn <= 0 && be.tank.getFluidAmount() >= 100) {
                    int tpb = ZConfig.fluidFuel(be.tank.getFluid().getFluid());
                    if (tpb > 0) { be.tank.drain(100, net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE); be.burn = Math.max(1, Math.round((tpb / 10f) / Math.max(1, ZConfig.coalTicks()) * CRUSHES_PER_COAL)); be.setChanged(); }
                }
                if (be.burn <= 0 && isFuel(be.items.get(1))) { be.items.get(1).shrink(1); be.burn = CRUSHES_PER_COAL; be.setChanged(); }
                if (be.burn > 0) { powered = true; be.viaCoal = true; }
            }
        }
        be.working = powered ? 1 : 0;
        if (!powered) { if (be.progress > 0) be.progress--; return; }
        be.progress += be.speed();
        if (be.progress < TIME) return;
        be.progress = 0;
        if (be.viaCoal) be.burn--;
        int mult = Math.max(0, l.random.nextInt(f + 2) - 1) + 1;   // same shape as vanilla ore Fortune
        in.shrink(1);
        be.give(out, 2 * mult);
        be.setChanged();
    }

    @Override protected Component getDefaultName() { return Component.translatable("block.zaiacrusher.ore_crusher"); }
    @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new ZCrusherMenu(id, inv, this, filter, data); }
    @Override public int getContainerSize() { return 4; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { ItemStack r = ContainerHelper.removeItem(items, i, n); if (!r.isEmpty()) setChanged(); return r; }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); if (s.getCount() > getMaxStackSize()) s.setCount(getMaxStackSize()); setChanged(); }
    @Override public boolean stillValid(Player p) { return Container.stillValidBlockEntity(this, p); }
    @Override public void clearContent() { items.clear(); }

    public static boolean canPlace(int slot, ItemStack s) {
        return switch (slot) {
            case 0 -> isChunk(s);
            case 1 -> isFuel(s);
            case 2 -> s.is(Items.ENCHANTED_BOOK) || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_FORTUNE, s) > 0 || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY, s) > 0;
            default -> false;
        };
    }
    @Override public boolean canPlaceItem(int slot, ItemStack s) { return canPlace(slot, s) && (slot != 0 || passes(filter, whitelist, s)); }
    @Override public int[] getSlotsForFace(Direction d) { return d == Direction.DOWN ? new int[]{3} : new int[]{0, 1, 2, 3}; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack s, @Nullable Direction d) { return canPlaceItem(slot, s); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack s, Direction d) { return slot == 3; }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        ContainerHelper.saveAllItems(t, items);
        t.putInt("Progress", progress);
        t.putInt("Burn", burn);
        t.putInt("Energy", energy.getEnergyStored());
        t.put("Tank", tank.writeToNBT(new CompoundTag()));
        t.put("Filter", filter.createTag());
        t.putBoolean("White", whitelist);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        items.clear();
        ContainerHelper.loadAllItems(t, items);
        progress = t.getInt("Progress");
        burn = t.getInt("Burn");
        energy.put(t.getInt("Energy"));
        tank.readFromNBT(t.getCompound("Tank"));
        if (t.contains("Filter")) filter.fromTag(t.getList("Filter", 10));
        whitelist = t.getBoolean("White");
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (!remove && cap == ForgeCapabilities.ENERGY) return energyCap.cast();
        if (!remove && cap == ForgeCapabilities.FLUID_HANDLER) return fluidCap.cast();
        if (!remove && cap == ForgeCapabilities.ITEM_HANDLER) {
            return (side == Direction.DOWN ? handlers[0] : side == null || side == Direction.UP ? handlers[1] : handlers[2]).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        for (var h : handlers) h.invalidate();
        energyCap.invalidate();
        fluidCap.invalidate();
    }
}
