package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Fusion Atomic X: a 2 x 4 x 2 bomb. Flint and Steel (or a redstone signal) arms it, Shift + right click sets the delay. */
public class AtomicBomb extends BaseEntityBlock {
    public static final IntegerProperty PX = IntegerProperty.create("px", 0, 1), PY = IntegerProperty.create("py", 0, 3), PZ = IntegerProperty.create("pz", 0, 1);
    static final int[] DELAYS = {10, 30, 60, 180, 300, 600};
    static boolean silent;

    public AtomicBomb() {
        super(Properties.of().mapColor(MapColor.METAL).strength(8f, 1200f).sound(SoundType.METAL).noOcclusion().isViewBlocking((s, g, p) -> false));
        registerDefaultState(stateDefinition.any().setValue(PX, 0).setValue(PY, 0).setValue(PZ, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(PX, PY, PZ); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    static BlockPos origin(BlockPos p, BlockState s) { return p.offset(-s.getValue(PX), -s.getValue(PY), -s.getValue(PZ)); }
    static boolean isOrigin(BlockState s) { return s.getValue(PX) == 0 && s.getValue(PY) == 0 && s.getValue(PZ) == 0; }
    static List<BlockPos> all(BlockPos o) {
        List<BlockPos> r = new ArrayList<>();
        for (int x = 0; x < 2; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 2; z++) r.add(o.offset(x, y, z));
        return r;
    }

    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return isOrigin(s) ? new BE(p, s) : null; }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, Reg.ATOMIC_BE.get(), (lv, p, st, be) -> be.tick());
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(l.getBlockEntity(origin(p, s)) instanceof BE be)) return InteractionResult.PASS;
        BlockPos o = origin(p, s);
        if (pl instanceof net.minecraft.server.level.ServerPlayer sp)
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.SimpleMenuProvider((id, inv, pp) -> new AtomicMenu(id, inv, o, be.data), Component.literal("Fusion Atomic X")), buf -> buf.writeBlockPos(o));
        return InteractionResult.CONSUME;
    }

    @Override
    public void neighborChanged(BlockState s, Level l, BlockPos p, Block b, BlockPos from, boolean moved) {
        if (!l.isClientSide && l.hasNeighborSignal(p) && l.getBlockEntity(origin(p, s)) instanceof BE be && be.left < 0) be.arm();
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && !silent && !l.isClientSide) {
            BlockPos o = origin(p, s);
            silent = true;
            try {
                for (BlockPos q : all(o)) if (!q.equals(p) && l.getBlockState(q).is(this)) l.removeBlock(q, false);
                net.minecraft.world.Containers.dropItemStack(l, o.getX() + 1, o.getY() + 1, o.getZ() + 1, new ItemStack(Reg.ATOMIC_ITEM.get()));
            } finally { silent = false; }
        }
        super.onRemove(s, l, p, n, moved);
    }

    public static class BE extends BlockEntity {
        int idx = 1, left = -1, radius = AtomicBlast.defaultRadius();
        final net.minecraft.world.inventory.ContainerData data = new net.minecraft.world.inventory.ContainerData() {
            @Override public int get(int i) { return i == 0 ? idx : i == 1 ? left : radius; }
            @Override public void set(int i, int v) { }
            @Override public int getCount() { return 3; }
        };
        public BE(BlockPos p, BlockState s) { super(Reg.ATOMIC_BE.get(), p, s); }

        void arm() {
            left = DELAYS[idx] * 20;
            setChanged();
            if (level instanceof ServerLevel sl) {
                sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4f, 0.6f);
                for (var p : sl.players()) if (p.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) < 128 * 128)
                    p.displayClientMessage(Component.literal("FUSION ATOMIC X ARMED: " + DELAYS[idx] + " s"), true);
            }
        }

        void tick() {
            if (left < 0 || !(level instanceof ServerLevel sl)) return;
            left--;
            double cx = worldPosition.getX() + 1, cy = worldPosition.getY() + 2, cz = worldPosition.getZ() + 1;
            int every = left > 400 ? 20 : left > 100 ? 10 : 4;
            if (left % every == 0) {
                sl.playSound(null, cx, cy, cz, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 6f, left > 400 ? 0.8f : left > 100 ? 1.3f : 2f);
                sl.sendParticles(new DustParticleOptions(new org.joml.Vector3f(0.3f, 1f, 0.45f), 2f), cx, cy + 1, cz, 10, 0.5, 1, 0.5, 0);
            }
            if (left <= 0) {
                silent = true;
                try { for (BlockPos q : all(worldPosition)) sl.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16); } finally { silent = false; }
                AtomicBlast.start(sl, new Vec3(cx, cy, cz), radius);
            }
        }

        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.putInt("Idx", idx); t.putInt("Left", left); t.putInt("Radius", radius); }
        @Override public void load(CompoundTag t) { super.load(t); idx = Math.max(0, Math.min(DELAYS.length - 1, t.getInt("Idx"))); left = t.contains("Left") ? t.getInt("Left") : -1; if (t.contains("Radius")) radius = Math.max(32, Math.min(250, t.getInt("Radius"))); }
    }

    /** places all 16 blocks at once */
    public static class PlaceItem extends BlockItem {
        public PlaceItem(Block b, Properties p) { super(b, p); }

        @Override
        protected boolean canPlace(BlockPlaceContext c, BlockState s) {
            Level l = c.getLevel();
            BlockPos o = c.getClickedPos();
            if (o.getY() + 3 >= l.getMaxBuildHeight() || o.getY() < l.getMinBuildHeight()) return false;
            for (BlockPos q : all(o)) if (!l.getBlockState(q).canBeReplaced()) return false;
            return true;
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext c, BlockState s) {
            Level l = c.getLevel();
            BlockPos o = c.getClickedPos();
            for (int x = 0; x < 2; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 2; z++)
                l.setBlock(o.offset(x, y, z), Reg.ATOMIC.get().defaultBlockState().setValue(PX, x).setValue(PY, y).setValue(PZ, z), 3);
            return true;
        }
    }
}
