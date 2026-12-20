package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * Industrial Cobble Melter. Top layer takes cobblestone from pipes, bottom layer gives lava, middle layers take FE on the sides.
 * Slots: 0 cobblestone, 1 Fusion Core (zaiagadgets), 2..6 upgrades (tier = how many are installed, 0..5).
 */
public class MelterBE extends BlockEntity implements MenuProvider {
    public static final int UP0 = 2, SLOTS = 7, COBBLE_CAP = 4096;
    static final int[] CPB = {8, 7, 6, 5, 4, 3};

    final SimpleContainer inv = new SimpleContainer(SLOTS) {
        @Override public void setChanged() { super.setChanged(); MelterBE.this.setChanged(); }
        @Override public int getMaxStackSize() { return 64; }
    };
    int cobble, lava, fe;
    double credit;

    private static Method CH_GET, CH_EXTRACT;
    static {
        try {
            Class<?> c = Class.forName("zaia.gadgets.Charge");
            CH_GET = c.getMethod("get", ItemStack.class);
            CH_EXTRACT = c.getMethod("extract", ItemStack.class, int.class, boolean.class);
        } catch (Throwable ignored) { }
    }

    public MelterBE(BlockPos p, BlockState s) { super(ZaiaCrusher.MELTER_BE.get(), p, s); }

    public static boolean isCobble(ItemStack s) {
        return s.is(Items.COBBLESTONE) || s.is(Items.COBBLED_DEEPSLATE) || s.is(ItemTags.create(new ResourceLocation("forge", "cobblestone")));
    }
    public static boolean isCore(ItemStack s) {
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.toString().equals("zaiagadgets:fusion_core");
    }

    int tier() {
        int n = 0;
        for (int i = UP0; i < SLOTS; i++) if (inv.getItem(i).is(ZaiaCrusher.MELTER_UPGRADE.get())) n++;
        return n;
    }
    int lavaCap(int t) { return ZConfig.melterTankMb() << t; }
    int rate(int t) { return (int) Math.max(1, Math.round(ZConfig.melterRate() * Math.pow(1.5, t))); }

    int coreCharge() {
        ItemStack c = inv.getItem(1);
        if (c.isEmpty() || !isCore(c) || CH_GET == null) return 0;
        try { return (Integer) CH_GET.invoke(null, c); } catch (Throwable e) { return 0; }
    }
    void coreExtract(int n) {
        ItemStack c = inv.getItem(1);
        if (c.isEmpty() || !isCore(c) || CH_EXTRACT == null) return;
        try { CH_EXTRACT.invoke(null, c, n, false); } catch (Throwable ignored) { }
    }

    public static void tick(Level l, BlockPos p, BlockState s, MelterBE be) { be.serverTick(); }

    private int look;

    /** a stub is drawn only where something (a pipe, a cable) touches the matching face */
    private boolean touch(int dx, int dy, int dz) {
        BlockPos q = worldPosition.offset(dx, dy, dz);
        BlockEntity b = level.getBlockEntity(q);
        return b != null && !(b instanceof MelterPartBE) && !(b instanceof MelterBE);
    }
    private void refreshLook() {
        boolean top = false, down = false;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { top |= touch(a, MelterBlock.H, b); down |= touch(a, -1, b); }
        boolean[] f = new boolean[4], e = new boolean[4];
        int[][] d = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}}; // N E S W
        for (int i = 0; i < 4; i++) for (int k = -1; k <= 1; k++) {
            int ox = d[i][0] * 2 + (d[i][0] == 0 ? k : 0), oz = d[i][1] * 2 + (d[i][1] == 0 ? k : 0);
            f[i] |= touch(ox, 0, oz);
            for (int y = 1; y <= MelterBlock.H - 2; y++) e[i] |= touch(ox, y, oz);
        }
        BlockState s = getBlockState(), n = s.setValue(MelterBlock.ITEM_TOP, top).setValue(MelterBlock.FLUID_DOWN, down)
                .setValue(MelterBlock.FN, f[0]).setValue(MelterBlock.FE, f[1]).setValue(MelterBlock.FS, f[2]).setValue(MelterBlock.FW, f[3])
                .setValue(MelterBlock.EN, e[0]).setValue(MelterBlock.EE, e[1]).setValue(MelterBlock.ES, e[2]).setValue(MelterBlock.EW, e[3]);
        if (n != s) level.setBlock(worldPosition, n, 3);
    }

    private void serverTick() {
        if (++look >= 10) { look = 0; refreshLook(); }
        ItemStack in = inv.getItem(0);
        if (!in.isEmpty() && isCobble(in) && cobble < COBBLE_CAP) {
            int n = Math.min(in.getCount(), COBBLE_CAP - cobble);
            cobble += n; in.shrink(n); inv.setChanged();
        }
        int t = tier(), cap = lavaCap(t);
        int step = Math.min(rate(t), cap - lava);
        if (step <= 0) return;
        int cpb = CPB[t];
        while (credit < step && cobble > 0) { cobble--; credit += 1000.0 / cpb; }
        int m = (int) Math.min(step, Math.floor(credit));
        if (m <= 0) return;
        double perMb = ZConfig.melterFe() / 1000.0 * (1.0 - 0.1 * t);
        int cost = (int) Math.ceil(m * perMb);
        int avail = fe + coreCharge();
        if (avail < cost) {
            if (avail <= 0) return;
            m = (int) Math.floor(avail / perMb);
            if (m <= 0) return;
            cost = (int) Math.ceil(m * perMb);
        }
        int fromBuf = Math.min(fe, cost);
        fe -= fromBuf;
        if (cost > fromBuf) coreExtract(cost - fromBuf);
        credit -= m; lava += m;
        setChanged();
    }

    // ---- capabilities ----
    private final LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public @NotNull ItemStack getStackInSlot(int i) { return ItemStack.EMPTY; }
        @Override public @NotNull ItemStack insertItem(int i, @NotNull ItemStack st, boolean sim) {
            if (!isCobble(st)) return st;
            int n = Math.min(st.getCount(), COBBLE_CAP - cobble);
            if (n <= 0) return st;
            if (!sim) { cobble += n; setChanged(); }
            ItemStack r = st.copy(); r.shrink(n); return r;
        }
        @Override public @NotNull ItemStack extractItem(int i, int n, boolean sim) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int i) { return 64; }
        @Override public boolean isItemValid(int i, @NotNull ItemStack st) { return isCobble(st); }
    });
    private final LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(() -> new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public @NotNull FluidStack getFluidInTank(int t) { return lava > 0 ? new FluidStack(Fluids.LAVA, lava) : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int t) { return lavaCap(tier()); }
        @Override public boolean isFluidValid(int t, @NotNull FluidStack st) { return false; }
        @Override public int fill(FluidStack st, FluidAction a) { return 0; }
        @Override public @NotNull FluidStack drain(FluidStack st, FluidAction a) {
            return st.getFluid() == Fluids.LAVA ? drain(st.getAmount(), a) : FluidStack.EMPTY;
        }
        @Override public @NotNull FluidStack drain(int n, FluidAction a) {
            int d = Math.min(n, lava);
            if (d <= 0) return FluidStack.EMPTY;
            if (a.execute()) { lava -= d; setChanged(); }
            return new FluidStack(Fluids.LAVA, d);
        }
    });
    private final LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> new IEnergyStorage() {
        @Override public int receiveEnergy(int n, boolean sim) {
            int d = Math.min(Math.min(n, ZConfig.melterFeCap() - fe), ZConfig.melterFeIn());
            if (d > 0 && !sim) { fe += d; setChanged(); }
            return Math.max(d, 0);
        }
        @Override public int extractEnergy(int n, boolean sim) { return 0; }
        @Override public int getEnergyStored() { return fe; }
        @Override public int getMaxEnergyStored() { return ZConfig.melterFeCap(); }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    });

    <T> LazyOptional<T> capAt(Capability<T> cap, @Nullable Direction side, int layer) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && layer == MelterBlock.H - 1) return itemCap.cast();
        if (cap == ForgeCapabilities.FLUID_HANDLER && layer == 0) return fluidCap.cast();
        if (cap == ForgeCapabilities.ENERGY && layer >= 1 && layer < MelterBlock.H - 1 && side != null && side.getAxis().isHorizontal()) return energyCap.cast();
        return LazyOptional.empty();
    }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        LazyOptional<T> r = capAt(cap, side, 0);
        return r.isPresent() ? r : super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); itemCap.invalidate(); fluidCap.invalidate(); energyCap.invalidate(); }

    // ---- save / menu ----
    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Inv", inv.createTag());
        t.putInt("Cobble", cobble); t.putInt("Lava", lava); t.putInt("Fe", fe); t.putDouble("Credit", credit);
    }
    @Override
    public void load(CompoundTag t) {
        super.load(t);
        inv.fromTag(t.getList("Inv", 10));
        cobble = t.getInt("Cobble"); lava = t.getInt("Lava"); fe = t.getInt("Fe"); credit = t.getDouble("Credit");
    }

    void dropAll(Level l, BlockPos c) {
        for (int i = 0; i < inv.getContainerSize(); i++) Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, inv.getItem(i));
        inv.clearContent();
        while (cobble > 0) { int n = Math.min(64, cobble); cobble -= n; Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, new ItemStack(Items.COBBLESTONE, n)); }
    }

    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            int t = tier();
            return switch (i) {
                case 0 -> cobble;
                case 1 -> lava / 10;
                case 2 -> lavaCap(t) / 10;
                case 3 -> fe / 100;
                case 4 -> ZConfig.melterFeCap() / 100;
                case 5 -> t;
                case 6 -> inv.getItem(1).isEmpty() || !isCore(inv.getItem(1)) ? -1 : (int) Math.min(coreCharge() / 1000L, 30000);
                case 7 -> rate(t);
                default -> CPB[t];
            };
        }
        @Override public void set(int i, int v) { }
        @Override public int getCount() { return 9; }
    };

    @Override public Component getDisplayName() { return Component.translatable("gui.zaiacrusher.melter.title"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory pi, Player p) { return new MelterMenu(id, pi, inv, data, this); }
}
