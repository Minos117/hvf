package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Fluid pipe: same shape logic as the item pipe (hub + arms on all 6 sides), but a separate network.
 * Joins other fluid pipes and valves; next to a tank a side is PUSH (delivers) by default, PULL sucks out of a tank or a fluid source block.
 * The Pipe Wrench cycles a side: PUSH -> PULL -> OFF. Pipes in the same network carry fluid from PULL sides to PUSH sides.
 */
public class ZFluidPipeBlock extends Block implements EntityBlock {
    public static final EnumProperty<ZPipeMode>[] SIDE = ZPipeBlock.SIDE;
    private final java.util.Map<BlockState, VoxelShape> shapes = new java.util.concurrent.ConcurrentHashMap<>();

    public ZFluidPipeBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0f).sound(SoundType.COPPER).noOcclusion().forceSolidOn());
        BlockState s = stateDefinition.any();
        for (EnumProperty<ZPipeMode> p : SIDE) s = s.setValue(p, ZPipeMode.NONE);
        registerDefaultState(s);
    }

    /** water / lava must never wash a pipe away, even a lone hub that is smaller than a solid block */
    @Override public boolean canBeReplaced(BlockState s, net.minecraft.world.level.material.Fluid f) { return false; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { for (EnumProperty<ZPipeMode> p : SIDE) b.add(p); }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return shapes.computeIfAbsent(s, st -> {
            VoxelShape v = ZPipeBlock.CORE;
            for (Direction d : Direction.values()) if (st.getValue(SIDE[d.get3DDataValue()]) != ZPipeMode.NONE && st.getValue(SIDE[d.get3DDataValue()]) != ZPipeMode.OFF) v = Shapes.or(v, ZPipeBlock.ARM[d.get3DDataValue()]);
            return v;
        });
    }

    static boolean isTank(LevelAccessor l, BlockPos p, Direction towardPipe) {
        BlockEntity be = l.getBlockEntity(p);
        return be != null && !(be instanceof ZFluidPipeBE) && be.getCapability(ForgeCapabilities.FLUID_HANDLER, towardPipe).isPresent();
    }
    static boolean isSource(LevelAccessor l, BlockPos p) {
        BlockState bs = l.getBlockState(p);
        return bs.getBlock() instanceof LiquidBlock && bs.getFluidState().isSource();
    }

    static ZPipeMode computeSide(LevelAccessor l, BlockPos pos, Direction dir, ZPipeMode cur) {
        if (cur == ZPipeMode.OFF) return ZPipeMode.OFF;
        BlockPos np = pos.relative(dir);
        BlockState ns = l.getBlockState(np);
        if (ns.getBlock() instanceof ZFluidPipeBlock) return ns.getValue(SIDE[dir.getOpposite().get3DDataValue()]) == ZPipeMode.OFF ? ZPipeMode.NONE : ZPipeMode.CONN;
        if (ns.getBlock() instanceof ZFluidValveBlock && ns.getValue(ZFluidValveBlock.AXIS) == dir.getAxis()) return ZPipeMode.CONN;
        if (isTank(l, np, dir.getOpposite())) return cur == ZPipeMode.PULL || cur == ZPipeMode.PUSH ? cur : ZPipeMode.PUSH;
        if (isSource(l, np)) return ZPipeMode.PULL;
        return ZPipeMode.NONE;
    }

    static BlockState refresh(BlockState s, LevelAccessor l, BlockPos pos) {
        for (Direction d : Direction.values()) {
            EnumProperty<ZPipeMode> p = SIDE[d.get3DDataValue()];
            s = s.setValue(p, computeSide(l, pos, d, s.getValue(p)));
        }
        return s;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return refresh(defaultBlockState(), c.getLevel(), c.getClickedPos()); }
    @Override public BlockState updateShape(BlockState s, Direction dir, BlockState ns, LevelAccessor l, BlockPos pos, BlockPos npos) { return refresh(s, l, pos); }

    @Override
    public void neighborChanged(BlockState s, Level l, BlockPos pos, Block b, BlockPos from, boolean moved) {
        BlockState n = refresh(s, l, pos);
        if (n != s) l.setBlock(pos, n, 3);
    }

    /** wrench on a side: PUSH -> PULL -> OFF -> back to automatic; a joint to another pipe: connected <-> off */
    BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction dir) {
        EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
        ZPipeMode cur = s.getValue(p);
        if (cur == ZPipeMode.OFF) return s.setValue(p, computeSide(l, pos, dir, ZPipeMode.NONE));
        if (cur == ZPipeMode.PUSH) return s.setValue(p, ZPipeMode.PULL);
        if (cur == ZPipeMode.NONE) return s;
        return s.setValue(p, ZPipeMode.OFF);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZFluidPipeBE(pos, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != ZaiaCrusher.FPIPE_BE.get() ? null : (lv, p, st, be) -> ZFluidPipeBE.tick(lv, p, st);
    }
}
