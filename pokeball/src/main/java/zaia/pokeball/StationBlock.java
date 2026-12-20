package zaia.pokeball;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/** controller of a 2 x 3 x 2 work station (the pillar corner); the other 11 blocks are invisible parts */
public class StationBlock extends BaseEntityBlock {
    public static final IntegerProperty ROT = IntegerProperty.create("rot", 0, 3);
    public static final BooleanProperty PORT_A = BooleanProperty.create("port_a"), PORT_B = BooleanProperty.create("port_b"), LOADED = BooleanProperty.create("loaded"), MASTER = BooleanProperty.create("master");
    public final Kind kind;
    static boolean busy, creative;

    public StationBlock(Kind k) {
        super(props());
        kind = k;
        registerDefaultState(stateDefinition.any().setValue(ROT, 0).setValue(PORT_A, false).setValue(PORT_B, false).setValue(LOADED, false).setValue(MASTER, false));
    }
    static Properties props() { return Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion().isViewBlocking((s, g, p) -> false); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(ROT, PORT_A, PORT_B, LOADED, MASTER); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new StationBE(p, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, ZaiaPokeball.STATION_BE.get(), StationBE::tick);
    }
    @Override public ItemStack getCloneItemStack(BlockGetter g, BlockPos p, BlockState s) { return new ItemStack(asItem()); }

    static VoxelShape box(int k, double x0, double y0, double z0, double x1, double y1, double z1) {
        double[] a = Kind.rot(k, x0, z0), b = Kind.rot(k, x1, z1);
        return Shapes.box(Math.min(a[0], b[0]), y0, Math.min(a[1], b[1]), Math.max(a[0], b[0]), y1, Math.max(a[1], b[1]));
    }
    static final VoxelShape TRAY = Shapes.box(0, 0, 0, 1, 0.25, 1);
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return Shapes.or(TRAY, box(s.getValue(ROT), 0.12, 0, 0.12, 0.68, 1, 0.68));
    }

    @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { return open(l, p, pl); }

    static InteractionResult open(Level l, BlockPos ctrl, Player pl) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (l.getBlockEntity(ctrl) instanceof StationBE be && pl instanceof ServerPlayer sp) NetworkHooks.openScreen(sp, be, buf -> buf.writeBlockPos(ctrl));
        return InteractionResult.CONSUME;
    }

    @Override public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { creative = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }
    @Override public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) dismantle(l, p, s);
        super.onRemove(s, l, p, n, moved);
    }

    /** removes all 12 blocks, drops the inventory and (outside creative) the station item */
    static void dismantle(Level l, BlockPos c, BlockState cs) {
        if (busy || l.isClientSide) return;
        busy = true;
        try {
            boolean drop = !creative; creative = false;
            if (l.getBlockEntity(c) instanceof StationBE be) be.dropAll(l, c);
            int k = cs.getValue(ROT);
            for (int x = 0; x < 2; x++) for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) {
                int[] o = Kind.rotI(k, x, z);
                BlockPos q = c.offset(o[0], y, o[1]);
                if (!q.equals(c) && l.getBlockState(q).is(ZaiaPokeball.STATION_PART.get())) l.removeBlock(q, false);
            }
            if (l.getBlockState(c).getBlock() instanceof StationBlock) l.removeBlock(c, false);
            if (drop) Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, new ItemStack(cs.getBlock().asItem()));
        } finally { busy = false; }
    }
}
