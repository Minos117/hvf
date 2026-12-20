package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Infinity Generator: 4 long x 2 wide x 3 high, never runs out, pushes FE out of every outer face
 * (and cables may also pull from any of its blocks).
 */
public class InfinityBlock extends BaseEntityBlock {
    public static final int L = 4, W = 2, H = 3;
    public static final IntegerProperty ROT = IntegerProperty.create("rot", 0, 3);
    static boolean busy, creative;

    public InfinityBlock() { super(props()); registerDefaultState(stateDefinition.any().setValue(ROT, 0)); }
    static Properties props() { return Properties.of().mapColor(MapColor.METAL).strength(6f, 20f).sound(SoundType.METAL).noOcclusion().isViewBlocking((s, g, p) -> false); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(ROT); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new BE(p, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Reg.INFINITY_BE.get(), (lv, p, st, be) -> be.tick());
    }

    static int[] rot(int k, int x, int z) { for (int i = 0; i < k; i++) { int t = x; x = -z; z = t; } return new int[]{x, z}; }
    static List<BlockPos> blocks(BlockPos c, int k) {
        List<BlockPos> r = new ArrayList<>();
        for (int x = 0; x < L; x++) for (int z = 0; z < W; z++) for (int y = 0; y < H; y++) { int[] o = rot(k, x, z); r.add(c.offset(o[0], y, o[1])); }
        return r;
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { return info(l, p, pl); }
    /** opens the Fusion Core slot */
    static InteractionResult info(Level l, BlockPos ctrl, Player pl) {
        if (!l.isClientSide && l.getBlockEntity(ctrl) instanceof BE be && pl instanceof net.minecraft.server.level.ServerPlayer sp)
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.MenuProvider() {
                @Override public Component getDisplayName() { return Component.translatable("block.zaiagadgets.infinity_generator"); }
                @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player pp) { return new PowerMenu(Reg.GENERATOR_MENU.get(), id, inv, be, be.data); }
            }, ctrl);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    @Override public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { creative = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }
    @Override public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) dismantle(l, p, s.getValue(ROT));
        super.onRemove(s, l, p, n, moved);
    }
    static void dismantle(Level l, BlockPos c, int k) {
        if (busy || l.isClientSide) return;
        busy = true;
        try {
            boolean drop = !creative; creative = false;
            if (l.getBlockEntity(c) instanceof BE be) { Containers.dropContents(l, c, be); }
            for (BlockPos q : blocks(c, k)) if (!q.equals(c) && l.getBlockState(q).is(Reg.INFINITY_PART.get())) l.removeBlock(q, false);
            if (l.getBlockState(c).is(Reg.INFINITY.get())) l.removeBlock(c, false);
            if (drop) Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, new ItemStack(Reg.INFINITY_ITEM.get()));
        } finally { busy = false; }
    }

    /** the controller: pushes power to every receiver around the whole machine */
    public static class BE extends BlockEntity implements net.minecraft.world.Container {
        private List<BlockPos[]> faces;   // {neighbour, machine block it touches}
        int lastSent, receivers, look;
        ItemStack core = ItemStack.EMPTY;
        public BE(BlockPos p, BlockState s) { super(Reg.INFINITY_BE.get(), p, s); }

        boolean running() { return core.getItem() instanceof FusionCoreItem; }

        /** 0 = machines fed, 1 = 100 when a core is in, 2 = marker for the screen */
        final net.minecraft.world.inventory.ContainerData data = new net.minecraft.world.inventory.ContainerData() {
            @Override public int get(int i) { return i == 0 ? receivers : i == 1 ? (running() ? 100 : 0) : 9999; }
            @Override public void set(int i, int v) { }
            @Override public int getCount() { return 3; }
        };

        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return core.isEmpty(); }
        @Override public ItemStack getItem(int i) { return core; }
        @Override public ItemStack removeItem(int i, int n) { ItemStack r = core.split(n); setChanged(); return r; }
        @Override public ItemStack removeItemNoUpdate(int i) { ItemStack r = core; core = ItemStack.EMPTY; return r; }
        @Override public void setItem(int i, ItemStack s) { core = s; setChanged(); }
        @Override public boolean stillValid(Player p) { return level != null && level.getBlockEntity(worldPosition) == this && p.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + 1.5, worldPosition.getZ() + .5) <= 144; }
        @Override public void clearContent() { core = ItemStack.EMPTY; setChanged(); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (!core.isEmpty()) t.put("Core", core.save(new CompoundTag())); }
        @Override public void load(CompoundTag t) { super.load(t); core = t.contains("Core") ? ItemStack.of(t.getCompound("Core")) : ItemStack.EMPTY; }

        void tick() {
            if (faces == null || ++look >= 100) { look = 0; rebuild(); }
            if (!running()) { lastSent = 0; receivers = 0; return; }
            int amt = GConfig.INF_OUT.get(), sent = 0, n = 0;
            for (BlockPos[] f : faces) {
                BlockEntity b = level.getBlockEntity(f[0]);
                if (b == null || b instanceof BE || b instanceof PartBE) continue;
                Direction d = Direction.fromDelta(f[1].getX() - f[0].getX(), f[1].getY() - f[0].getY(), f[1].getZ() - f[0].getZ());
                var cap = b.getCapability(ForgeCapabilities.ENERGY, d).resolve();
                if (cap.isEmpty() || !cap.get().canReceive()) continue;
                int got = cap.get().receiveEnergy(amt, false);
                if (got > 0) { sent += got; n++; }
            }
            lastSent = sent; receivers = n;
        }

        private void rebuild() {
            int k = getBlockState().getValue(ROT);
            List<BlockPos> mine = blocks(worldPosition, k);
            java.util.Set<BlockPos> set = new java.util.HashSet<>(mine);
            faces = new ArrayList<>();
            for (BlockPos m : mine) for (Direction d : Direction.values()) {
                BlockPos q = m.relative(d);
                if (!set.contains(q)) faces.add(new BlockPos[]{q, m});
            }
        }

        final LazyOptional<IEnergyStorage> energy = LazyOptional.of(() -> new IEnergyStorage() {
            @Override public int receiveEnergy(int n, boolean sim) { return 0; }
            @Override public int extractEnergy(int n, boolean sim) { return running() ? Math.min(n, GConfig.INF_OUT.get()) : 0; }
            @Override public int getEnergyStored() { return running() ? Integer.MAX_VALUE / 2 : 0; }
            @Override public int getMaxEnergyStored() { return Integer.MAX_VALUE / 2; }
            @Override public boolean canExtract() { return running(); }
            @Override public boolean canReceive() { return false; }
        });
        @NotNull @Override public <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
            return c == ForgeCapabilities.ENERGY ? energy.cast() : super.getCapability(c, side);
        }
        @Override public void invalidateCaps() { super.invalidateCaps(); energy.invalidate(); }
        @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(5); }
    }

    /** the 23 invisible blocks */
    public static class Part extends BaseEntityBlock {
        public Part() { super(props()); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
        @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PartBE(p, s); }
        @Override public ItemStack getCloneItemStack(BlockGetter g, BlockPos p, BlockState s) { return new ItemStack(Reg.INFINITY_ITEM.get()); }
        @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
            return l.getBlockEntity(p) instanceof PartBE pb && pb.ctrl != null ? info(l, pb.ctrl, pl) : InteractionResult.PASS;
        }
        @Override public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { creative = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }
        @Override public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
            if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof PartBE pb && pb.ctrl != null) {
                BlockState cs = l.getBlockState(pb.ctrl);
                if (cs.is(Reg.INFINITY.get())) dismantle(l, pb.ctrl, cs.getValue(ROT));
            }
            super.onRemove(s, l, p, n, moved);
        }
    }

    public static class PartBE extends BlockEntity {
        BlockPos ctrl;
        public PartBE(BlockPos p, BlockState s) { super(Reg.INFINITY_PART_BE.get(), p, s); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (ctrl != null) t.put("Ctrl", NbtUtils.writeBlockPos(ctrl)); }
        @Override public void load(CompoundTag t) { super.load(t); ctrl = t.contains("Ctrl") ? NbtUtils.readBlockPos(t.getCompound("Ctrl")) : null; }
        @NotNull @Override public <T> LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
            if (level != null && ctrl != null && level.getBlockEntity(ctrl) instanceof BE be) return be.getCapability(c, side);
            return super.getCapability(c, side);
        }
    }

    /** places the whole machine; it stretches 4 blocks away from you, 2 to the side, 3 up */
    public static class PlaceItem extends BlockItem {
        public PlaceItem(Block b, Properties p) { super(b, p); }
        @Override public InteractionResult useOn(UseOnContext c) {
            Level l = c.getLevel();
            BlockPos base = new BlockPlaceContext(c).getClickedPos();
            int k = (c.getHorizontalDirection().get2DDataValue() + 1) % 4;
            List<BlockPos> all = blocks(base, k);
            for (BlockPos q : all) if (!l.getBlockState(q).canBeReplaced() || q.getY() >= l.getMaxBuildHeight()) {
                if (c.getPlayer() != null && !l.isClientSide) c.getPlayer().displayClientMessage(Component.translatable("msg.zaiagadgets.infinity_space"), true);
                return InteractionResult.FAIL;
            }
            if (l.isClientSide) return InteractionResult.SUCCESS;
            l.setBlock(base, Reg.INFINITY.get().defaultBlockState().setValue(ROT, k), 3);
            for (BlockPos q : all) {
                if (q.equals(base)) continue;
                l.setBlock(q, Reg.INFINITY_PART.get().defaultBlockState(), 3);
                if (l.getBlockEntity(q) instanceof PartBE pb) { pb.ctrl = base; pb.setChanged(); }
            }
            l.playSound(null, base, net.minecraft.sounds.SoundEvents.ANVIL_PLACE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 0.7f);
            if (c.getPlayer() == null || !c.getPlayer().getAbilities().instabuild) c.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
        }
    }
}
